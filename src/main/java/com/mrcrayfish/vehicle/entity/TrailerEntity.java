package com.mrcrayfish.vehicle.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.InterpolationTracker;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.PositionPath;
import net.minecraft.core.PositionAndRotation;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Romork tabani. Orijinal 1.16.X TrailerEntity'nin BIREBIR portu: oyuncu ya da cekebilen arac romorku ceker (updatePullingMotion),
 * romork aracin cekme noktasina (towBar) bakar ve hitchOffset kadar arkasinda durur, yercekimi, cekilmiyorsa surtunme,
 * cok uzaklasinca kopma (orijinal Config.trailerDetachThreshold = 6.0).
 */
public abstract class TrailerEntity extends VehicleEntity {
    private static final EntityDataAccessor<Integer> PULLING_ENTITY =
            SynchedEntityData.defineId(TrailerEntity.class, EntityDataSerializers.INT);
    /** Orijinal Config.trailerDetachThreshold varsayilani. */
    public static final double DETACH_THRESHOLD = com.mrcrayfish.vehicle.VehicleConfig.TRAILER_DETACH_THRESHOLD;

    private Entity pullingEntity;

    public float wheelRotation;
    public float prevWheelRotation;
    // Orijinalde Entity.xo/yo/zo kullaniliyordu; tick basinda konum burada saklanir
    protected double prevX;
    protected double prevY;
    protected double prevZ;

