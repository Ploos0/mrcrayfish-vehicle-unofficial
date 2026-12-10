package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.BoatEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Hiz teknesi (ADIM 15). Orijinal: SpeedBoatEntity -> BoatEntity.
 * Ayar dosyasi speed_boat.json (buyuk motor, boyanabilir, tek koltuk).
 * Orijinal siniftan: maxSpeed 20, donus hassasiyeti 10, yakit kapasitesi 25000, tuketim 0.75, motor sesi speed boat, perde 1.0-2.0.
 */
public class SpeedBoatEntity extends BoatEntity {
    public SpeedBoatEntity(EntityType<? extends SpeedBoatEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("speed_boat"));
        this.setMaxSpeed(20F);
        this.setTurnSensitivity(10);
        this.setFuelConsumption(1.2F); // SORUNLAR 21: kullanici karari 2026-12-07 (orijinal 0.75)
    }

    /** Orijinal: kucuk depo kapagi. */
    @Override
    public com.mrcrayfish.vehicle.entity.FuelPortType getFuelPortType() {
        return com.mrcrayfish.vehicle.entity.FuelPortType.SMALL;
    }

    @Override
    public float getFuelCapacity() {
        return 25000F;
    }

    @Override
    public float getMinEnginePitch() {
        return 1.0F;
    }

    @Override
    public float getMaxEnginePitch() {
        return 2.0F;
    }

    /** Kullanici testi (ADIM 15): karakter cok asagida oturuyordu; tekne tabaninin (-0.1) 0.3 uzeri. */
    @Override
    protected double getSeatLift() {
        return 0.2;
    }
}
