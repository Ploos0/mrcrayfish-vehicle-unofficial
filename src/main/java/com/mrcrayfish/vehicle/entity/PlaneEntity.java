package com.mrcrayfish.vehicle.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Ucak tabani (Tur 4). Orijinal 1.16.X PlaneEntity BIREBIR: hiz/kalkis/donus formulleri ayni sayilarla.
 * Orijinaldeki deltaMovement.y burada "verticalSpeed" ile tutulur (arac fizigi kendi hareketini kullanir).
 * Burun yukari/asagi (FlapDirection) sadece suruculuk yapan oyuncunun istemcisinde okunur; fizik orada hesaplandigi icin
 * ag paketi gerekmez (orijinaldeki MessageFlaps yerine).
 */
public abstract class PlaneEntity extends PoweredVehicleEntity {
    public enum FlapDirection {
        UP, DOWN, NONE;

        public static FlapDirection fromInput(boolean up, boolean down) {
            return up && !down ? UP : down && !up ? DOWN : NONE;
        }
    }

    /** Donus acisi (yana yatis icin): surucunun istemcisi paketle bildirir, sunucu herkese esitler (ADIM 49). */
    private static final EntityDataAccessor<Float> SYNCED_TURN =
            SynchedEntityData.defineId(PlaneEntity.class, EntityDataSerializers.FLOAT);

    private FlapDirection flapDirection = FlapDirection.NONE;
    private float lift;
    private float deltaYaw;

    public float prevBodyRotationX;
    public float prevBodyRotationZ;
    public float bodyRotationX;
    public float bodyRotationZ;

