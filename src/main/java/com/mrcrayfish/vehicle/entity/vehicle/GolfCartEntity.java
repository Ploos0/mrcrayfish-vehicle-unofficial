package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.LandVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Golf arabasi. Orijinal: GolfCartEntity -> LandVehicleEntity.
 * Akslar, govde olcegi (1.15), tekerlekler (1.1), 4 koltuk (onde surucu + yolcu, arkada 2 geriye bakan), motor turu
 * (elektrik motoru): assets/vehicle/vehicles/golf_cart.json (VehicleProperties).
 * Orijinal sinifta hiz/yakit ayari yoktu (varsayilanlar: maxSpeed 10, yakit 15000). Motor sesi bumper car sesi, perde 0.6-1.4.
 */
public class GolfCartEntity extends LandVehicleEntity {
    public GolfCartEntity(EntityType<? extends GolfCartEntity> type, Level level) {
        super(type, level);
        this.setFuelConsumption(0.3F); // SORUNLAR 21: kullanici karari 2026-12-07 (orijinal varsayilan 0.25)
        this.applyProperties(VehicleProperties.get("golf_cart"));
    }

    @Override
    public float getMinEnginePitch() {
        return 0.6F;
    }

    @Override
    public float getMaxEnginePitch() {
        return 1.4F;
    }

    /** Orijinal PoweredVehicleEntity varsayilani maxUpStep 1.0 (ATV gibi tam blok cikar). */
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
