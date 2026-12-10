package com.mrcrayfish.vehicle.client;

import com.mrcrayfish.vehicle.common.HeldVehicle;
import com.mrcrayfish.vehicle.common.VehiclePackets;
import com.mrcrayfish.vehicle.entity.TrailerEntity;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.Optional;

/**
 * Romork tiklamasi, istemci tarafi (orijinal EntityRayTracer: romorkun CONNECTION_BOX / CHEST_BOX kutulari).
 * Cekme diline sag tik = romork sana baglanir; depo romorkunun sandigina sag tik = depo acilir.
 * Isin romorkun kendi eksenindeki kutularla kesistirilir (vanilla yalnizca govde kutusunu gorur, cekme dili disarda kalir).
 * Mantik FuelPortClient'in kapak tiklamasiyla ayni (mixin: MinecraftUseMixin).
 */
public final class TrailerClient {
    private TrailerClient() {}

    private static boolean swallowRepeat;

    private record Target(TrailerEntity trailer, int part, double distance) {}

    private static Target trace(Minecraft mc) {
        Player player = mc.player;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double reach = player.blockInteractionRange();
        Vec3 eye = player.getEyePosition(pt);
        Vec3 dir = player.getViewVector(pt);
        AABB area = new AABB(eye, eye).inflate(reach + 4.0);
        Target best = null;
        for (TrailerEntity trailer : mc.level.getEntitiesOfClass(TrailerEntity.class, area)) {
            if (trailer.isRemoved()) {
                continue;
            }
            Vec3 pos = new Vec3(Mth.lerp(pt, trailer.xo, trailer.getX()), Mth.lerp(pt, trailer.yo, trailer.getY()), Mth.lerp(pt, trailer.zo, trailer.getZ()));
            float yaw = Mth.rotLerp(pt, trailer.yRotO, trailer.getYRot());
            float rad = (float) Math.toRadians(yaw);
            Vec3 eyeLocal = eye.subtract(pos).yRot(rad);
            Vec3 endLocal = eye.add(dir.scale(reach)).subtract(pos).yRot(rad);
            for (int part = 0; part < 2; part++) {
                AABB box = part == 0 ? trailer.getConnectionBox() : trailer.getChestBox();
                if (box == null) {
                    continue;
                }
                Optional<Vec3> hit = box.contains(eyeLocal) ? Optional.of(eyeLocal) : box.clip(eyeLocal, endLocal);
                if (hit.isPresent()) {
                    double d = hit.get().distanceTo(eyeLocal);
                    if (best == null || d < best.distance()) {
                        best = new Target(trailer, part, d);
                    }
                }
            }
        }
        if (best == null) {
            return null;
        }
        HitResult vanilla = mc.hitResult;
        if (vanilla != null && vanilla.getType() != HitResult.Type.MISS) {
            boolean accept = false;
            if (vanilla instanceof EntityHitResult entityHit && entityHit.getEntity() == best.trailer()) {
                accept = true;
            } else if (best.trailer().getBoundingBox().contains(eye)) {
                accept = true;
            } else if (best.distance() < vanilla.getLocation().distanceTo(eye)) {
                accept = true;
            }
            if (!accept) {
                return null;
            }
        }
        return best;
    }

    /** Minecraft#startUseItem'dan once (mixin). true = tiklama romorka ait, vanilla yolu iptal. */
    public static boolean onUseKey(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gui.screen() != null) {
            return false;
        }
        if (swallowRepeat) {
            return true;
        }
        Player player = mc.player;
        if (player.isShiftKeyDown() || player.isSpectator() || player.getVehicle() != null || HeldVehicle.isHolding(player)) {
            return false;
        }
        Target target = trace(mc);
        if (target == null) {
            return false;
        }
        swallowRepeat = true; // basili tutulsa da tekrar etmesin
        ClientPlayNetworking.send(new VehiclePackets.TrailerUsePayload(target.trailer().getId(), target.part()));
        return true;
    }

    public static void onClientTick(Minecraft mc) {
        if (!mc.options.keyUse.isDown()) {
            swallowRepeat = false;
        }
    }
}