    protected PlaneEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.setMaxSpeed(25F);
        this.setTurnSensitivity(5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SYNCED_TURN, 0.0F);
    }

    public void setSyncedTurn(float turnAngle) {
        this.entityData.set(SYNCED_TURN, turnAngle);
    }

    public void setFlapDirection(FlapDirection flapDirection) {
        this.flapDirection = flapDirection;
    }

    public FlapDirection getFlapDirection() {
        return this.flapDirection;
    }

    public boolean isFlying() {
        return !this.onGround();
    }

    /** Orijinal PlaneEntity#onClientUpdate: govde yatisi (cizim icin). Herkesin istemcisinde. */
    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() && this.getControllingPassenger() == null && this.entityData.get(SYNCED_TURN) != 0.0F) {
            this.entityData.set(SYNCED_TURN, 0.0F);
        }
        if (this.level().isClientSide()) {
            this.prevBodyRotationX = this.bodyRotationX;
            this.prevBodyRotationZ = this.bodyRotationZ;
            if (this.isFlying()) {
                double dy = this.isLocalInstanceAuthoritative() ? this.verticalSpeed : (this.getY() - this.yo);
                this.bodyRotationX = (float) Math.toDegrees(Math.atan2(dy, this.currentSpeed / 20F));
                float turn = this.isLocalInstanceAuthoritative() && this.getControllingPassenger() != null ? this.turnAngle : this.entityData.get(SYNCED_TURN);
                this.bodyRotationZ = (turn / (float) this.getMaxTurnAngle()) * 20F;
            } else {
                this.bodyRotationX *= 0.5F;
                this.bodyRotationZ *= 0.5F;
            }
        }
    }

    /** Orijinal PlaneEntity#updateVehicleMotion. */
    @Override
    protected void updateVehicleMotion() {
        this.setYRot(this.getYRot() - this.deltaYaw); // orijinal PoweredVehicleEntity: yRot -= deltaYaw
        this.yawChange = -this.deltaYaw;
        float f1 = (float) Math.sin(this.getYRot() * 0.017453292F) / 20F; // 20 tick'e bol
        float f2 = (float) Math.cos(this.getYRot() * 0.017453292F) / 20F;

        this.updateLift();

        this.vehicleMotionX = -this.currentSpeed * f1;
        this.vehicleMotionZ = this.currentSpeed * f2;
        this.verticalSpeed += this.lift - 0.05;
    }

    /** Ucakta yercekimi updateVehicleMotion icindeki -0.05'tir. */
    @Override
    protected void applyGravity() {
    }

    @Override
    protected boolean hasTraction() {
        return this.onGround();
    }

    /** Orijinal PlaneEntity#updateSpeed. */
    @Override
    protected void updateSpeed(boolean driven) {
        this.lift = 0;
        if (driven && this.hasEngine()) {
            AccelerationDirection acceleration = this.getAcceleration();
            if (this.canDrive() && acceleration == AccelerationDirection.FORWARD) {
                if (this.verticalSpeed < 0) {
                    this.verticalSpeed *= 0.95;
                }
                float accelerationSpeed = this.getModifiedAccelerationSpeed() * this.getAccelerationMultiplier();
                if (this.currentSpeed < this.getActualMaxSpeed()) {
                    this.currentSpeed += accelerationSpeed;
                }
                this.lift = 0.051F * (Math.min(this.currentSpeed, 15F) / 15F);
            } else if (acceleration == AccelerationDirection.REVERSE) {
                if (this.isFlying()) {
                    this.currentSpeed *= 0.95F;
                } else {
                    this.currentSpeed *= 0.9F;
                }
            }

            if (acceleration != AccelerationDirection.FORWARD) {
                if (this.isFlying()) {
                    this.currentSpeed *= 0.995F;
                } else {
                    this.currentSpeed *= 0.98F;
                }
                this.lift = 0.04F * (Math.min(this.currentSpeed, 15F) / 15F);
            }
        } else {
            if (this.isFlying()) {
                this.currentSpeed *= 0.98F;
            } else {
                // SORUNLAR 23c (kullanici istegi, ORIJINALDEN SAPMA): orijinal 0.85; surucusuz ucak yerde ~2 kat daha uzun gider
                this.currentSpeed *= 0.925F;
            }
        }
    }

    /** Orijinal PlaneEntity#updateTurning. */
    @Override
    protected void updateTurning(boolean driven) {
        TurnDirection direction = this.getTurnDirection();
        if (driven && direction != TurnDirection.FORWARD) {
            this.turnAngle += direction.getDir() * this.getTurnSensitivity();
            if (Math.abs(this.turnAngle) > this.getMaxTurnAngle()) {
                this.turnAngle = this.getMaxTurnAngle() * direction.getDir();
            }
        } else {
            this.turnAngle *= 0.95;
        }

        if (this.isFlying()) {
            this.wheelAngle = this.turnAngle * Math.max(0.25F, 1.0F - Math.abs(Math.min(this.currentSpeed, 30F) / 30F));
        } else {
            this.wheelAngle = this.turnAngle * Math.abs(Math.min(this.currentSpeed, 30F) / 30F);
        }

        this.deltaYaw = this.wheelAngle;

        if (this.isFlying()) {
            this.deltaYaw *= 0.5;
        } else {
            this.deltaYaw *= 0.5 * (0.5 + 0.5 * (1.0F - Math.min(this.currentSpeed, 15F) / 15F));
        }
    }

    /** Orijinal PlaneEntity#updateLift. */
    private void updateLift() {
        FlapDirection flap = this.getFlapDirection();
        if (flap == FlapDirection.UP) {
            this.lift += 0.04F * (Math.min(Math.max(this.currentSpeed - 5F, 0F), 15F) / 15F);
        } else if (flap == FlapDirection.DOWN) {
            this.lift -= 0.06F * (Math.min(this.currentSpeed, 15F) / 15F);
        }
    }

    /** Orijinal: inis yaparken dusme hasari yok (ne ucak ne yolcu). */
    @Override
    public boolean causeFallDamage(double distance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }

    @Override
    protected boolean canChangeWheels() {
        return false;
    }
}
