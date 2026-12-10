package com.mrcrayfish.vehicle.entity.trailer;

import com.mrcrayfish.vehicle.entity.InventoryTrailerEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ekici romorku (orijinal SeederTrailerEntity): cekilirken 3 sirada (sag, orta, sol) yerdeki ISLENMIS TOPRAGA (farmland) tohum eker.
 * Tohum kendi envanterinden, yoksa onunde cektigi depo romorklarindan alinir. Sag tik: tohum envanteri.
 */
public class SeederTrailerEntity extends InventoryTrailerEntity {
    private static final AABB CONNECTION_BOX = VehicleEntityTrailer.box(-7, 6.2, 6, 7, 8.4, 17, 1.1);
    public static final TagKey<Item> SEEDS = TagKey.create(Registries.ITEM, Identifier.parse("c:seeds"));

    public SeederTrailerEntity(EntityType<? extends SeederTrailerEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("seeder"));
    }

    @Override
    public double getHitchOffset() {
        return -16.0 * 1.1;
    }

    @Override
    public AABB getConnectionBox() {
        return CONNECTION_BOX;
    }

    @Override
    public boolean canBeColored() {
        return true;
    }

    @Override
    public boolean isStorageItem(ItemStack stack) {
        return !stack.isEmpty() && stack.is(SEEDS);
    }

    /** Orijinal interact: boya kutusu degilse envanteri ac. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        ItemStack held = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() && !held.is(com.mrcrayfish.vehicle.ModItems.SPRAY_CAN) && !held.is(com.mrcrayfish.vehicle.ModItems.HAMMER)) {
            if (player instanceof ServerPlayer sp) {
                this.openStorage(sp);
            }
            return InteractionResult.SUCCESS;
        }
        return super.interact(player, hand, location);
    }

    @Override
    protected void onUpdateTrailer() {
        super.onUpdateTrailer();
        if (this.level().isClientSide()) {
            return;
        }
        Vec3 look = this.getLookAngle();
        this.plantSeed(look.yRot((float) Math.toRadians(90.0)).scale(0.85));
        this.plantSeed(Vec3.ZERO);
        this.plantSeed(look.yRot((float) Math.toRadians(-90.0)).scale(0.85));
    }

    private void plantSeed(Vec3 vec) {
        BlockPos pos = BlockPos.containing(this.prevX + vec.x, this.prevY + 0.25, this.prevZ + vec.z);
        if (this.level().isEmptyBlock(pos) && this.level().getBlockState(pos.below()).getBlock() instanceof FarmlandBlock) {
            ItemStack seed = this.getSeed();
            if (seed.isEmpty() && this.getPullingEntity() instanceof StorageTrailerEntity storage) {
                seed = this.getSeedFromStorage(storage);
            }
            if (isSeed(seed)) {
                this.level().setBlockAndUpdate(pos, ((BlockItem) seed.getItem()).getBlock().defaultBlockState());
                seed.shrink(1);
            }
        }
    }

    private ItemStack getSeed() {
        for (int i = 0; i < this.getInventory().getContainerSize(); i++) {
            ItemStack stack = this.getInventory().getItem(i);
            if (isSeed(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Orijinal isSeed: tohum esyasi (ekin blogu veren). */
    private static boolean isSeed(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof BlockItem item && item.getBlock() instanceof CropBlock;
    }

    private ItemStack getSeedFromStorage(StorageTrailerEntity storage) {
        if (storage == null) {
            return ItemStack.EMPTY;
        }
        for (int i = 0; i < storage.getInventory().getContainerSize(); i++) {
            ItemStack stack = storage.getInventory().getItem(i);
            if (isSeed(stack)) {
                return stack;
            }
        }
        if (storage.getPullingEntity() instanceof StorageTrailerEntity next) {
            return this.getSeedFromStorage(next);
        }
        return ItemStack.EMPTY;
    }
}
