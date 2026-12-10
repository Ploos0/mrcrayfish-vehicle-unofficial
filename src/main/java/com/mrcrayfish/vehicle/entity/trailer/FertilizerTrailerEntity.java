package com.mrcrayfish.vehicle.entity.trailer;

import com.mrcrayfish.vehicle.entity.InventoryTrailerEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Gubreleyici romorku (orijinal FertilizerTrailerEntity): cekilirken arkasindaki 3 seritte ekinlere kemik tozu uygular
 * (basarili olursa 1 kemik tozu harcanir). Kemik tozu kendi envanterinden, yoksa onundeki depo romorklarindan.
 */
public class FertilizerTrailerEntity extends InventoryTrailerEntity {
    private static final AABB CONNECTION_BOX = VehicleEntityTrailer.box(-7, 6.2, 6, 7, 8.4, 18, 1.1);
    private final BlockPos[] lastPos = new BlockPos[3];

    public FertilizerTrailerEntity(EntityType<? extends FertilizerTrailerEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("fertilizer"));
    }

    @Override
    public double getHitchOffset() {
        return -17.0 * 1.1;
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
        return !stack.isEmpty() && stack.is(Items.BONE_MEAL);
    }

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
        if (this.level() instanceof ServerLevel) {
            ItemStack fertilizer = this.getFertilizer();
            if (fertilizer.isEmpty() && this.getPullingEntity() instanceof StorageTrailerEntity storage) {
                fertilizer = this.getFertilizerFromStorage(storage);
            }
            if (!fertilizer.isEmpty()) {
                Vec3 look = this.getLookAngle();
                boolean applied = this.applyFertilizer(look.yRot((float) Math.toRadians(90.0)), 0);
                applied |= this.applyFertilizer(Vec3.ZERO, 1);
                applied |= this.applyFertilizer(look.yRot((float) Math.toRadians(-90.0)), 2);
                if (applied) {
                    fertilizer.shrink(1);
                }
            }
        }
    }

    private boolean applyFertilizer(Vec3 vec, int index) {
        Vec3 prev = new Vec3(this.prevX, this.prevY + 0.25, this.prevZ);
        prev = prev.add(new Vec3(0, 0, -1).yRot(-this.getYRot() * 0.017453292F));
        BlockPos pos = BlockPos.containing(prev.x + vec.x, prev.y, prev.z + vec.z);

        if (this.lastPos[index] != null && this.lastPos[index].equals(pos)) {
            return false;
        }
        this.lastPos[index] = pos;

        BlockState state = this.level().getBlockState(pos);
        if (state.getBlock() instanceof BonemealableBlock growable && this.level() instanceof ServerLevel server) {
            if (growable.isValidBonemealTarget(server, pos, state, BonemealSource.INTERACTION)) {
                if (growable.isBonemealSuccess(server, this.random, pos, state, BonemealSource.INTERACTION)) {
                    growable.performBonemeal(server, this.random, pos, state, BonemealSource.INTERACTION);
                    server.levelEvent(2005, pos, 0);
                    return true;
                }
            }
        }
        return false;
    }

    private ItemStack getFertilizer() {
        for (int i = 0; i < this.getInventory().getContainerSize(); i++) {
            ItemStack stack = this.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(Items.BONE_MEAL)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private ItemStack getFertilizerFromStorage(StorageTrailerEntity storage) {
        if (storage == null) {
            return ItemStack.EMPTY;
        }
        for (int i = 0; i < storage.getInventory().getContainerSize(); i++) {
            ItemStack stack = storage.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(Items.BONE_MEAL)) {
                return stack;
            }
        }
        if (storage.getPullingEntity() instanceof StorageTrailerEntity next) {
            return this.getFertilizerFromStorage(next);
        }
        return ItemStack.EMPTY;
    }
}
