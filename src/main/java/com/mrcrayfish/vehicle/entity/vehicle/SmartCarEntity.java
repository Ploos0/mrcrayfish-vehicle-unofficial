package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.LandVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Smart car. Orijinal: SmartCarEntity -> LandVehicleEntity.
 * Akslar (12 / -12), govde olcegi (1.25), tekerlekler (0.938), 1 koltuk (ortada surucu), motor turu
 * (elektrik motoru), boyanabilir: assets/vehicle/vehicles/smart_car.json (VehicleProperties).
 * Orijinal siniftan: maxSpeed 15, maxUpStep 1.0, motor sesi bumper car sesi, perde 0.8-1.6. Yakit: varsayilan (15000).
 */
public class SmartCarEntity extends LandVehicleEntity {
    public SmartCarEntity(EntityType<? extends SmartCarEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("smart_car"));
        this.setMaxSpeed(15F);
    }

    @Override
    public float getMinEnginePitch() {
        return 0.8F;
    }

    @Override
    public float getMaxEnginePitch() {
        return 1.6F;
    }

    /** Orijinal maxUpStep 1.0 (tam blok cikar). */
    public float maxUpStep() {
        return 1.0F;
    }

    /** Tur 4: orijinalde romork cekebilir. */
    @Override
    public boolean canTowTrailer() {
        return true;
    }

    /** Tur 4: orijinalde vehicle romorkuna binemez. */
    @Override
    public boolean canMountTrailer() {
        return false;
    }
}
