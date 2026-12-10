package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.LandVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Minibus, ADIM 16. Orijinal: MiniBusEntity -> LandVehicleEntity.
 * Ayar dosyasi mini_bus.json (buyuk motor, boyanabilir, 5 koltuk, govde olcegi 1.3).
 * Orijinal siniftan: maxSpeed 15, donus hassasiyeti 4, yakit kapasitesi 30000, tuketim 0.375, motor sesi minibus, perde 0.75-1.25.
 */
public class MiniBusEntity extends LandVehicleEntity {
    public MiniBusEntity(EntityType<? extends MiniBusEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("mini_bus"));
        this.setMaxSpeed(15F);
        this.setTurnSensitivity(4);
        this.setFuelConsumption(0.532F); // SORUNLAR 21: kullanici karari 2026-12-07 (orijinal 0.375; 47 dk)
    }

    @Override
    public float getFuelCapacity() {
        return 30000F;
    }

    @Override
    public float getMinEnginePitch() {
        return 0.75F;
    }

    @Override
    public float getMaxEnginePitch() {
        return 1.25F;
    }

    /** Tur 2: orijinalde kilitlenebilir arac (anahtar). */
    @Override
    public boolean isLockable() {
        return true;
    }

    /** Tur 4: orijinalde romork cekebilir. */
    @Override
    public boolean canTowTrailer() {
        return true;
    }
}