    protected TrailerEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PULLING_ENTITY, -1);
    }

    /** Orijinal maxUpStep 1.0. */
    @Override
    public float maxUpStep() {
        return 1.0F;
    }

    /** Orijinal canMountTrailer: romork baska romorka binmez. */
    @Override
    public boolean canMountTrailer() {
        return false;
    }

    /** Orijinal canRide false: romorkun kendisi hicbir seye binmez. */
    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    /** Cekme dili kutusu (romorkun kendi ekseninde, blok). Sag tikla romork oyuncuya baglanir (orijinal CONNECTION_BOX). */
    public abstract AABB getConnectionBox();

    /** Depo kutusu (sag tikla depo acilir); yoksa null (orijinal CHEST_BOX, sadece depo romorku). */
    public AABB getChestBox() {
        return null;
    }

    /** Romorkun on ucu (cekme dili) ile cekme noktasi arasi: 1/16 blok, negatif. */
    public abstract double getHitchOffset();

    /** Romorkta hicbir sey yolcu olamaz (arac romorku haric). */
    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return false;
    }

    public Entity getPullingEntity() {
        return this.pullingEntity;
    }

    /** VehicleEntity#tick esleme icin (istemci baglantiyi bilsin). */
    public void setPullingEntityId(int id) {
        this.entityData.set(PULLING_ENTITY, id);
    }

    /** Orijinal setPullingEntity: oyuncu ya da (binmemis, cekebilen) arac cekebilir. */
    public boolean setPullingEntity(Entity puller) {
        if (puller instanceof Player
                || (puller instanceof VehicleEntity vehicle && puller.getVehicle() == null && vehicle.canTowTrailer())) {
            this.pullingEntity = puller;
            this.entityData.set(PULLING_ENTITY, puller.getId());
            return true;
        }
        this.pullingEntity = null;
        this.entityData.set(PULLING_ENTITY, -1);
        return false;
    }

    /** Bu oyuncunun cektigi romork (yoksa null). Orijinaldeki SyncedPlayerData TRAILER yerine yakindaki romorklara bakilir. */
    public static TrailerEntity pulledBy(Player player) {
        List<TrailerEntity> list = player.level().getEntitiesOfClass(TrailerEntity.class,
                new AABB(player.position(), player.position()).inflate(DETACH_THRESHOLD + 6.0), t -> t.getPullingEntity() == player);
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * ADIM 41 duzeltme (kullanici 22d): romorku ceken oyuncu/arac (ve onun yolculari) romorka carpmaz; yoksa oyuncu geri giderken
     * romorkun kutusuna takilir. Diger varliklar icin arac gibi kati kalir.
     */
    @Override
    public boolean canBeCollidedWith(Entity other) {
        if (this.pullingEntity != null && other != null) {
            Entity puller = this.pullingEntity;
            if (other == puller || other.getRootVehicle() == puller.getRootVehicle()) {
                return false;
            }
        }
        return super.canBeCollidedWith(other);
    }

    /**
     * ADIM 41 duzeltme (kullanici 22a): istemci romorku cekildigi surece kendi hesaplar (updatePullingMotion); sunucudan gelen
     * konum guncellemeleri yok sayilir, yoksa her guncellemede geri atip kasar. Cekilmiyorsa 3 adimli yumusatma (araclarla ayni).
     */
    @Override
    protected InterpolationHandler createInterpolationHandler() {
        InterpolationHandler linear = LinearInterpolationHandler.create(this, 3);
        return new InterpolationHandler() {
            private boolean pulled() {
                return TrailerEntity.this.pullingEntity != null;
            }

            @Override
            public InterpolationTracker interpolationTracker() {
                return linear.interpolationTracker();
            }

            @Override
            public PositionAndRotation target() {
                return linear.target();
            }

            @Override
            public boolean interpolateTo(PositionPath path, float yRot, float xRot, boolean onGround) {
                if (pulled()) {
                    return true; // yok say
                }
                return linear.interpolateTo(path, yRot, xRot, onGround);
            }

            @Override
            public void interpolate() {
                if (!pulled()) {
                    linear.interpolate();
                }
            }

            @Override
            public void applyPredictedMovement(Vec3 movement) {
                linear.applyPredictedMovement(movement);
            }

            @Override
            public boolean hasActiveInterpolation() {
                return !pulled() && linear.hasActiveInterpolation();
            }

            @Override
            public void cancel() {
                linear.cancel();
            }
        };
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public void tick() {
        this.prevX = this.getX();
        this.prevY = this.getY();
        this.prevZ = this.getZ();
        super.tick();
        this.onUpdateTrailer();
    }

    /** Orijinal TrailerEntity#onUpdateVehicle. */
    protected void onUpdateTrailer() {
        this.prevWheelRotation = this.wheelRotation;

        Vec3 motion = this.getDeltaMovement();
        this.setDeltaMovement(motion.x, motion.y - 0.08, motion.z);

        if (this.level().isClientSide()) {
            int entityId = this.entityData.get(PULLING_ENTITY);
            if (entityId != -1) {
                Entity entity = this.level().getEntity(entityId);
                if (entity instanceof Player || (entity instanceof VehicleEntity v && v.canTowTrailer())) {
                    this.pullingEntity = entity;
                } else if (this.pullingEntity != null) {
                    this.pullingEntity = null;
                }
            } else if (this.pullingEntity != null) {
                this.pullingEntity = null;
            }
        }

        if (this.pullingEntity != null && !this.level().isClientSide()) {
            // Orijinal PlayerTick: oyuncu Shift'e basinca romorku birakir
            if (this.pullingEntity instanceof Player p && p.isShiftKeyDown()) {
                this.setPullingEntity(null);
                return;
            }
            double threshold = DETACH_THRESHOLD + Math.abs(this.getHitchOffset() / 16.0) * this.getBodyScaleForHitch();
            if (this.pullingEntity.distanceTo(this) > threshold) {
                this.level().playSound(null, this.pullingEntity.blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
                this.setPullingEntity(null);
                return;
            }
        }

        if (this.pullingEntity != null) {
            if (!this.pullingEntity.isAlive()
                    || (this.pullingEntity instanceof VehicleEntity v && v.getTrailer() != this)) {
                this.pullingEntity = null;
                return;
            }
            this.updatePullingMotion();
        } else if (!this.level().isClientSide()) {
            motion = this.getDeltaMovement();
            // ADIM 41 duzeltme (kullanici 22b): surtunme hareket vektorune de uygulanir, yoksa birakilan romork sonsuza kadar kayar
            this.setDeltaMovement(motion.x * 0.75, motion.y, motion.z * 0.75);
            this.move(MoverType.SELF, this.getDeltaMovement());
            Vec3 after = this.getDeltaMovement();
            if (Math.abs(after.x) < 0.003 && Math.abs(after.z) < 0.003) {
                this.setDeltaMovement(0.0, after.y, 0.0);
            }
        }

        double dx = this.getX() - this.prevX;
        double dy = this.getY() - this.prevY;
        double dz = this.getZ() - this.prevZ;
        float speed = (float) (Math.sqrt(dx * dx + dy * dy + dz * dz) * 20.0);
        // ADIM 41 duzeltme (kullanici 22c): geri giderken tekerlek ters donsun (romorkun yerel +Z ekseni ileri)
        if (new Vec3(dx, 0.0, dz).yRot((float) Math.toRadians(this.getYRot())).z < 0.0) {
            speed = -speed;
        }
        this.wheelRotation -= 90F * (speed / 10F);
    }

    private double getBodyScaleForHitch() {
        return this.getProperties() != null ? this.getProperties().getBodyScale() : 1.0;
    }

    /** Orijinal updatePullingMotion. */
    private void updatePullingMotion() {
        Vec3 towBar = this.pullingEntity.position();
        if (this.pullingEntity instanceof VehicleEntity vehicle) {
            towBar = vehicle.getTowBarWorldPos();
        }

        this.setYRot((float) Math.toDegrees(Math.atan2(towBar.z - this.getZ(), towBar.x - this.getX()) - Math.toRadians(90.0)));
        double deltaRot = this.yRotO - this.getYRot();
        if (deltaRot < -180.0) {
            this.yRotO += 360.0F;
        } else if (deltaRot >= 180.0) {
            this.yRotO -= 360.0F;
        }

        Vec3 vec = new Vec3(0, 0, this.getHitchOffset() * 0.0625).yRot((float) Math.toRadians(-this.getYRot())).add(towBar);
        Vec3 motion = this.getDeltaMovement();
        this.setDeltaMovement(vec.x - this.getX(), motion.y, vec.z - this.getZ());
        this.move(MoverType.SELF, this.getDeltaMovement());
    }

    /** Yerel (romork eksenli) kutu icinde mi: tiklanan dunya noktasini romorkun kendi eksenine cevirir. */
    public Vec3 toLocal(Vec3 world) {
        return world.subtract(this.position()).yRot((float) Math.toRadians(this.getYRot()));
    }

    /** Sag tik: bin ya da bir sey yapma (romork binilmez). Alt siniflar (sivi, ekici...) kendi etkilesimini ekler. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        // Romork baglanti kutusu / depo kutusu: istemci tiklamayi TrailerClient yakalar (paket); burada sadece boya/cekic
        return super.interact(player, hand, location);
    }
}
