package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.LandVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Go-kart. Orijinal: GoKartEntity -> LandVehicleEntity -> PoweredVehicleEntity -> VehicleEntity.
 * Akslar, tekerlekler, koltuk, motor turu, boyanabilirlik: assets/vehicle/vehicles/go_kart.json (VehicleProperties).
 * Asagidakiler orijinalde de arac sinifindaydi: maxSpeed 20, maxUpStep 0.625, yakit tuketimi 0.5, motor ses perdesi 0.8-1.6.
 */
public class GoKartEntity extends LandVehicleEntity {
    public GoKartEntity(EntityType<? extends GoKartEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("go_kart"));
        this.setMaxSpeed(20F);
        this.setFuelConsumption(0.6F); // SORUNLAR 21: kullanici karari 2026-12-07 (orijinal 0.5)
    }

    @Override
    public float getMinEnginePitch() {
        return 0.8F;
    }

    @Override
    public float getMaxEnginePitch() {
        return 1.6F;
    }

    /**
     * Orijinal maxUpStep = 0.625 (yarim blok + biraz). Bilerek @Override YOK: 26.3'te vanilla
     * metot adi ayniysa otomatik gecersiz kilar; farkliysa derlemeyi bozmaz (log'a bakip duzeltiriz).
     */
    public float maxUpStep() {
        return 0.625F;
    }

    /** Tur 1: orijinal shouldShowEngineSmoke / getEngineSmokePosition (egzoz dumani). */
    @Override
    protected boolean shouldShowEngineSmoke() {
        return true;
    }

    @Override
    protected net.minecraft.world.phys.Vec3 getEngineSmokePosition() {
        return new net.minecraft.world.phys.Vec3(0.0, 0.55, -0.9);
    }
}
