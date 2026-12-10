package com.mrcrayfish.vehicle.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;

/**
 * Su araci tabani (ADIM 14). Orijinal 1.16.X BoatEntity: durum (suda / su altinda / karada / havada), suda yuzme (kaldirma),
 * tekerlek YOK. Orijinaldeki deltaMovement kaldirmasi burada "verticalSpeed" ile yapilir (arac fizigi kendi hareketini kullanir).
 * Hizlanma sadece suda (orijinal wheelsOnGround = suda). Karada hizla durur.
 */
public abstract class BoatEntity extends PoweredVehicleEntity {
    protected enum State {
        IN_WATER, UNDER_WATER, UNDER_FLOWING_WATER, ON_LAND, IN_AIR
    }

    private static final double DEG_TO_RAD = 0.017453292519943295;

    /** Govde yana yatma acisi (derece, Z ekseni): cizici (tekne/jet ski) ve yolcu ayni degeri kullanir. */
    public float getTiltRoll(float partialTick) {
        float speed = net.minecraft.util.Mth.lerp(partialTick, this.prevCurrentSpeed, this.currentSpeed) / this.getMaxSpeed();
        float turn = net.minecraft.util.Mth.lerp(partialTick, this.prevTurnAngle, this.turnAngle) / this.getMaxTurnAngle();
        return turn * speed * -15.0F;
    }

    /** Govde bas kalkma acisi (derece, X ekseni): gaza basinca on kalkar. */
    public float getTiltPitch(float partialTick) {
        float speed = net.minecraft.util.Mth.lerp(partialTick, this.prevCurrentSpeed, this.currentSpeed) / this.getMaxSpeed();
        return -8.0F * Math.min(1.0F, speed);
    }

    protected State state = State.IN_AIR;
    protected State previousState = State.IN_AIR;
    private double waterLevel;

