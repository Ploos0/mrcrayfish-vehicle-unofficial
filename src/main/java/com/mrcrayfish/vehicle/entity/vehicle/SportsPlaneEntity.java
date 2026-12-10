package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.PlaneEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Spor ucagi (Tur 4). Orijinal: SportsPlaneEntity -> PlaneEntity.
 * Ayar dosyasi sports_plane.json (buyuk motor, boyanabilir, tek koltuk). Orijinal siniftan: maxSpeed 25, en cok donus 25,
 * donus hassasiyeti 2, yakit kapasitesi 75000, tuketim 1.0, hizlanma pervane hiziyla orantili, romork baglanmaz.
 */
public class SportsPlaneEntity extends PlaneEntity {
    public float wheelSpeed;
    public float wheelRotation;
    public float prevWheelRotation;

    public float propellerSpeed;
    public float propellerRotation;
    public float prevPropellerRotation;

    public SportsPlaneEntity(EntityType<? extends SportsPlaneEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("sports_plane"));
        this.setMaxSpeed(25F);
        this.setMaxTurnAngle(25);
        this.setTurnSensitivity(2);
        this.setFuelConsumption(1.0F);
    }

    @Override
    public float getFuelCapacity() {
        return 75000F;
    }

    /** Orijinal SportsPlaneEntity#updateVehicle: tekerlek ve pervane donusu. */
    @Override
    protected void updateWheelRotations() {
        this.prevWheelRotation = this.wheelRotation;
        this.prevPropellerRotation = this.propellerRotation;

        if (this.onGround()) {
            this.wheelSpeed = this.currentSpeed / 30F;
        } else {
            this.wheelSpeed *= 0.95F;
        }
        this.wheelRotation -= (90F * this.wheelSpeed);

        if (this.canDrive() && this.getControllingPassenger() != null) {
            this.propellerSpeed += 1F;
            if (this.propellerSpeed > 120F) {
                this.propellerSpeed = 120F;
            }
        } else {
            this.propellerSpeed *= 0.95F;
        }
        this.propellerRotation += this.propellerSpeed;
    }

    @Override
    protected float getModifiedAccelerationSpeed() {
        return super.getModifiedAccelerationSpeed() * (this.propellerSpeed / 120F);
    }

    /** Orijinal: ucak romorka baglanmaz. */
    @Override
    public boolean canMountTrailer() {
        return false;
    }
}

