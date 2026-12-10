package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.LandVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Buggy (dune buggy). Orijinal: DuneBuggyEntity -> LandVehicleEntity.
 * Akslar (5.3 / -5.7), govde olcegi (1.3), 3 tekerlek (onde tek tekerlek gidonla doner, arkada 2; olcek 0.625),
 * 1 koltuk (ortada surucu), motor turu (kucuk motor): assets/vehicle/vehicles/dune_buggy.json (VehicleProperties).
 * Orijinal siniftan: maxSpeed 10, maxUpStep 0.5, yakit kapasitesi 5000, motor sesi bumper car sesi. Boyanamaz (govde sari).
 */
public class DuneBuggyEntity extends LandVehicleEntity {
    public DuneBuggyEntity(EntityType<? extends DuneBuggyEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("dune_buggy"));
        this.setMaxSpeed(10F);
    }

    @Override
    public float getFuelCapacity() {
        return 5000F;
    }

    /** Orijinal maxUpStep 0.5 (yarim blok cikar). */
    public float maxUpStep() {
        return 0.5F;
    }
}
