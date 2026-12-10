package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.ModSounds;
import com.mrcrayfish.vehicle.entity.LandVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Carpisan araba (bumper car), ADIM 16. Orijinal: BumperCarEntity -> LandVehicleEntity.
 * Ayar dosyasi bumper_car.json (elektrik motoru, boyanabilir, tek koltuk, govde olcegi 1.2).
 * Orijinal siniftan: maxSpeed 10, donus hassasiyeti 20, maxUpStep 0.625, baska carpisan arabaya carpinca geri teper + "bonk" sesi, perde en cok 0.8.
 */
public class BumperCarEntity extends LandVehicleEntity {
    public BumperCarEntity(EntityType<? extends BumperCarEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("bumper_car"));
        this.setMaxSpeed(10F);
        this.setTurnSensitivity(20);
    }

    /** Orijinal push: icinde biri olan arac baska bir carpisan arabaya degerse teper, hizi dusurur. */
    @Override
    public void push(Entity other) {
        if (other instanceof BumperCarEntity && this.isVehicle()) {
            if (!this.level().isClientSide()) {
                this.launch(new Vec3(this.vehicleMotionX * 2.0, 0.0, this.vehicleMotionZ * 2.0));
                float normal = this.getMaxSpeed() == 0.0F ? 0.0F : Math.abs(this.currentSpeed) / this.getMaxSpeed();
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                        ModSounds.ENTITY_BUMPER_CAR_BONK, SoundSource.NEUTRAL, 1.0F, 0.6F + 0.1F * normal);
            }
            this.currentSpeed *= 0.25F;
        }
    }

    @Override
    public float getMinEnginePitch() {
        return 0.5F;
    }

    @Override
    public float getMaxEnginePitch() {
        return 0.8F;
    }

    /** Orijinal maxUpStep 0.625. */
    public float maxUpStep() {
        return 0.625F;
    }
}