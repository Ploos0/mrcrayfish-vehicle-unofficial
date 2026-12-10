package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.LandVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Arazi araci (off roader). Orijinal: OffRoaderEntity -> LandVehicleEntity.
 * Akslar, govde olcegi (1.4), tekerlekler (1.4), 4 koltuk (onde surucu + yolcu, arkada 2), motor turu
 * (buyuk motor): assets/vehicle/vehicles/off_roader.json (VehicleProperties).
 * Orijinal sinifta: maxSpeed 18, yakit kapasitesi 25000, motor sesi surat teknesi sesi, perde 0.8-1.6.
 */
public class OffRoaderEntity extends LandVehicleEntity {
    public OffRoaderEntity(EntityType<? extends OffRoaderEntity> type, Level level) {
        super(type, level);
        this.setFuelConsumption(0.35F); // SORUNLAR 21: kullanici karari 2026-12-07 (orijinal varsayilan 0.25)
        this.applyProperties(VehicleProperties.get("off_roader"));
        this.setMaxSpeed(18F);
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
        return 1.6F;
    }

    /** Orijinal PoweredVehicleEntity varsayilani maxUpStep 1.0 (tam blok cikar). */
    public float maxUpStep() {
        return 1.0F;
    }

    /** Tur 2: orijinalde kilitlenebilir arac (anahtar). */
    @Override
    public boolean isLockable() {
        return true;
    }

    /** Tur 4: orijinalde vehicle romorkuna binemez. */
    @Override
    public boolean canMountTrailer() {
        return false;
    }
}
