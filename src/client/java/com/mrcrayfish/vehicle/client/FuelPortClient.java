package com.mrcrayfish.vehicle.client;

import com.mrcrayfish.vehicle.ModSounds;
import com.mrcrayfish.vehicle.block.GasPumpBlockEntity;
import com.mrcrayfish.vehicle.block.GasPumpTopBlockEntity;
import com.mrcrayfish.vehicle.common.VehiclePackets;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import com.mrcrayfish.vehicle.item.JerryCanItem;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Depo kapagiyla dolum, istemci tarafi (orijinal EntityRayTracer'in "surekli etkilesim" kismi + RayTraceFunction#FUNCTION_FUELING
 * + FuelingHandler#onClientTick):
 *  - Pompa tabancasi ya da dolu bidon elde, KAPAGA nisan alip sag tik BASILI tut: kapak acilir (acik model + ses), her 2 tikte bir
 *    "araci doldur" paketi gider, saniyede bir "glug" sesi, el hafifce sallanir. Nisan kapaktan kayarsa / el degisirse / arac dolarsa /
 *    yakit kalmazsa / sag tik birakilirsa durur ve kapak kapanir.
 *  - Kapaga tiklaninca (orijinal gibi) normal tiklama (binme vb.) iptal edilir; Shift basiliyken ve aracin icindeyken karismaz.
 */
public final class FuelPortClient {
    private FuelPortClient() {}

    private static int activeId = -1;           // surekli etkilesimdeki arac (orijinal continuousInteraction), -1 = yok
    private static InteractionHand activeHand;  // orijinal continuousInteractionHand
    private static int counter;                 // orijinal continuousInteractionTickCounter
    private static int fuelTick;                // orijinal FuelingHandler.fuelTickCounter
    private static boolean fueling;             // orijinal FuelingHandler.fueling
    private static boolean useWasDown;
    /** Kapaga/depo girisine tiklandi: sag tik BIRAKILANA kadar vanilla tekrarlari (araca binme) yutulur. */
    private static boolean swallowRepeat;
    private static Vec3 lastHit = Vec3.ZERO;

    /** Bu arac su an benim tarafimdan dolduruluyor mu (kapak acik gorunur). */
    public static boolean isFuelingVehicle(PoweredVehicleEntity vehicle) {
        return activeId == vehicle.getId();
    }

    public static boolean isFueling() {
        return activeId != -1;
    }

    /** Sallanan elin eli (birinci sahista o elin esyasi/tabancasi sallanir). */
    public static InteractionHand fuelHand() {
        return activeHand;
    }

    /** Orijinal: Math.sin((fuelTickCounter + partialTick) / 3.0) * 0.1 */
    public static double fuelingBob(float partialTick) {
        return Math.sin((fuelTick + partialTick) / 3.0) * 0.1;
    }

    private record Target(PoweredVehicleEntity vehicle, FuelPortGeometry.Hit hit) {}

    /** Bakis isininin vurdugu en yakin depo kapagi (orijinal rayTraceEntities: vanilla'nin baktigi seyden uzaksa sayilmaz). */
    private static Target trace(Minecraft mc) {
        Player player = mc.player;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double reach = player.blockInteractionRange();
        Vec3 eye = player.getEyePosition(pt);
        Vec3 dir = player.getViewVector(pt);
        AABB box = new AABB(eye, eye).inflate(reach + 4.0);
        Target best = null;
        for (PoweredVehicleEntity vehicle : mc.level.getEntitiesOfClass(PoweredVehicleEntity.class, box)) {
            if (vehicle.isRemoved() || vehicle.hasPassenger(player)) {
                continue; // orijinal processHit: binmisken (notRiding false) sayilmaz
            }
            FuelPortGeometry.Hit hit = FuelPortGeometry.trace(vehicle, eye, dir, reach, pt);
            if (hit != null && (best == null || hit.distance() < best.hit().distance())) {
                best = new Target(vehicle, hit);
            }
        }
        if (best == null) {
            return null;
        }
        HitResult vanilla = mc.hitResult;
        if (vanilla != null && vanilla.getType() != HitResult.Type.MISS) {
            boolean accept = false;
            if (vanilla instanceof EntityHitResult entityHit && entityHit.getEntity() == best.vehicle()) {
                accept = true;
            } else if (best.vehicle().getBoundingBox().contains(eye)) {
                accept = true;
            } else if (best.hit().distance() < vanilla.getLocation().distanceTo(eye)) {
                accept = true;
            }
            if (!accept) {
                return null;
            }
        }
        return best;
    }

    /**
     * YENI (orijinalde yok): araca takili tabancanin modeline bakilip tiklandiysa o araci hedef say.
     * Tabanca kutusu GasPumpRenderer ile ayni yerde: kapak yuzeyinden disa ~0.65 blok, biraz yukari.
     */
    private static Target traceNozzle(Minecraft mc) {
        Player player = mc.player;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double reach = player.blockInteractionRange();
        Vec3 eye = player.getEyePosition(pt);
        Vec3 end = eye.add(player.getViewVector(pt).scale(reach));
        java.util.Set<Integer> attached = new java.util.HashSet<>();
        for (PoweredVehicleEntity v : mc.level.getEntitiesOfClass(PoweredVehicleEntity.class, new AABB(eye, eye).inflate(reach + 4.0))) {
            if (v.hasAttachedCan()) {
                attached.add(v.getId()); // 3c: takili bidon da ayni sekilde tiklanir
            }
        }
        BlockPos center = player.blockPosition();
        int r = (int) Math.ceil(reach) + 12; // pompa araca en fazla ~10 blok uzakta
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -6, -r), center.offset(r, 6, r))) {
            if (mc.level.getBlockEntity(pos) instanceof GasPumpTopBlockEntity top && top.getAttachedEntityId() >= 0) {
                attached.add(top.getAttachedEntityId());
            }
        }
        if (attached.isEmpty()) {
            return null;
        }
        Target best = null;
        for (int id : attached) {
            if (!(mc.level.getEntity(id) instanceof PoweredVehicleEntity vehicle) || vehicle.isRemoved() || vehicle.hasPassenger(player)) {
                continue;
            }
            FuelPortGeometry.Frame frame = FuelPortGeometry.portFrame(vehicle, pt);
            Vec3 p = frame.position();
            Vec3 n = frame.normal();
            Vec3 a = p.add(n.scale(0.05));
            Vec3 b = p.add(n.scale(0.7)).add(0.0, 0.25, 0.0);
            AABB box = new AABB(a, b).inflate(0.15);
            java.util.Optional<Vec3> hit = box.contains(eye) ? java.util.Optional.of(eye) : box.clip(eye, end);
            if (hit.isPresent()) {
                double d = hit.get().distanceTo(eye);
                if (best == null || d < best.hit().distance()) {
                    best = new Target(vehicle, new FuelPortGeometry.Hit(d, hit.get()));
                }
            }
        }
        if (best == null) {
            return null;
        }
        HitResult vanilla = mc.hitResult;
        if (vanilla != null && vanilla.getType() != HitResult.Type.MISS
                && !(vanilla instanceof EntityHitResult entityHit && entityHit.getEntity() == best.vehicle())
                && best.hit().distance() >= vanilla.getLocation().distanceTo(eye)) {
            return null; // tabancanin onunde baska bir sey var (blok, pompa ...)
        }
        return best;
    }

    /**
     * Orijinal RayTraceFunction.FUNCTION_FUELING: dolum surebilir mi; evetse (her 2 tikte bir) paketi gonderir ve dolum elini dondurur.
     * Pompa tabancasi elde: ana el; degilse yakit dolu bidon tutan el (yaratici modda bidon bitmez, onayli eski karar).
     */
    private static InteractionHand function(Minecraft mc, PoweredVehicleEntity vehicle) {
        if (vehicle.getFuelCapacity() <= 0F || vehicle.getFuel() >= vehicle.getFuelCapacity() || !mc.options.keyUse.isDown()
                || vehicle.isFuelCapOn()) {
            return null;
        }
        Player player = mc.player;
        if (GasPumpTopBlockEntity.findHolderPos(mc.level, player.getId()) != null) {
            return null; // 3b: tabanca elde iken elle dolum kalkti (tabanca takilir, pompa ekranindan dolar)
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(stack.getItem() instanceof JerryCanItem) || (!player.hasInfiniteMaterials() && JerryCanItem.getFuel(stack) <= 0)) {
                continue;
            }
            if (counter % 2 == 0) {
                ClientPlayNetworking.send(new VehiclePackets.FuelVehiclePayload(vehicle.getId(), hand.ordinal()));
            }
            return hand;
        }
        return null;
    }

    /**
     * Minecraft#startUseItem'dan once cagrilir (mixin). true = tiklama iptal (kapaga tiklandi ya da dolum suruyor).
     * Orijinal onMouseEvent: sadece basma ani kapaga bakiyorsa baslar; sonraki vanilla tekrarlari dolum surerken yutulur.
     */
    public static boolean onUseKey(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gui.screen() != null) {
            return false;
        }
        if (swallowRepeat) {
            return true;
        }
        if (activeId != -1) {
            return true;
        }
        if (useWasDown || mc.player.isShiftKeyDown() || mc.player.isSpectator()) {
            return false; // tekrar (basili tutma) ya da Shift (arac kaldirma) = normal yol
        }
        Target target = trace(mc);
        if (target == null) {
            target = traceNozzle(mc); // YENI: araca takili tabancanin kendisine tiklama = depo girisine tiklama (tabanca geri alinir)
        }
        if (target == null) {
            return false;
        }
        swallowRepeat = true; // depo girisine tiklandi: basili tutulsa da araca binme
        counter = 0;
        PoweredVehicleEntity targetVehicle = target.vehicle();
        if (targetVehicle.isFuelCapOn()) {
            // YENI OZELLIK: kapak takili: tiklayinca kapagi cikarir (elimize gelir)
            ClientPlayNetworking.send(new VehiclePackets.FuelPortUsePayload(targetVehicle.getId(), InteractionHand.MAIN_HAND.ordinal()));
            return true;
        }
        if (GasPumpTopBlockEntity.findHolderPos(mc.level, mc.player.getId()) != null) {
            // elde tabanca + kapak acik: tabanca girise takilir
            ClientPlayNetworking.send(new VehiclePackets.FuelPortUsePayload(targetVehicle.getId(), InteractionHand.MAIN_HAND.ordinal()));
            return true;
        }
        for (InteractionHand capHand : InteractionHand.values()) {
            if (mc.player.getItemInHand(capHand).getItem() instanceof com.mrcrayfish.vehicle.item.FuelCapItem) {
                // elde kapak var: geri tak
                ClientPlayNetworking.send(new VehiclePackets.FuelPortUsePayload(targetVehicle.getId(), capHand.ordinal()));
                return true;
            }
        }
        // 3c: elde bidon varsa o el gider (sunucu bidonu girise takar); degilse takili tabanca/bidon geri alinir (sunucu karar verir)
        InteractionHand sendHand = InteractionHand.MAIN_HAND;
        for (InteractionHand canHand : InteractionHand.values()) {
            if (mc.player.getItemInHand(canHand).getItem() instanceof JerryCanItem) {
                sendHand = canHand;
                break;
            }
        }
        ClientPlayNetworking.send(new VehiclePackets.FuelPortUsePayload(targetVehicle.getId(), sendHand.ordinal()));
        return true; // orijinal: kapaga tiklama her zaman iptal (binme yok)
    }

    private static void stop() {
        activeId = -1;
        activeHand = null;
        counter = 0;
    }

    /** Orijinal rayTraceEntitiesContinuously (START) + FuelingHandler#onClientTick (END), tek tikte. */
    public static void onClientTick(Minecraft mc) {
        boolean down = mc.options.keyUse.isDown();
        if (!down) {
            swallowRepeat = false;
        }
        if (mc.player == null || mc.level == null) {
            stop();
            fueling = false;
            useWasDown = down;
            return;
        }
        if (activeId != -1) {
            Target target = mc.gui.screen() == null ? trace(mc) : null;
            if (target == null || target.vehicle().getId() != activeId) {
                stop();
            } else {
                InteractionHand hand = function(mc, target.vehicle());
                if (hand == null) {
                    stop();
                } else {
                    activeHand = hand;
                    lastHit = target.hit().location();
                    counter++;
                }
            }
        }
        if (fueling) {
            fuelTick++;
        }
        if (activeId != -1) {
            if (fuelTick % 20 == 0) {
                mc.level.playLocalSound(lastHit.x, lastHit.y, lastHit.z, ModSounds.ITEM_JERRY_CAN_LIQUID_GLUG, SoundSource.PLAYERS,
                        0.6F, 1.0F + 0.1F * mc.level.getRandom().nextFloat(), false);
            }
            if (!fueling) {
                fuelTick = 0;
                fueling = true;
            }
        } else {
            fueling = false;
        }
        useWasDown = down;
    }
}
