package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.LandVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Mini bike (motosiklet), ADIM 16. Orijinal: MiniBikeEntity -> MotorcycleEntity -> LandVehicleEntity.
 * Ayar dosyasi mini_bike.json (kucuk motor, boyanabilir). Orijinal siniftan: maxSpeed 18, yakit 15000, tuketim 0.375, motor sesi go-kart, perde 0.5-1.8.
 */
public class MiniBikeEntity extends LandVehicleEntity {
    public MiniBikeEntity(EntityType<? extends MiniBikeEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("mini_bike"));
        this.setMaxSpeed(18F);
        this.setFuelConsumption(0.375F);
    }

    @Override
    public float getFuelCapacity() {
        return 15000F;
    }

    @Override
    public float getMaxEnginePitch() {
        return 1.8F;
    }

    /** Tur 1: orijinal shouldShowEngineSmoke / getEngineSmokePosition (egzoz dumani). */
    @Override
    protected boolean shouldShowEngineSmoke() {
        return true;
    }

    @Override
    protected net.minecraft.world.phys.Vec3 getEngineSmokePosition() {
        return new net.minecraft.world.phys.Vec3(0.0, 0.55, 0.0);
    }

    /** Tur 2: sahlanma (orijinal canWheelie; hiz pedinde on tekerlek kalkar). */
    @Override
    public boolean canWheelie() {
        return true;
    }
}
