package com.mrcrayfish.vehicle.entity.trailer;

import com.mrcrayfish.vehicle.entity.InventoryTrailerEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Depo romorku (orijinal StorageTrailerEntity): 27 yuvali sandik; baska romork cekebilir. */
public class StorageTrailerEntity extends InventoryTrailerEntity {
    private static final AABB CONNECTION_BOX = VehicleEntityTrailer.box(-6, 4.2, 9, 6, 8.3, 17, 1.1);
    private static final AABB CHEST_BOX = new AABB(-0.4375, 0.475, -0.4375, 0.4375, 1.34, 0.4375);

    public StorageTrailerEntity(EntityType<? extends StorageTrailerEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("storage_trailer"));
    }

    @Override
    public double getHitchOffset() {
        return -16.0 * 1.1;
    }

    @Override
    public AABB getConnectionBox() {
        return CONNECTION_BOX;
    }

    @Override
    public AABB getChestBox() {
        return CHEST_BOX;
    }

    @Override
    public boolean canBeColored() {
        return true;
    }

    @Override
    public boolean canTowTrailer() {
        return true;
    }
}
