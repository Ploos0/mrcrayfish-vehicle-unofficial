package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Yakit varili deposu (Tur 3). Kapasite blogun kendisinden (varil 40000, endustriyel 75000). */
public class FuelDrumBlockEntity extends FluidTankBlockEntity {
    public FuelDrumBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.FUEL_DRUM_BLOCK_ENTITY, pos, state);
    }

    @Override
    public int getCapacity() {
        return this.getBlockState().getBlock() instanceof FuelDrumBlock drum ? drum.getCapacity() : 40000;
    }
}
