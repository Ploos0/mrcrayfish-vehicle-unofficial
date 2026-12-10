package com.mrcrayfish.vehicle.entity.trailer;

import com.mrcrayfish.vehicle.ModSounds;
import com.mrcrayfish.vehicle.entity.TrailerEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import com.mrcrayfish.vehicle.fluid.ModFluids;
import com.mrcrayfish.vehicle.item.JerryCanItem;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Sivi romorku (orijinal FluidTrailerEntity): 100 kova (100 000 mB) sivi tutar. Sag tik (Shift basili degilken): dolu kova = depoya 1000 mB,
 * bos kova = depodan 1000 mB, bidon = depodan bidona (sadece Fuelium; pompa/varil kuraliyla ayni). Su ve lav da konabilir (orijinal tank her sivi).
 */
public class FluidTrailerEntity extends TrailerEntity {
    public static final int CAPACITY = 100 * 1000;
    private static final AABB CONNECTION_BOX = VehicleEntityTrailer.box(-7, 4.3, 14, 7, 8.5, 24, 1.1);
    private static final EntityDataAccessor<String> FLUID =
            SynchedEntityData.defineId(FluidTrailerEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> AMOUNT =
            SynchedEntityData.defineId(FluidTrailerEntity.class, EntityDataSerializers.INT);

    public FluidTrailerEntity(EntityType<? extends FluidTrailerEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("fluid_trailer"));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FLUID, "");
        builder.define(AMOUNT, 0);
    }

    @Override
    public double getHitchOffset() {
        return -25.0;
    }

    @Override
    public AABB getConnectionBox() {
        return CONNECTION_BOX;
    }

    @Override
    public boolean canBeColored() {
        return true;
    }

    /** Sivi adi ("fuelium", "water" ...), bos ise "". */
    public String getFluidName() {
        return this.entityData.get(FLUID);
    }

    public int getAmount() {
        return this.entityData.get(AMOUNT);
    }

    private int fill(String name, int max) {
        String current = this.getFluidName();
        if (!current.isEmpty() && !current.equals(name)) {
            return 0;
        }
        int added = Math.min(max, CAPACITY - this.getAmount());
        if (added <= 0) {
            return 0;
        }
        this.entityData.set(FLUID, name);
        this.entityData.set(AMOUNT, this.getAmount() + added);
        return added;
    }

    private int drain(String name, int max) {
        if (!this.getFluidName().equals(name) || this.getAmount() <= 0) {
            return 0;
        }
        int taken = Math.min(max, this.getAmount());
        int left = this.getAmount() - taken;
        this.entityData.set(AMOUNT, left);
        if (left <= 0) {
            this.entityData.set(FLUID, "");
        }
        return taken;
    }

    private Component describe() {
        if (this.getFluidName().isEmpty() || this.getAmount() <= 0) {
            return Component.translatable("vehicle.status.tank_empty", CAPACITY);
        }
        return Component.translatable("vehicle.status.tank_contents", Component.translatable("fluid.vehicle." + this.getFluidName()), this.getAmount(), CAPACITY);
    }

    private static String bucketFluid(ItemStack held) {
        if (held.is(Items.WATER_BUCKET)) {
            return "water";
        }
        if (held.is(Items.LAVA_BUCKET)) {
            return "lava";
        }
        ModFluids.Set set = ModFluids.fromBucket(held.getItem());
        return set != null ? set.name : null;
    }

    private static ItemStack bucketOf(String fluid) {
        if ("water".equals(fluid)) {
            return new ItemStack(Items.WATER_BUCKET);
        }
        if ("lava".equals(fluid)) {
            return new ItemStack(Items.LAVA_BUCKET);
        }
        ModFluids.Set set = ModFluids.byNameSet(fluid);
        return set != null ? new ItemStack(set.bucket) : ItemStack.EMPTY;
    }

    /** Orijinal interact (FluidUtil.interactWithFluidHandler): Shift basili degilken kova / bidon ile doldur-bosalt. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        ItemStack held = player.getItemInHand(hand);
        boolean spray = held.is(com.mrcrayfish.vehicle.ModItems.SPRAY_CAN) || held.is(com.mrcrayfish.vehicle.ModItems.HAMMER);
        if (player.isShiftKeyDown() || spray) {
            return super.interact(player, hand, location);
        }
        if (this.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        String bucket = bucketFluid(held);
        if (bucket != null) {
            boolean fits = (this.getFluidName().isEmpty() || this.getFluidName().equals(bucket)) && CAPACITY - this.getAmount() >= 1000;
            if (!fits) {
                this.tell(player, Component.translatable("vehicle.status.tank_no_room", this.describe()));
                return InteractionResult.SUCCESS;
            }
            this.fill(bucket, 1000);
            if (!player.hasInfiniteMaterials()) {
                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
            }
            this.level().playSound(null, this.blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 1.0F, 1.0F);
            this.tell(player, this.describe());
            return InteractionResult.SUCCESS;
        }
        if (held.is(Items.BUCKET)) {
            if (this.getAmount() < 1000) {
                this.tell(player, Component.translatable("vehicle.status.tank_not_enough", this.describe()));
                return InteractionResult.SUCCESS;
            }
            ItemStack filled = bucketOf(this.getFluidName());
            if (filled.isEmpty()) {
                return InteractionResult.SUCCESS;
            }
            this.drain(this.getFluidName(), 1000);
            if (player.hasInfiniteMaterials()) {
                if (!player.getInventory().contains(filled)) {
                    player.getInventory().add(filled);
                }
            } else {
                held.shrink(1);
                if (held.isEmpty()) {
                    player.setItemInHand(hand, filled);
                } else if (!player.getInventory().add(filled)) {
                    this.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(this.level(), player.getX(), player.getY(), player.getZ(), filled));
                }
            }
            this.level().playSound(null, this.blockPosition(), SoundEvents.BUCKET_FILL, SoundSource.NEUTRAL, 1.0F, 1.0F);
            this.tell(player, this.describe());
            return InteractionResult.SUCCESS;
        }
        if (held.getItem() instanceof JerryCanItem can) {
            if (!"fuelium".equals(this.getFluidName()) || this.getAmount() <= 0) {
                this.tell(player, Component.translatable("vehicle.status.jerry_can_fuelium_only", this.describe()));
                return InteractionResult.SUCCESS;
            }
            int inCan = JerryCanItem.getFuel(held);
            int taken = this.drain("fuelium", Math.min(JerryCanItem.FILL_RATE, can.getCapacity() - inCan));
            JerryCanItem.setFuel(held, inCan + taken);
            this.level().playSound(null, this.blockPosition(), ModSounds.ITEM_JERRY_CAN_LIQUID_GLUG, SoundSource.NEUTRAL, 1.0F, 1.0F);
            this.tell(player, Component.translatable("vehicle.status.jerry_can_contents", inCan + taken, can.getCapacity()));
            return InteractionResult.SUCCESS;
        }
        this.tell(player, this.describe());
        return InteractionResult.SUCCESS;
    }

    private void tell(Player player, Component text) {
        if (player instanceof ServerPlayer sp) {
            sp.sendSystemMessage(text, true);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(FLUID, input.getStringOr("Fluid", ""));
        this.entityData.set(AMOUNT, Math.min(CAPACITY, input.getIntOr("Amount", 0)));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Fluid", this.getFluidName());
        output.putInt("Amount", this.getAmount());
    }
}
