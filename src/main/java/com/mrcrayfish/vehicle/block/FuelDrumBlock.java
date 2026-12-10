package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Yakit varili (Tur 3, orijinal FuelDrumBlock / IndustrialFuelDrumBlock). Kutuk gibi yatik/dik konur (eksen + ters).
 * Kapasite: varil 40000 mB, endustriyel varil 75000 mB (orijinal Config). Sivi kovayla dokulur/alinir, bidon doldurulur
 * (FluidTankBlockEntity). Kirilinca icindeki sivi esyada kalir.
 * SADELESTIRME: orijinaldeki varilin ustundeki sivi etiketi/gostergesi (ozel cizici) yok; bos elle sag tik = doluluk yazisi.
 */
public class FuelDrumBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    public static final BooleanProperty INVERTED = BooleanProperty.create("inverted");
    // Orijinal sekiller: dik 1,0,1 - 15,16,15
    private static final VoxelShape SHAPE_Y = Block.box(1, 0, 1, 15, 16, 15);
    private static final VoxelShape SHAPE_X = Block.box(0, 1, 1, 16, 15, 15);
    private static final VoxelShape SHAPE_Z = Block.box(1, 1, 0, 15, 15, 16);

    private final int capacity;

    public FuelDrumBlock(int capacity, Properties properties) {
        super(properties);
        this.capacity = capacity;
        this.registerDefaultState(this.getStateDefinition().any().setValue(AXIS, Direction.Axis.Y).setValue(INVERTED, false));
    }

    public int getCapacity() {
        return this.capacity;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, INVERTED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return this.defaultBlockState().setValue(AXIS, face.getAxis())
                .setValue(INVERTED, face.getAxisDirection() == Direction.AxisDirection.NEGATIVE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(AXIS)) {
            case X -> SHAPE_X;
            case Z -> SHAPE_Z;
            default -> SHAPE_Y;
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FuelDrumBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof FuelDrumBlockEntity drum) {
            return drum.interact(player, hand, stack);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof FuelDrumBlockEntity drum) {
            drum.readFromItem(stack);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && !player.isCreative() && level.getBlockEntity(pos) instanceof FuelDrumBlockEntity drum) {
            Block.popResource(level, pos, drum.toItem(this));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Blok varlik turu her iki varil icin ortak. */
    public static net.minecraft.world.level.block.entity.BlockEntityType<FuelDrumBlockEntity> type() {
        return ModBlocks.FUEL_DRUM_BLOCK_ENTITY;
    }
}
