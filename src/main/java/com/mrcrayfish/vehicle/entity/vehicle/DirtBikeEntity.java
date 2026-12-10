package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.LandVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Dirt bike (motosiklet), ADIM 16. Orijinal: DirtBikeEntity -> MotorcycleEntity -> LandVehicleEntity.
 * Ayar dosyasi dirt_bike.json (kucuk motor, boyanabilir, 2 koltuk). Orijinal siniftan: maxSpeed 18, en cok donus 35, yakit 20000, tuketim 0.35,
 * motor sesi dirt bike, perde 0.85-1.5. (Arka tekerlek kaldirma / wheelie henuz yok.)
 */
public class DirtBikeEntity extends LandVehicleEntity {
    public DirtBikeEntity(EntityType<? extends DirtBikeEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("dirt_bike"));
        this.setMaxSpeed(18F);
        this.setMaxTurnAngle(35);
        this.setFuelConsumption(0.42F); // SORUNLAR 21: kullanici karari 2026-12-07 (orijinal 0.35)
    }

    /** Orijinal: kucuk depo kapagi. */
    @Override
    public com.mrcrayfish.vehicle.entity.FuelPortType getFuelPortType() {
        return com.mrcrayfish.vehicle.entity.FuelPortType.SMALL;
    }

    @Override
    public float getFuelCapacity() {
        return 20000F;
    }

    @Override
    public float getMinEnginePitch() {
        return 0.85F;
    }

    @Override
    public float getMaxEnginePitch() {
        return 1.5F;
    }

    /** Tur 1: orijinal shouldShowEngineSmoke / getEngineSmokePosition (egzoz dumani). */
    @Override
    protected boolean shouldShowEngineSmoke() {
        return true;
    }

    @Override
    protected net.minecraft.world.phys.Vec3 getEngineSmokePosition() {
        return new net.minecraft.world.phys.Vec3(-0.0625, 1.25, -1.0);
    }

    /** Tur 2: sahlanma (orijinal canWheelie; hiz pedinde on tekerlek kalkar). */
    @Override
    public boolean canWheelie() {
        return true;
    }
}
