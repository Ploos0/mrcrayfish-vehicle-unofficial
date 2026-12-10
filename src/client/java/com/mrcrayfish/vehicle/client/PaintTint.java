package com.mrcrayfish.vehicle.client;

import com.mrcrayfish.vehicle.block.Paintable;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Boyanabilir bloklarin (is tezgahi, benzin pompasi) renk kaplamasi: blok varligindaki boya rengi; yoksa orijinal turuncu. */
public class PaintTint implements BlockTintSource {
    @Override
    public int color(BlockState state) {
        return 0xFF000000 | Paintable.DEFAULT_COLOR;
    }

    @Override
    public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof Paintable paintable) {
            return 0xFF000000 | Paintable.effective(paintable.getPaint());
        }
        return 0xFF000000 | Paintable.DEFAULT_COLOR;
    }
}