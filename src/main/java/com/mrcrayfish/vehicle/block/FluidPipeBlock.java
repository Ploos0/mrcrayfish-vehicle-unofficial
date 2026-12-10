package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import com.mrcrayfish.vehicle.ModItems;
import com.mrcrayfish.vehicle.common.FluidNetworkHandler;
import com.mrcrayfish.vehicle.fluid.FluidAccess;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Sivi borusu (orijinal FluidPipeBlock). Komsu borulara / sivi depolarina / (kizil tas icin) kolu olan kaldiraca kendiliginden baglanir.
 * Wrench ile bir baglantiya sag tik = o baglantiyi kapat/ac. Kizil tas sinyali alan boru kapanir. Boru sivi saklamaz;
 * pompaya baglanmayan boru "disabled" (koyu) gorunur.
 */
public class FluidPipeBlock extends BaseEntityBlock {
    /** Yon sirasi Direction.get3DDataValue ile ayni: asagi, yukari, kuzey, guney, bati, dogu. */
    public static final BooleanProperty[] CONNECTED_PIPES = {BlockStateProperties.DOWN, BlockStateProperties.UP, BlockStateProperties.NORTH,
            BlockStateProperties.SOUTH, BlockStateProperties.WEST, BlockStateProperties.EAST};
    public static final BooleanProperty DISABLED = BooleanProperty.create("disabled");

    protected static final VoxelShape CENTER = Block.box(5, 5, 5, 11, 11, 11);
    protected static final VoxelShape[] SIDES = {
            Block.box(5, 0, 5, 11, 5, 11), Block.box(5, 11, 5, 11, 16, 11),
            Block.box(5, 5, 0, 11, 11, 5), Block.box(5, 5, 11, 11, 11, 16),
            Block.box(0, 5, 5, 5, 11, 11), Block.box(11, 5, 5, 16, 11, 11),
            CENTER
    };

    public FluidPipeBlock(Properties properties) {
        super(properties);
        BlockState defaultState = this.getStateDefinition().any().setValue(DISABLED, true);
        for (BooleanProperty property : CONNECTED_PIPES) {
            defaultState = defaultState.setValue(property, false);
        }
        this.registerDefaultState(defaultState);
    }

    public static PipeBlockEntity getPipeBlockEntity(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PipeBlockEntity pipe ? pipe : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.getPipeShape(state, level, pos);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.getPipeShape(state, level, pos);
    }

    public VoxelShape getPipeShape(BlockState state, BlockGetter level, BlockPos pos) {
        List<VoxelShape> shapes = new ArrayList<>();
        boolean[] disabledConnections = this.getDisabledConnections(level, pos);
        for (int i = 0; i < Direction.values().length; i++) {
            if (state.getValue(CONNECTED_PIPES[i]) && !disabledConnections[i]) {
                shapes.add(SIDES[i]);
            }
        }
        VoxelShape result = CENTER;
        for (VoxelShape shape : shapes) {
            result = Shapes.or(result, shape);
        }
        return result;
    }

