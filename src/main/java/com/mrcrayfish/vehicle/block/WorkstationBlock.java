package com.mrcrayfish.vehicle.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Is tezgahi (orijinal WorkstationBlock). Sag tik = envanterli tezgah menusu (sunucu acar, ekran: istemci WorkstationScreen).
 * Sekil orijinal: ust govde 16x15x16 + 4 kucuk ayak.
 */
public class WorkstationBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0, 1, 0, 16, 16, 16),
            Block.box(1, 0, 1, 3, 1, 3),
            Block.box(1, 0, 13, 3, 1, 15),
            Block.box(13, 0, 1, 15, 1, 3),
            Block.box(13, 0, 13, 15, 1, 15));

    public WorkstationBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    /** ADIM 49: tezgahi ilk kez koyan oyuncuya (sadece ona, bir kez) rehber ve tarif kitabi verilir (Ingilizce). */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof net.minecraft.server.level.ServerPlayer player
                && !player.entityTags().contains(com.mrcrayfish.vehicle.book.GuideBooks.GIVEN_TAG)) {
            player.addTag(com.mrcrayfish.vehicle.book.GuideBooks.GIVEN_TAG);
            com.mrcrayfish.vehicle.book.GuideBooks.give(player, "en");
            player.sendSystemMessage(com.mrcrayfish.vehicle.book.GuideBooks.languageList());
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Sprey kutusuyla sag tik = boya (yeni ozellik); baska esyayla menu acilir. */
    @Override
    protected InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (stack.is(com.mrcrayfish.vehicle.ModItems.SPRAY_CAN)) {
            if (level.getBlockEntity(pos) instanceof WorkstationBlockEntity ws) {
                return Paintable.useCan(level, pos, stack, ws.getPaint(), ws::setPaint);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof WorkstationBlockEntity workstation) {
            player.openMenu(workstation);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WorkstationBlockEntity(pos, state);
    }
}
