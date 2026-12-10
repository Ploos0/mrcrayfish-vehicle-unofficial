package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.LandVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Traktor, ADIM 16. Orijinal: TractorEntity -> LandVehicleEntity.
 * Ayar dosyasi tractor.json (buyuk motor, boyanabilir; on tekerlek kucuk, arka tekerlek buyuk).
 * Orijinal siniftan: maxSpeed 6, donus hassasiyeti 3, motor sesi traktor, perde 0.8-1.6. (Motor gorunumu / duman / romork henuz yok.)
 */
public class TractorEntity extends LandVehicleEntity {
    public TractorEntity(EntityType<? extends TractorEntity> type, Level level) {
        super(type, level);
        this.setFuelConsumption(0.3125F); // SORUNLAR 21: kullanici karari 2026-12-07 (orijinal varsayilan 0.25)
        this.applyProperties(VehicleProperties.get("tractor"));
        this.setMaxSpeed(6F);
        this.setTurnSensitivity(3);
    }

    @Override
    public float getMinEnginePitch() {
        return 0.8F;
    }

    @Override
    public float getMaxEnginePitch() {
        return 1.6F;
    }

    /** Tur 1: orijinal shouldShowEngineSmoke / getEngineSmokePosition (egzoz dumani). */
    @Override
    protected boolean shouldShowEngineSmoke() {
        return true;
    }

    @Override
    protected net.minecraft.world.phys.Vec3 getEngineSmokePosition() {
        return new net.minecraft.world.phys.Vec3(-0.125, 1.9375, 1.125);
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

    /** Tur 4: orijinalde vehicle romorkuna binemez. */
    @Override
    public boolean canMountTrailer() {
        return false;
    }
}
