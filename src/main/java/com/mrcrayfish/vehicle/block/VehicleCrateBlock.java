package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import com.mrcrayfish.vehicle.ModItems;
import com.mrcrayfish.vehicle.VehicleMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Arac sandigi (Tur 3). Orijinal VehicleCrateBlock + VehicleCrateTileEntity:
 *  - is tezgahinda yapilan arac bu sandik esyasi olarak cikar (icinde arac turu, renk, motor, tekerlek);
 *  - sandik yere konur, USTUNE Ingiliz anahtari (Wrench) ile sag tik = acilir; ~2.5 sn sonra ses + patlama efektiyle arac cikar;
 *  - yaratici modda koyunca kendiliginden acilir (orijinal).
 * Gorunum: blok modeli bos; sandigi `client/render/VehicleCrateRenderer` cizer (orijinal VehicleCrateRenderer: 4 duvar disa duser,
 * arac buyuyup doner). Sandigin YONU var (orijinal RotatedObjectBlock.DIRECTION = oyuncunun baktigi yon). Acilinca blok sekli 2 piksellik taban.
 */
public class VehicleCrateBlock extends BaseEntityBlock {
    public static final BooleanProperty OPENED = BooleanProperty.create("opened");
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    /** Orijinal PANEL: acik sandigin sekli. */
    private static final VoxelShape PANEL = Block.box(0, 0, 0, 16, 2, 16);

    public VehicleCrateBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.getStateDefinition().any().setValue(OPENED, false).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPENED, FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPENED) ? PANEL : Shapes.block();
    }

    /** Orijinal canSurvive: altinda tam ust yuzu olan blok + yan taraflarda duvarlarin dusecegi bos yer (canOpen). */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return this.isBelowBlockTopSolid(level, pos) && this.canOpen(level, pos);
    }

    private boolean canOpen(LevelReader level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos adjacentPos = pos.relative(side);
            BlockState adjacent = level.getBlockState(adjacentPos);
            if (adjacent.isAir()) {
                continue;
            }
            if (!adjacent.canBeReplaced() || this.isBelowBlockTopSolid(level, adjacentPos)) {
                return false;
            }
        }
        return true;
    }

    private boolean isBelowBlockTopSolid(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VehicleCrateBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlocks.VEHICLE_CRATE_BLOCK_ENTITY, VehicleCrateBlockEntity::tick);
    }

    /** Sandik esyasi: arac + renk + motor + tekerlek (orijinal VehicleCrateBlock#create, "BlockEntityTag" yerine CUSTOM_DATA). */
    public static ItemStack create(String vehicle, int color, ItemStack engine, ItemStack wheel, boolean creative) {
        ItemStack stack = new ItemStack(ModBlocks.VEHICLE_CRATE_ITEM);
        CompoundTag tag = new CompoundTag();
        tag.putString("Vehicle", vehicle);
        tag.putInt("Color", color);
        tag.putString("Engine", engine.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(engine.getItem()).toString());
        tag.putString("Wheel", wheel.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(wheel.getItem()).toString());
        net.minecraft.world.item.component.DyedItemColor wheelColor = wheel.get(DataComponents.DYED_COLOR);
        tag.putInt("WheelColor", wheelColor != null ? wheelColor.rgb() & 0xFFFFFF : -1);
        tag.putBoolean("Creative", creative);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(VehicleMod.id(vehicle));
        stack.set(DataComponents.ITEM_NAME, Component.translatable("block.vehicle.vehicle_crate.named", type.getDescription()));
        return stack;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof VehicleCrateBlockEntity crate) {
            CustomData data = stack.get(DataComponents.CUSTOM_DATA);
            crate.readFromItem(data != null ? data.copyTag() : new CompoundTag());
            if (placer instanceof Player player && player.isCreative()) {
                this.open(level, pos, state, player);
            }
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (stack.is(ModItems.WRENCH)) {
            if (hit.getDirection() == Direction.UP) {
                this.open(level, pos, state, player);
            } else if (player instanceof ServerPlayer sp) {
                sp.sendSystemMessage(Component.translatable("vehicle.status.crate_open_top"), true);
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof VehicleCrateBlockEntity crate) {
            sp.sendSystemMessage(Component.translatable("block.vehicle.vehicle_crate.info", crate.getVehicleName()), true);
        }
        return InteractionResult.SUCCESS;
    }

    private void open(Level level, BlockPos pos, BlockState state, Player player) {
        if (state.getValue(OPENED) || !(level.getBlockEntity(pos) instanceof VehicleCrateBlockEntity crate) || !crate.hasVehicle()
                || !this.canOpen(level, pos)) {
            return;
        }
        if (level.isClientSide()) {
            // Orijinal: acilista ustten blok parcaciklari
            for (int j = 0; j < 4; j++) {
                for (int l = 0; l < 4; l++) {
                    double x = (j + 0.5) / 4.0;
                    double z = (l + 0.5) / 4.0;
                    level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + x, pos.getY() + 0.875,
                            pos.getZ() + z, x - 0.5, 0.375, z - 0.5);
                }
            }
        } else {
            crate.setOpener(player.getUUID());
            level.setBlock(pos, state.setValue(OPENED, true), Block.UPDATE_ALL);
        }
    }

    /** Acilmamis sandik kirilinca icindekiyle birlikte geri duser (orijinal loot: sandik + BlockEntityTag). Yaratici modda dusmez. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && !player.isCreative() && !state.getValue(OPENED)
                && level.getBlockEntity(pos) instanceof VehicleCrateBlockEntity crate && crate.hasVehicle()) {
            Block.popResource(level, pos, crate.toItem());
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