    /** Wrench ile baglanti kapat/ac (orijinal use). Basarisizsa PASS (esya normal kullanilir, orn. blok konur). */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        PipeBlockEntity pipe = getPipeBlockEntity(level, pos);
        Direction direction = this.getConnectionDirection(level, pos, state, stack, hit.getDirection(), hit.getLocation(), pipe);
        if (pipe == null || direction == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        boolean enabled = !pipe.isConnectionDisabled(direction);
        pipe.setConnectionState(direction, enabled);
        BlockState newState = state.setValue(CONNECTED_PIPES[direction.get3DDataValue()], !enabled);
        level.setBlockAndUpdate(pos, newState);
        level.sendBlockUpdated(pos, state, newState, 3);
        this.invalidatePipeNetwork(level, pos);

        // Komsu borunun ters baglantisi da ayni sekilde degisir
        BlockPos relativePos = pos.relative(direction);
        PipeBlockEntity adjacentPipe = getPipeBlockEntity(level, relativePos);
        if (adjacentPipe != null) {
            Direction opposite = direction.getOpposite();
            adjacentPipe.setConnectionState(opposite, enabled);
            BlockState relativeState = adjacentPipe.getBlockState();
            BlockState newRelativeState = relativeState.setValue(CONNECTED_PIPES[opposite.get3DDataValue()], !enabled);
            level.setBlockAndUpdate(relativePos, newRelativeState);
            level.sendBlockUpdated(relativePos, relativeState, newRelativeState, 3);
            if (relativeState.getBlock() instanceof FluidPipeBlock relativeBlock) {
                relativeBlock.invalidatePipeNetwork(level, relativePos);
            }
        }

        level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.IRON_GOLEM_STEP, SoundSource.BLOCKS, 1.0F, 2.0F);
        return InteractionResult.SUCCESS;
    }

    /** Orijinal getConnectionBox: Wrench elde ve bir baglanti koluna (ya da merkeze + bakilan yone) bakiliyorsa o yon. */
    protected Direction getConnectionDirection(Level level, BlockPos pos, BlockState state, ItemStack held, Direction facing, Vec3 hitVec,
                                               PipeBlockEntity pipe) {
        Vec3 localHitVec = hitVec.subtract(pos.getX(), pos.getY(), pos.getZ());
        if (pipe == null || !held.is(ModItems.WRENCH)) {
            return null;
        }
        for (int i = 0; i < Direction.values().length + 1; i++) {
            boolean isCenter = i == Direction.values().length;
            if ((isCenter || state.getValue(CONNECTED_PIPES[i])) && SIDES[i].bounds().inflate(0.001).contains(localHitVec)) {
                if (!isCenter) {
                    facing = Direction.from3DDataValue(i);
                } else if (!state.getValue(CONNECTED_PIPES[facing.get3DDataValue()])) {
                    BlockPos adjacentPos = pos.relative(facing);
                    BlockState adjacentState = level.getBlockState(adjacentPos);
                    Block adjacentBlock = adjacentState.getBlock();

                    if (adjacentBlock != ModBlocks.FLUID_PIPE && adjacentBlock != ModBlocks.FLUID_PUMP) {
                        if (!(level.getBlockEntity(adjacentPos) instanceof FluidAccess access)
                                || access.getFluidHandler(facing.getOpposite()) == null) {
                            return null;
                        }
                    }
                }

                if (level.getBlockState(pos.relative(facing)).getBlock() != Blocks.LEVER) {
                    return facing;
                }
            }
        }
        return null;
    }

    /** Orijinal onPlace: blok varligi hemen olusturulur, komsu borulardan kapali baglantilar kopyalanir. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (state.getBlock() == oldState.getBlock()) {
            return;
        }
        BlockEntity created = this.newBlockEntity(pos, state);
        if (created instanceof PipeBlockEntity pipe) {
            for (Direction direction : Direction.values()) {
                if (level.getBlockEntity(pos.relative(direction)) instanceof PipeBlockEntity relativePipe) {
                    pipe.getDisabledConnections()[direction.get3DDataValue()] = relativePipe.isConnectionDisabled(direction.getOpposite());
                }
            }
            level.setBlockEntity(pipe);
            FluidNetworkHandler.addPipeForUpdate(pipe);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, Orientation orientation, boolean movedByPiston) {
        boolean disabled = this.getDisabledState(state, level, pos).getValue(DISABLED);
        if (state.getValue(DISABLED) != disabled) {
            this.invalidatePipeNetwork(level, pos);
            if (state.getBlock() instanceof FluidPumpBlock) {
                level.setBlock(pos, state.setValue(DISABLED, disabled), 3);
            }
        }

        BlockState newState = this.getPipeState(state, level, pos);
        for (Direction direction : Direction.values()) {
            int index = direction.get3DDataValue();
            if (newState.getValue(CONNECTED_PIPES[index]) != state.getValue(CONNECTED_PIPES[index])) {
                this.invalidatePipeNetwork(level, pos);
                break;
            }
        }
    }

    public BlockState getDisabledState(BlockState state, Level level, BlockPos pos) {
        return state.setValue(DISABLED, level.hasNeighborSignal(pos));
    }

    protected void invalidatePipeNetwork(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof PipeBlockEntity pipe) {
            FluidNetworkHandler.invalidatePumps(level, pipe);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return this.getPipeState(state, level, pos);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = this.defaultBlockState();
        state = this.getPipeState(state, level, pos);
        state = this.getDisabledState(state, level, pos);
        state = this.getPlacedDisabledState(state, level, pos);
        return state;
    }

    /** Orijinal getPlacedDisabledState: yeni konan boru, aktif (pompali) bir komsuya bagliysa acik baslar. */
    protected BlockState getPlacedDisabledState(BlockState state, Level level, BlockPos pos) {
        if (!state.getValue(DISABLED)) {
            state = state.setValue(DISABLED, true);
            for (Direction direction : Direction.values()) {
                BlockPos relativePos = pos.relative(direction);
                if (level.getBlockEntity(relativePos) instanceof PipeBlockEntity pipe) {
                    if (!pipe.getDisabledConnections()[direction.getOpposite().get3DDataValue()]) {
                        BlockState relativeState = pipe.getBlockState();
                        if (!relativeState.getValue(DISABLED)) {
                            if (relativeState.getBlock() instanceof FluidPumpBlock && relativeState.getValue(FluidPumpBlock.FACING) == direction) {
                                continue;
                            }
                            state = state.setValue(DISABLED, false);
                            break;
                        }
                    }
                }
            }
        }
        return state;
    }

    protected BlockState getPipeState(BlockState state, LevelReader level, BlockPos pos) {
        boolean[] disabledConnections = this.getDisabledConnections(level, pos);
        for (Direction direction : Direction.values()) {
            state = state.setValue(CONNECTED_PIPES[direction.get3DDataValue()], false);

            if (disabledConnections[direction.get3DDataValue()] && level.getBlockState(pos.relative(direction)).getBlock() != Blocks.LEVER) {
                continue;
            }

            state = state.setValue(CONNECTED_PIPES[direction.get3DDataValue()], this.canPipeConnectTo(state, level, pos, direction));
        }
        return state;
    }

    protected boolean canPipeConnectTo(BlockState state, LevelReader level, BlockPos pos, Direction direction) {
        BlockPos relativePos = pos.relative(direction);
        BlockEntity adjacent = level.getBlockEntity(relativePos);
        if (adjacent instanceof PipeBlockEntity adjacentPipe) {
            BlockState relativeState = level.getBlockState(relativePos);
            if (relativeState.getBlock() instanceof FluidPumpBlock && relativeState.getValue(FluidPumpBlock.FACING) == direction) {
                return false;
            }
            return !adjacentPipe.isConnectionDisabled(direction.getOpposite());
        } else if (adjacent instanceof FluidAccess access && access.getFluidHandler(direction.getOpposite()) != null) {
            return true;
        } else {
            BlockState adjacentState = level.getBlockState(relativePos);
            if (adjacentState.getBlock() == Blocks.LEVER) {
                AttachFace attachFace = adjacentState.getValue(FaceAttachedHorizontalDirectionalBlock.FACE);
                if (direction.getAxis() != Direction.Axis.Y) {
                    return adjacentState.getValue(HorizontalDirectionalBlock.FACING) == direction && attachFace == AttachFace.WALL;
                } else if (direction == Direction.UP && attachFace == AttachFace.FLOOR) {
                    return true;
                }
                return direction == Direction.DOWN && attachFace == AttachFace.CEILING;
            }
            return false;
        }
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CONNECTED_PIPES);
        builder.add(DISABLED);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PipeBlockEntity(pos, state);
    }

    protected boolean[] getDisabledConnections(BlockGetter level, BlockPos pos) {
        PipeBlockEntity pipe = getPipeBlockEntity(level, pos);
        return pipe != null ? pipe.getDisabledConnections() : new boolean[Direction.values().length];
    }

    /** Bounding kutusu (pompa icin kullanilir). */
    protected static boolean boxContains(VoxelShape shape, Vec3 localHit) {
        AABB box = shape.bounds();
        return box.inflate(0.001).contains(localHit);
    }
}
