package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import com.mrcrayfish.vehicle.fluid.FluidBuckets;
import com.mrcrayfish.vehicle.fluid.TankStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Sivi karistirici (orijinal FluidMixerBlock). Kovayla sag tik, tiklanan YUZEYE gore depo secer (orijinal getCapability):
 * on yuz = Ender Sap girisi, sol yuz (saat yonunun tersi) = Blaze Juice girisi, sag yuz (saat yonu) = Fuelium cikisi.
 * Bos kova o depodan 1000 mB alir, dolu sivi kovasi o depoya bosalir. Baska durumlarda menu acilir.
 */
public class FluidMixerBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty ENABLED = BlockStateProperties.ENABLED;

    public FluidMixerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(ENABLED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ENABLED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidMixerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.FLUID_MIXER_BLOCK_ENTITY, FluidMixerBlockEntity::serverTick);
    }

    /** Tiklanan yuzeye gore depo (orijinal getCapability); ust/alt/arka yuz = yok. */
    private static TankStore tankForSide(FluidMixerBlockEntity be, BlockState state, Direction side) {
        Direction facing = state.getValue(FACING);
        if (side == facing.getCounterClockWise()) {
            return be.getTankBlaze();
        }
        if (side == facing) {
            return be.getTankEnderSap();
        }
        if (side == facing.getClockWise()) {
            return be.getTankFuelium();
        }
        return null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof FluidMixerBlockEntity be) {
            TankStore tank = tankForSide(be, state, hit.getDirection());
            if (tank != null && (FluidBuckets.drainToBucket(player, hand, stack, tank, level, pos)
                    || FluidBuckets.fillFromBucket(player, hand, stack, tank, level, pos))) {
                be.changed();
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof FluidMixerBlockEntity be) {
            player.openMenu(be);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null && level.getBlockEntity(pos) instanceof FluidMixerBlockEntity be) {
            CompoundTag tag = data.copyTag();
            be.getTankBlaze().set(tag.getStringOr("BlazeFluid", ""), tag.getIntOr("BlazeAmount", 0));
            be.getTankEnderSap().set(tag.getStringOr("SapFluid", ""), tag.getIntOr("SapAmount", 0));
            be.getTankFuelium().set(tag.getStringOr("FueliumFluid", ""), tag.getIntOr("FueliumAmount", 0));
            be.changed();
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && !player.isCreative() && level.getBlockEntity(pos) instanceof FluidMixerBlockEntity be) {
            ItemStack stack = new ItemStack(this);
            if (!be.getTankBlaze().isEmpty() || !be.getTankEnderSap().isEmpty() || !be.getTankFuelium().isEmpty()) {
                CompoundTag tag = new CompoundTag();
                tag.putString("BlazeFluid", be.getTankBlaze().getFluid());
                tag.putInt("BlazeAmount", be.getTankBlaze().getAmount());
                tag.putString("SapFluid", be.getTankEnderSap().getFluid());
                tag.putInt("SapAmount", be.getTankEnderSap().getAmount());
                tag.putString("FueliumFluid", be.getTankFuelium().getFluid());
                tag.putInt("FueliumAmount", be.getTankFuelium().getAmount());
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            }
            Block.popResource(level, pos, stack);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
