package com.mrcrayfish.vehicle.entity.trailer;

import com.mrcrayfish.vehicle.entity.TrailerEntity;
import com.mrcrayfish.vehicle.entity.VehicleEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Arac romorku (orijinal VehicleEntityTrailer): ustune bir arac park edilir (kucakta tasinan arac Shift + sag tikla romorka konur).
 * Cekme dili kutusu orijinal CONNECTION_BOX.
 */
public class VehicleEntityTrailer extends TrailerEntity {
    private static final AABB CONNECTION_BOX = box(-7, 4.3, 14, 7, 8.5, 24, 1.1);

    public VehicleEntityTrailer(EntityType<? extends VehicleEntityTrailer> type, Level level) {
        super(type, level);
        this.applyProperties(com.mrcrayfish.vehicle.entity.VehicleProperties.get("vehicle_trailer"));
    }

    @Override
    public double getHitchOffset() {
        return -25.0;
    }

    @Override
    public AABB getConnectionBox() {
        return CONNECTION_BOX;
    }

    @Override
    public boolean canBeColored() {
        return true;
    }

    /** Orijinal: sadece bir arac, bir tane. */
    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof VehicleEntity && this.getPassengers().isEmpty();
    }

    public double getPassengersRidingOffset() {
        return 8 * 0.0625;
    }

    /** Orijinal positionRider: aracin kendi "display.trailer" kaydirmasi, romorkun yonune cevrilmis; arac romorkla ayni yone bakar. */
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (passenger instanceof VehicleEntity vehicle && vehicle.getProperties() != null) {
            double[] o = vehicle.getProperties().getTrailerOffset();
            Vec3 offset = new Vec3(o[0], o[1], o[2]).yRot((float) Math.toRadians(-this.getYRot()));
            move.accept(passenger, this.getX() + offset.x, this.getY() + this.getPassengersRidingOffset() + offset.y, this.getZ() + offset.z);
            passenger.yRotO = this.yRotO;
            passenger.setYRot(this.getYRot());
        }
    }

    static AABB box(double x1, double y1, double z1, double x2, double y2, double z2, double scale) {
        return new AABB(x1 * 0.0625 * scale, y1 * 0.0625 * scale, z1 * 0.0625 * scale, x2 * 0.0625 * scale, y2 * 0.0625 * scale, z2 * 0.0625 * scale);
    }
}