    protected BoatEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.setMaxTurnAngle(65); // orijinal; alt sinif degistirir
    }

    /** Teknede koltuk y'si oturak yuzeyi (modelde 8 = bank ustu); oyuncunun kalcasi oraya gelir (ayak = yuzey - 0.7, ayak-baglanti 0.6). */
    @Override
    protected double getSeatLift() {
        return -0.1;
    }

    /** Tekne koltuk x'i model yonunde (surucu -7 = modeldeki ilk bank). */
    @Override
    protected double getSeatXSign() {
        return 1.0;
    }

    @Override
    protected boolean canChangeWheels() {
        return false;
    }

    /**
     * Tur 1: su parcaciklari. Orijinal alüminyum tekne / hiz teknesi / jet ski createParticles: suda ve gaza basilirken
     * 5 sıçrama (SPLASH) + 5 kabarcik (BUBBLE), teknenin altinda rastgele noktalarda, arkaya dogru.
     */
    @Override
    protected void createParticles() {
        if (this.state != State.IN_WATER || !this.canDrive() || !this.isAcceleratingForward()) {
            return;
        }
        double yawRad = this.getYRot() * DEG_TO_RAD;
        double step = this.currentSpeed / 20.0;
        // Orijinal: -deltaMovement (aracin hareketinin tersi); burada hareket yonu = baktigi yon * hiz
        double mx = -(-Math.sin(yawRad) * step);
        double mz = -(Math.cos(yawRad) * step);
        double width = this.getBbWidth();
        double y = this.getBoundingBox().minY + 0.1;
        for (int i = 0; i < 5; i++) {
            this.level().addParticle(ParticleTypes.SPLASH,
                    this.getX() + (this.random.nextFloat() - 0.5) * width, y, this.getZ() + (this.random.nextFloat() - 0.5) * width,
                    mx * 4.0, 1.5, mz * 4.0);
        }
        for (int i = 0; i < 5; i++) {
            this.level().addParticle(ParticleTypes.BUBBLE,
                    this.getX() + (this.random.nextFloat() - 0.5) * width, y, this.getZ() + (this.random.nextFloat() - 0.5) * width,
                    mx * 2.0, 0.0, mz * 2.0);
        }
    }

    /** Orijinal updateVehicle: onceki durumu sakla, yeni durumu hesapla. */
    @Override
    protected void updateVehicleState() {
        this.previousState = this.state;
        this.state = this.computeState();
    }

    /** Orijinal updateGroundState: hizlanma sadece suda. */
    @Override
    protected boolean hasTraction() {
        return this.state == State.IN_WATER || this.state == State.UNDER_WATER;
    }

    /** Orijinal BoatEntity#updateVehicleMotion (yatay kisim) + donus (aksi olmayan arac: yRot -= deltaYaw). */
    @Override
    protected void updateVehicleMotion() {
        // Donus: orijinal updateTurning -> deltaYaw = wheelAngle * (hiz / 30) / 2; havada 2 kat
        double deltaYaw = this.wheelAngle * (this.currentSpeed / 30.0F) / 2.0F;
        if (this.state == State.IN_AIR) {
            deltaYaw *= 2.0;
        }
        this.setYRot(this.getYRot() - (float) deltaYaw);
        this.yawChange = (float) -deltaYaw;

        if (this.state == State.IN_WATER || this.state == State.UNDER_WATER) {
            double yawRad = this.getYRot() * DEG_TO_RAD;
            this.vehicleMotionX = -this.currentSpeed * (Math.sin(yawRad) / 20.0);
            this.vehicleMotionZ = this.currentSpeed * (Math.cos(yawRad) / 20.0);
        } else if (this.state == State.IN_AIR) {
            // Sudan ziplayinca ivmesini korur (orijinal: ivme deltaMovement'a gecer)
            this.vehicleMotionX *= 0.98;
            this.vehicleMotionZ *= 0.98;
        } else {
            this.vehicleMotionX *= 0.75;
            this.vehicleMotionZ *= 0.75;
        }
    }

    /** Orijinal BoatEntity#updateVehicleMotion (dikey kisim): suda yuzme, su altindaysa yukari it, havada yercekimi. */
    @Override
    protected void applyGravity() {
        switch (this.state) {
            case UNDER_WATER -> this.verticalSpeed += 0.08;
            case IN_WATER -> {
                double normalSpeed = Math.abs(this.currentSpeed) / this.getMaxSpeed();
                double target = this.waterLevel - 0.35 + 0.25 * Math.min(1.0, normalSpeed);
                double floatingY = (target - this.getY()) / this.getBbHeight();
                this.verticalSpeed += floatingY * 0.05;
                if (Math.abs(floatingY) < 0.1 && this.verticalSpeed > 0 && Math.abs(this.verticalSpeed) < 0.1) {
                    this.setPos(this.getX(), target, this.getZ());
                    this.verticalSpeed = 0.0;
                }
                this.verticalSpeed *= 0.75;
            }
            default -> this.verticalSpeed -= 0.08; // havada / karada / akan suyun altinda
        }
    }

    // ---------------------------------------------------------------- durum

    private State computeState() {
        State under = this.getUnderwaterState();
        if (under != null) {
            return under;
        }
        if (this.checkInWater()) {
            return State.IN_WATER;
        }
        return this.onGround() ? State.ON_LAND : State.IN_AIR;
    }

    /** Orijinal checkInWater: kutunun tabani suyun icinde mi; su seviyesini de bulur. */
    private boolean checkInWater() {
        AABB box = this.getBoundingBox();
        int minX = (int) Math.floor(box.minX);
        int maxX = (int) Math.ceil(box.maxX);
        int minY = (int) Math.floor(box.minY);
        int maxY = (int) Math.ceil(box.minY + 0.001);
        int minZ = (int) Math.floor(box.minZ);
        int maxZ = (int) Math.ceil(box.maxZ);
        boolean inWater = false;
        this.waterLevel = -Double.MAX_VALUE;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = minX; x < maxX; x++) {
            for (int y = minY; y < maxY; y++) {
                for (int z = minZ; z < maxZ; z++) {
                    pos.set(x, y, z);
                    FluidState fluid = this.level().getFluidState(pos);
                    if (fluid.is(FluidTags.WATER)) {
                        double level = y + fluid.getHeight(this.level(), pos);
                        this.waterLevel = Math.max(level, this.waterLevel);
                        inWater |= box.minY < level;
                    }
                }
            }
        }
        return inWater;
    }

    /** Orijinal getUnderwaterState: kutunun tepesi suyun altindaysa. */
    private State getUnderwaterState() {
        AABB box = this.getBoundingBox();
        double height = box.maxY + 0.001;
        int minX = (int) Math.floor(box.minX);
        int maxX = (int) Math.ceil(box.maxX);
        int minY = (int) Math.floor(box.maxY);
        int maxY = (int) Math.ceil(height);
        int minZ = (int) Math.floor(box.minZ);
        int maxZ = (int) Math.ceil(box.maxZ);
        boolean underWater = false;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = minX; x < maxX; x++) {
            for (int y = minY; y < maxY; y++) {
                for (int z = minZ; z < maxZ; z++) {
                    pos.set(x, y, z);
                    FluidState fluid = this.level().getFluidState(pos);
                    if (fluid.is(FluidTags.WATER) && height < y + fluid.getHeight(this.level(), pos)) {
                        if (!fluid.isSource()) {
                            return State.UNDER_FLOWING_WATER;
                        }
                        underWater = true;
                    }
                }
            }
        }
        return underWater ? State.UNDER_WATER : null;
    }

    /** Cizim icin: suda mi (parcacik/ileride ses). */
    public boolean isInWaterState() {
        return this.state == State.IN_WATER;
    }
}
