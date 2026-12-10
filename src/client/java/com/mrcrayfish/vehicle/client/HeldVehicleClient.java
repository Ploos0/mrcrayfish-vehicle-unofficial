package com.mrcrayfish.vehicle.client;

import com.mrcrayfish.vehicle.common.HeldVehicle;
import com.mrcrayfish.vehicle.entity.VehicleEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;

/**
 * Kucaktaki arac, istemci tarafi (ADIM 13). Orijinal: HeldVehicleHandler (kol animasyonu sayaci) + LayerHeldVehicle (onbellek arac)
 * + CommonEvents istemci kismi (Shift + sag tik havaya = firlatma paketi).
 */
public final class HeldVehicleClient {
    private HeldVehicleClient() {}

    /** Orijinal HeldVehicleHandler.AnimationCounter: 40 tick'te kalkar, birakinca 2 kat hizli iner. */
    public static final class AnimationCounter {
        private static final int MAX = 40;
        private int prev;
        private int current;

        void update(boolean increment) {
            this.prev = this.current;
            if (increment) {
                if (this.current < MAX) {
                    this.current++;
                }
            } else if (this.current > 0) {
                this.current = Math.max(0, this.current - 2);
            }
        }

        public float getProgress(float partialTick) {
            return (this.prev + (this.current - this.prev) * partialTick) / (float) MAX;
        }
    }

    private record Cached(CompoundTag tag, VehicleEntity vehicle) {}

    private static final Map<UUID, AnimationCounter> COUNTERS = new HashMap<>();
    private static final Map<UUID, Cached> VEHICLES = new HashMap<>();
    private static boolean useWasDown;

    public static void onClientTick(Minecraft mc) {
        if (mc.level == null) {
            COUNTERS.clear();
            VEHICLES.clear();
            useWasDown = false;
            return;
        }
        // Kol animasyonu sayaclari (her oyuncu icin)
        java.util.Set<UUID> seen = new java.util.HashSet<>();
        for (Player player : mc.level.players()) {
            UUID id = player.getUUID();
            seen.add(id);
            boolean holding = HeldVehicle.isHolding(player);
            AnimationCounter counter = COUNTERS.get(id);
            if (counter == null) {
                if (!holding) {
                    continue;
                }
                counter = new AnimationCounter();
                COUNTERS.put(id, counter);
            }
            counter.update(holding);
            if (!holding && counter.current == 0 && counter.prev == 0) {
                COUNTERS.remove(id);
            }
            if (!holding) {
                VEHICLES.remove(id);
            }
        }
        COUNTERS.keySet().retainAll(seen);
        VEHICLES.keySet().retainAll(seen);

        // Shift + sag tik havaya: firlat (orijinal: RightClickEmpty -> MessageThrowVehicle)
        boolean useDown = mc.options.keyUse.isDown();
        if (useDown && !useWasDown && mc.mouseHandler.isMouseGrabbed() && mc.player != null && mc.player.isShiftKeyDown()
                && HeldVehicle.isHolding(mc.player) && (mc.hitResult == null || mc.hitResult.getType() == HitResult.Type.MISS)) {
            ClientPlayNetworking.send(new HeldVehicle.ThrowVehiclePayload());
        }
        useWasDown = useDown;
    }

    /** Kol kaldirma ilerlemesi 0..1 (sayac yoksa 0). */
    public static float getProgress(Player player, float partialTick) {
        AnimationCounter counter = COUNTERS.get(player.getUUID());
        return counter != null ? counter.getProgress(partialTick) : 0.0F;
    }

    /** Kucaktaki aracin cizim icin onbellek kopyasi (kayit degisince yenilenir). Kucak bossa null. */
    public static VehicleEntity getVehicle(Player player) {
        if (!HeldVehicle.isHolding(player)) {
            return null;
        }
        CompoundTag tag = HeldVehicle.getHeld(player);
        Cached cached = VEHICLES.get(player.getUUID());
        if (cached == null || !cached.tag().equals(tag)) {
            VehicleEntity vehicle = HeldVehicle.createVehicle(player.level(), tag);
            if (vehicle == null) {
                return null;
            }
            // Dunyaya eklenmeyen sahte aracin varlik numarasi yok; cizici (esya modeli) numara istedigi icin cokuyordu.
            // Gercek varliklarla cakismayan eksi bir numara verilir.
            vehicle.setId(-1000 - player.getId());
            cached = new Cached(tag, vehicle);
            VEHICLES.put(player.getUUID(), cached);
        }
        return cached.vehicle();
    }
}
