package com.mrcrayfish.vehicle.client;

import com.mrcrayfish.vehicle.ModSounds;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import java.util.Map;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * Tur 1: korna sesi (donguli). Orijinal MovingSoundHorn / MovingSoundHornRiding:
 * ses = korna basiliysa 1.0 yoksa 0; aracta kimse kalmayinca durur.
 * SORUNLAR 9 (kullanici karari 2026-12-04, orijinalde YOK): perde araca gore (orijinal hepsinde 0.85).
 * Kucuk araclar ince + hizli, buyuk araclar kalin + yavas; listede olmayan arac orijinal 0.85.
 */
public class HornSoundInstance extends AbstractTickableSoundInstance {
    private static final float DEFAULT_PITCH = 0.85F;
    private static final Map<String, Float> PITCH = Map.ofEntries(
            // ince / hizli
            Map.entry("shopping_cart", 1.6F),
            Map.entry("mini_bike", 1.5F),
            Map.entry("lawn_mower", 1.45F),
            Map.entry("moped", 1.4F),
            Map.entry("go_kart", 1.35F),
            Map.entry("dirt_bike", 1.3F),
            Map.entry("bumper_car", 1.25F),
            Map.entry("jet_ski", 1.2F),
            // orta
            Map.entry("atv", 1.1F),
            Map.entry("dune_buggy", 1.1F),
            Map.entry("golf_cart", 1.05F),
            Map.entry("smart_car", 1.0F),
            Map.entry("aluminum_boat", 0.95F),
            // kalin / yavas
            Map.entry("speed_boat", 0.8F),
            Map.entry("off_roader", 0.75F),
            Map.entry("mini_bus", 0.65F),
            Map.entry("tractor", 0.6F));

    private final PoweredVehicleEntity vehicle;

    public HornSoundInstance(PoweredVehicleEntity vehicle) {
        super(ModSounds.ENTITY_VEHICLE_HORN, SoundSource.NEUTRAL, RandomSource.create());
        this.vehicle = vehicle;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.001F; // 0 ile baslarsa ses hic baslamaz (orijinalde de 0.001)
        this.pitch = pitchFor(vehicle);
        this.syncPosition();
    }

    private static float pitchFor(PoweredVehicleEntity vehicle) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()).getPath();
        return PITCH.getOrDefault(id, DEFAULT_PITCH);
    }

    private void syncPosition() {
        this.x = this.vehicle.getX();
        this.y = this.vehicle.getY();
        this.z = this.vehicle.getZ();
    }

    @Override
    public void tick() {
        if (this.vehicle.isRemoved() || !this.vehicle.isVehicle()) {
            this.stop();
            return;
        }
        this.syncPosition();
        this.volume = this.vehicle.getHorn() ? 1.0F : 0.001F; // motor sesi gibi: 0 yerine duyulmaz kucuk deger
    }
}
