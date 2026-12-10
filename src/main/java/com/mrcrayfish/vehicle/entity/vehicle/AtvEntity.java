package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.LandVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * ATV (dort tekerlekli motor). Orijinal: ATVEntity -> LandVehicleEntity.
 * Akslar, govde olcegi (1.25), tekerlekler, 2 koltuk (surucu + yolcu), motor turu: assets/vehicle/vehicles/atv.json (VehicleProperties).
 * Asagidakiler orijinalde de arac sinifindaydi: maxSpeed 15, yakit kapasitesi 20000.
 */
public class AtvEntity extends LandVehicleEntity {
    public AtvEntity(EntityType<? extends AtvEntity> type, Level level) {
        super(type, level);
        this.setFuelConsumption(0.3F); // SORUNLAR 21: kullanici karari 2026-12-07 (orijinal varsayilan 0.25)
        this.applyProperties(VehicleProperties.get("atv"));
        this.setMaxSpeed(15F);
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

    /** Orijinal PoweredVehicleEntity varsayilani maxUpStep 1.0: ATV tam blok cikar (go-kart 0.625, cikamaz). */
    public float maxUpStep() {
        return 1.0F;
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
