package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.BoatEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Jet ski (ADIM 15). Orijinal: JetSkiEntity -> BoatEntity.
 * Ayar dosyasi jet_ski.json (kucuk motor, boyanabilir, 2 koltuk, govde olcegi 1.25).
 * Orijinal siniftan: maxSpeed 15, donus hassasiyeti 10, tuketim 0.5, motor sesi speed boat, perde 1.2-2.2.
 */
public class JetSkiEntity extends BoatEntity {
    public JetSkiEntity(EntityType<? extends JetSkiEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("jet_ski"));
        this.setMaxSpeed(15F);
        this.setTurnSensitivity(10);
        this.setFuelConsumption(0.7F); // SORUNLAR 21: kullanici karari 2026-12-07 (orijinal 0.5)
    }

    /** Orijinal: kucuk depo kapagi. */
    @Override
    public com.mrcrayfish.vehicle.entity.FuelPortType getFuelPortType() {
        return com.mrcrayfish.vehicle.entity.FuelPortType.SMALL;
    }

    @Override
    public float getMinEnginePitch() {
        return 1.2F;
    }

    @Override
    public float getMaxEnginePitch() {
        return 2.2F;
    }

    /** Kullanici testi (ADIM 15): karakter cok asagida oturuyordu; tekne tabaninin (-0.1) 0.3 uzeri. */
    @Override
    protected double getSeatLift() {
        return 0.2;
    }
}
