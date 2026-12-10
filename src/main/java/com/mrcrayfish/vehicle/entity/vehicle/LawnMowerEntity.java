package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.LandVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Cim bicme makinesi, ADIM 16. Orijinal: LawnMowerEntity -> LandVehicleEntity.
 * Ayar dosyasi lawn_mower.json (kucuk motor, boyanabilir). Orijinal siniftan: maxSpeed 8, yakit kapasitesi 5000, motor sesi ATV,
 * surerken onundeki calilari / cicekleri (BushBlock) keser ve dusurur.
 * Romork (storage trailer) henuz yok: esyalar yere duser.
 */
public class LawnMowerEntity extends LandVehicleEntity {
    public LawnMowerEntity(EntityType<? extends LawnMowerEntity> type, Level level) {
        super(type, level);
        this.setFuelConsumption(0.35F); // SORUNLAR 21: kullanici karari 2026-12-07 (orijinal varsayilan 0.25)
        this.applyProperties(VehicleProperties.get("lawn_mower"));
        this.setMaxSpeed(8F);
    }

    @Override
    public float getFuelCapacity() {
        return 5000F;
    }

    /** Orijinal updateVehicle: surucu varken onundeki BushBlock'lari kes (sunucuda). */
    @Override
    protected void updateVehicleState() {
        super.updateVehicleState();
        if (this.level().isClientSide() || this.getControllingPassenger() == null) {
            return;
        }
        AABB box = this.getBoundingBox().inflate(0.25);
        Vec3 look = this.getLookAngle().scale(0.5);
        int minX = (int) Math.floor(box.minX + look.x);
        int maxX = (int) Math.ceil(box.maxX + look.x);
        int minZ = (int) Math.floor(box.minZ + look.z);
        int maxZ = (int) Math.ceil(box.maxZ + look.z);
        int y = (int) Math.floor(box.minY + 0.5);
        for (int x = minX; x < maxX; x++) {
            for (int z = minZ; z < maxZ; z++) {
                BlockPos pos = new BlockPos(x, y, z);
                BlockState state = this.level().getBlockState(pos);
                if (state.getBlock() instanceof BushBlock) {
                    this.level().destroyBlock(pos, true, this);
                }
            }
        }
    }

    /** Tur 4: orijinalde romork cekebilir. */
    @Override
    public boolean canTowTrailer() {
        return true;
    }
}
