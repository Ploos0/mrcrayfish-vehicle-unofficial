package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import com.mrcrayfish.vehicle.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Sivi pompasi (orijinal FluidPumpBlock). Konuldugu yuzun yonune bakar (FACING = tiklanan yuz); pompanin ARKASINDAKI depodan
 * ceker. Wrench ile pompa govdesine sag tik = guc modu degisir.
 */
public class FluidPumpBlock extends FluidPipeBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

    public static final VoxelShape[] PUMP_BOX = {
            Block.box(3, 0, 3, 13, 4, 13),
            Block.box(3, 12, 3, 13, 16, 13),
            Block.box(3, 3, 0, 13, 13, 4),
            Block.box(3, 3, 12, 13, 13, 16),
            Block.box(0, 3, 3, 4, 13, 13),
            Block.box(12, 3, 3, 16, 13, 13)
    };

    public FluidPumpBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.getPumpShape(state, level, pos);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.getPumpShape(state, level, pos);
    }

    protected VoxelShape getPumpShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.or(super.getPipeShape(state, level, pos), PUMP_BOX[this.getCollisionFacing(state).get3DDataValue()]);
    }

    protected Direction getCollisionFacing(BlockState state) {
        return state.getValue(FACING).getOpposite();
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (super.useItemOn(stack, state, level, pos, player, hand, hit) == InteractionResult.SUCCESS) {
            return InteractionResult.SUCCESS;
        }
        if (stack.is(ModItems.WRENCH) && this.isLookingAtHousing(state, hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()))) {
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            if (getPipeBlockEntity(level, pos) instanceof PumpBlockEntity pump) {
                pump.cyclePowerMode();
                this.invalidatePipeNetwork(level, pos);
                Vec3 vec = hit.getLocation();
                level.playSound(null, vec.x, vec.y, vec.z, SoundEvents.NETHERITE_BLOCK_HIT, SoundSource.BLOCKS, 1.0F,
                        0.5F + 0.1F * level.getRandom().nextFloat());
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    public boolean isLookingAtHousing(BlockState state, Vec3 localHit) {
        return boxContains(PUMP_BOX[this.getCollisionFacing(state).get3DDataValue()], localHit);
    }

    @Override
    protected void invalidatePipeNetwork(Level level, BlockPos pos) {
        super.invalidatePipeNetwork(level, pos);
        if (level.getBlockEntity(pos) instanceof PumpBlockEntity pump) {
            pump.invalidatePipeNetwork();
        }
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = this.defaultBlockState().setValue(FACING, context.getClickedFace());
        state = this.getPipeState(state, level, pos);
        state = this.getDisabledState(state, level, pos);
        return state;
    }

    @Override
    public BlockState getDisabledState(BlockState state, Level level, BlockPos pos) {
        boolean disabled = false;
        if (level.getBlockEntity(pos) instanceof PumpBlockEntity pump) {
            disabled = !pump.getPowerMode().test(pump);
        }
        return state.setValue(DISABLED, disabled);
    }

    @Override
    protected boolean canPipeConnectTo(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos, Direction direction) {
        if (direction == state.getValue(FACING).getOpposite()) {
            return false;
        }
        return super.canPipeConnectTo(state, level, pos, direction);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PumpBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.FLUID_PUMP_BLOCK_ENTITY, PumpBlockEntity::serverTick);
    }
}
