package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.BoatEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Aluminyum tekne (ADIM 14). Orijinal: AluminumBoatEntity -> BoatEntity.
 * Ayar dosyasi aluminum_boat.json (kucuk motor, boyanabilir, 4 koltuk, govde olcegi 1.1).
 * Orijinal siniftan: maxSpeed 10, donus hassasiyeti 5, en cok donus 20, yakit kapasitesi 25000, tuketim 0.5, motor sesi speed boat, perde 0.8-1.5.
 */
public class AluminumBoatEntity extends BoatEntity {
    public AluminumBoatEntity(EntityType<? extends AluminumBoatEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("aluminum_boat"));
        this.setMaxSpeed(10F);
        this.setTurnSensitivity(5);
        this.setMaxTurnAngle(20);
        this.setFuelConsumption(0.7F); // SORUNLAR 21: kullanici karari 2026-12-07 (orijinal 0.5)
    }

    @Override
    public float getFuelCapacity() {
        return 25000F;
    }

    @Override
    public float getMinEnginePitch() {
        return 0.8F;
    }

    @Override
    public float getMaxEnginePitch() {
        return 1.5F;
    }

    /** Tur 4: orijinalde vehicle romorkuna binemez. */
    @Override
    public boolean canMountTrailer() {
        return false;
    }
}
