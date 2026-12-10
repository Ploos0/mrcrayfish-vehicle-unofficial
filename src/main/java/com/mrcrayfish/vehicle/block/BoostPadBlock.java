package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModSounds;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Hiz rampasi / hiz pedi (Tur 1). Orijinal 1.16.X BoostPadBlock: arac pedin ustunden, pedin yonuyle AYNI yone giderken hizlanir
 * (hiz azami hiza cikar + 0.5 carpan, 10 tick boyunca sonerek). Yan yana pedler birlesik gorunur (left / right ozellikleri).
 * Orijinaldeki boost_ramp ve steep_boost_ramp blok modelleri orijinal kaynakta yok (kod var, model/doku yok), bu yuzden eklenmedi.
 */
public class BoostPadBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");

    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);
    /** Orijinal BoostTileEntity(0.5F) */
    private static final float SPEED_MULTIPLIER = 0.5F;

    public BoostPadBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(LEFT, false).setValue(RIGHT, false));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Orijinal: carpisma yok (aracin altina girer, ustunden gecilir). */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    /**
     * Arac fizigini surucunun istemcisi hesapladigi icin PoweredVehicleEntity her tick aracin bulundugu blogu kontrol eder
     * (vanilla entityInside testte hizlandirmadi). Kosul orijinal BoostPadBlock#entityInside ile ayni: pedin yonu = aracin yonu.
     */
    public static void tryBoost(PoweredVehicleEntity vehicle) {
        Level level = vehicle.level();
        BlockPos pos = BlockPos.containing(vehicle.getX(), vehicle.getY() + 0.05, vehicle.getZ());
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof BoostPadBlock && state.getValue(FACING) == vehicle.getDirection()) {
            if (!vehicle.isBoosting()) {
                level.playLocalSound(pos, ModSounds.BLOCK_BOOST_PAD_BOOST, SoundSource.BLOCKS, 1.0F, 0.5F, false);
            }
            vehicle.boost(SPEED_MULTIPLIER);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        return this.connections(state, level, pos, state.getValue(FACING));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        return this.connections(this.defaultBlockState().setValue(FACING, facing), context.getLevel(), context.getClickedPos(), facing);
    }

    /** Orijinal getBoostPadState: soldaki ped ayni yone bakiyorsa RIGHT, sagdaki ped ayni yone bakiyorsa LEFT (orijinaldeki isimlendirme aynen). */
    private BlockState connections(BlockState state, LevelReader level, BlockPos pos, Direction facing) {
        BlockState left = level.getBlockState(pos.relative(facing.getClockWise()));
        BlockState right = level.getBlockState(pos.relative(facing.getCounterClockWise()));
        return state
                .setValue(RIGHT, left.getBlock() == this && left.getValue(FACING) == facing)
                .setValue(LEFT, right.getBlock() == this && right.getValue(FACING) == facing);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LEFT, RIGHT);
    }
}
