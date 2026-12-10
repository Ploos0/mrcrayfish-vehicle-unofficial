package com.mrcrayfish.vehicle.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Kara araci. Orijinal 1.16.X LandVehicleEntity#updateVehicleMotion (on/arka aks modeli) BIREBIR.
 * Aks uzakliklari 1/16 blok biriminde (orijinal assets/vehicle/vehicles/*.json "axles").
 * Degerler arac ayar dosyasindan (VehicleProperties) okunur.
 */
public abstract class LandVehicleEntity extends PoweredVehicleEntity {
    private static final double DEG_TO_RAD = 0.017453292519943295;

    /** Drift ek acisi: surucunun istemcisi hesaplar, paketle sunucuya, oradan herkese gider (cizim icin). */
    private static final EntityDataAccessor<Float> ADDITIONAL_YAW =
            SynchedEntityData.defineId(LandVehicleEntity.class, EntityDataSerializers.FLOAT);

    public float drifting;
    public float additionalYaw;
    public float prevAdditionalYaw;
    private boolean driftInput;

    private float wheelScaleY = 1.0F;
    private double bodyScale = 1.0; // orijinal "position.body.scale" (go-kart 1.0, ATV 1.25)
    private double wheelSide = 9.0; // tekerlek yan uzakligi (1/16 blok, olceksiz; go-kart 9, ATV 4)
    private boolean hasAxles;
    private double frontAxle;
    private double rearAxle;

    protected LandVehicleEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ADDITIONAL_YAW, 0.0F);
    }

    /** Sadece surucunun istemcisinde: Bosluk (orijinal VehicleHelper#isDrifting) basili mi. */
    public void setDriftInput(boolean drift) {
        this.driftInput = drift;
    }

    /** Sunucu: surucunun istemcisinden gelen drift ek acisi. */
    public void setSyncedAdditionalYaw(float yaw) {
        this.entityData.set(ADDITIONAL_YAW, Mth.clamp(yaw, -90.0F, 90.0F));
    }

    @Override
    protected boolean isDrifting() {
        return this.driftInput;
    }

    @Override
    public float getAdditionalYaw() {
        return this.additionalYaw;
    }

    @Override
    public float getRenderAdditionalYaw(float partialTick) {
        return Mth.lerp(partialTick, this.prevAdditionalYaw, this.additionalYaw);
    }

    @Override
    public void tick() {
        this.prevAdditionalYaw = this.additionalYaw;
        if (!this.level().isClientSide() && this.getControllingPassenger() == null && this.additionalYaw != 0.0F) {
            // Orijinal removePassenger: surucu inince arac simdiki gorunen yonde kalir, ek aci sifirlanir
            this.setYRot(this.getYRot() - this.additionalYaw);
            this.additionalYaw = 0.0F;
            this.drifting = 0.0F;
            this.prevAdditionalYaw = 0.0F;
            this.entityData.set(ADDITIONAL_YAW, 0.0F);
        }
        super.tick();
        if (this.getControllingPassenger() == null || !this.isLocalInstanceAuthoritative()) {
            this.additionalYaw = this.entityData.get(ADDITIONAL_YAW);
        }
    }

    /** Orijinal LandVehicleEntity#updateDrifting. */
    @Override
    protected void updateDrifting(boolean driven) {
        if (!driven) {
            this.driftInput = false;
        }
        if (driven && this.driftInput) {
            if (this.getTurnDirection() != TurnDirection.FORWARD) {
                if (this.getAcceleration() == AccelerationDirection.FORWARD) {
                    this.currentSpeed *= 0.975F;
                }
                this.drifting = Math.min(1.0F, this.drifting + 0.025F);
            }
        } else {
            this.drifting *= 0.95F;
            if (this.drifting < 0.001F) {
                this.drifting = 0.0F;
            }
        }
        float actualSpeed = (this.currentSpeed + this.currentSpeed * this.speedMultiplier) / this.getActualMaxSpeed();
        this.additionalYaw = 25.0F * this.drifting * (this.turnAngle / (float) this.getMaxTurnAngle())
                * Math.min(this.getActualMaxSpeed(), actualSpeed * 2.0F);
    }

    /** Orijinal renderWheelAngle: driftte on tekerlekler ters yone kirilir. Drift yokken eski (onayli) davranis. */
    @Override
    protected void updateRenderWheelAngle() {
        if (this.drifting <= 0.0F && !this.driftInput) {
            super.updateRenderWheelAngle();
            return;
        }
        float ratio = this.turnAngle / (float) this.getMaxTurnAngle();
        float target = this.driftInput
                ? -35.0F * ratio * (this.currentSpeed / this.getMaxSpeed())
                : this.wheelAngle - 35.0F * ratio * this.drifting;
        this.renderWheelAngle += (target - this.renderWheelAngle) * (this.driftInput ? 0.35F : 0.5F);
    }

    /**
     * Ayar dosyasindan: akslar (lengthToFront / lengthToRear, 1/16 blok), govde olcegi (position.body.scale;
     * aks uzakliklari da bununla olceklenir), tekerlek yan uzakligi (wheels.offset x) ve tekerlek olcegi
     * (wheels.scale; yuvarlanma hizini belirler).
     */
    @Override
    protected void applyProperties(VehicleProperties properties) {
        super.applyProperties(properties);
        this.hasAxles = properties.hasAxles();
        this.frontAxle = properties.getFrontAxle();
        this.rearAxle = properties.getRearAxle();
        this.bodyScale = properties.getBodyScale();
        this.wheelSide = properties.getWheelSide();
        this.wheelScaleY = properties.getWheelScale();
    }

    /** Orijinal LandVehicleEntity#updateWheels: cevre 24 (1/16 blok) * olcek; derece = (hiz*16/cevre) * 20. */
    @Override
    protected void updateWheelRotations() {
        double circumference = 24.0 * 1.0 * this.wheelScaleY;
        double rotation = (this.currentSpeed * 16.0) / circumference;
        if (!this.charging) { // orijinal: sarjda on tekerlek donmez
            this.frontWheelRotation -= (float) (rotation * 20.0);
        }
        this.rearWheelRotation -= (float) (rotation * 20.0);
    }

    @Override
    protected boolean canCharge() {
        return true;
    }

    /** 4 tekerlek: yan aralik ve on/arka konum ayar dosyasindan (zemin carpani icin). */
    @Override
    protected double[][] getWheelOffsets() {
        if (!this.hasAxles) {
            return new double[0][];
        }
        double side = this.wheelSide * this.bodyScale / 16.0;
        double front = this.frontAxle * this.bodyScale / 16.0;
        double rear = this.rearAxle * this.bodyScale / 16.0;
        return new double[][] {{side, front}, {-side, front}, {side, rear}, {-side, rear}};
    }

    /** Arkadan direksiyonlu mu (on aks arka akstan geride)? */
    public boolean isRearWheelSteering() {
        return this.hasAxles && this.frontAxle < this.rearAxle;
    }

    @Override
    protected void updateVehicleMotion() {
        // Tur 1: hiz pedi carpani (orijinal: en fazla 1.0, hiz = hiz + hiz * carpan)
        double speed = this.currentSpeed * (1.0F + Math.min(this.speedMultiplier, 1.0F));
        double bodyScale = this.bodyScale; // orijinal "position.body.scale" (go-kart 1.0, ATV 1.25)

        // ADIM 51c SARJ (orijinal LandVehicleEntity): sarjda arac yerinde doner (on aks yayi), ilerlemez
        if (this.hasAxles && this.charging && this.getAcceleration() ==AccelerationDirection.CHARGING) {
            double frontZ = this.frontAxle * 0.0625 * bodyScale;
            Vec3 frontAxel = new Vec3(0, 0, frontZ);
            Vec3 nextFrontAxel = frontAxel.yRot((this.turnAngle / 20F) * (float) DEG_TO_RAD);
            Vec3 deltaAxel = frontAxel.subtract(nextFrontAxel).yRot((float) (-this.getYRot() * DEG_TO_RAD));
            double deltaYaw = -this.turnAngle / 20F;
            this.setYRot(this.getYRot() + (float) deltaYaw);
            this.yawChange = (float) deltaYaw;
            this.vehicleMotionX = (float) deltaAxel.x;
            this.vehicleMotionZ = (float) deltaAxel.z;
            return;
        }

        if (this.hasAxles) {
            double frontZ = this.frontAxle * 0.0625 * bodyScale;
            double rearZ = this.rearAxle * 0.0625 * bodyScale;
            double step = speed / 20.0;
            double wheelRad = this.wheelAngle * DEG_TO_RAD;

            // nextFrontAxelVec = (0,0,step).yRot(wheelAngle) + front ; nextRearAxelVec = (0,0,step) + rear
            double nextFrontX = step * Math.sin(wheelRad);
            double nextFrontZ = step * Math.cos(wheelRad) + frontZ;
            double nextRearX = 0.0;
            double nextRearZ = step + rearZ;

            double deltaYaw = Math.toDegrees(Math.atan2(nextRearZ - nextFrontZ, nextRearX - nextFrontX)) + 90.0;
            if (this.isRearWheelSteering()) {
                deltaYaw -= 180.0;
            }
            this.setYRot(this.getYRot() + (float) deltaYaw);
            this.yawChange = (float) deltaYaw;

            // nextVehicleVec = orta nokta - eksenlerin orta noktasi, sonra aracin yonune cevrilir
            double midX = (nextFrontX + nextRearX) * 0.5 * bodyScale;
            double midZ = ((nextFrontZ + nextRearZ) * 0.5 - (frontZ + rearZ) * 0.5) * bodyScale;
            double angle = (-this.getYRot() + 90.0) * DEG_TO_RAD;
            double vecX = midX * Math.cos(angle) + midZ * Math.sin(angle);
            double vecZ = midZ * Math.cos(angle) - midX * Math.sin(angle);

            double targetRotation = Math.toDegrees(Math.atan2(vecZ, vecX));
            double sign = speed > 0 ? 1.0 : -1.0;
            double f1 = Math.sin(targetRotation * DEG_TO_RAD) / 20.0 * sign;
            double f2 = Math.cos(targetRotation * DEG_TO_RAD) / 20.0 * sign;
            this.vehicleMotionX = -speed * f1;
            this.vehicleMotionZ = speed * f2;
        } else {
            // Aksi olmayan araclar (orijinal yedek yol)
            double deltaYaw = this.wheelAngle * (speed / 30.0) / 2.0;
            this.setYRot(this.getYRot() - (float) deltaYaw);
            this.yawChange = (float) -deltaYaw;
            double yawRad = this.getYRot() * DEG_TO_RAD;
            this.vehicleMotionX = -speed * (Math.sin(yawRad) / 20.0);
            this.vehicleMotionZ = speed * (Math.cos(yawRad) / 20.0);
        }
    }

    /** Orijinal LandVehicleEntity#getModifiedAccelerationSpeed: romork cekerken yavas hizlanir (romorkta arac varsa daha da yavas). */
    @Override
    protected float getModifiedAccelerationSpeed() {
        TrailerEntity trailer = this.getTrailer();
        if (trailer != null) {
            if (!trailer.getPassengers().isEmpty()) {
                return super.getModifiedAccelerationSpeed() * 0.5F;
            }
            return super.getModifiedAccelerationSpeed() * 0.8F;
        }
        return super.getModifiedAccelerationSpeed();
    }
}