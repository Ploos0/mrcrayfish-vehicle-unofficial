package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModSounds;
import com.mrcrayfish.vehicle.fluid.ModFluids;
import com.mrcrayfish.vehicle.item.JerryCanItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Tur 3: tek siviyi tutan depo (yakit varili, benzin pompasi deposu). Orijinalde Forge FluidTank; burada sade:
 * sivi adi ("fuelium" / "blaze_juice" / "ender_sap" / bos) + miktar (mB) + kapasite.
 * Sag tik kurallari (orijinal FluidUtil.interactWithFluidHandler + JerryCanItem):
 *  - sivi kovasi = depoya 1000 mB dok (ayni sivi ya da bos depo), kova bosalir;
 *  - bos kova = depodan 1000 mB al (en az 1000 varsa);
 *  - bidon = depodan bidona 500 mB (sadece Fuelium);
 *  - bos el = doluluk bilgisi.
 */
public abstract class FluidTankBlockEntity extends BlockEntity implements com.mrcrayfish.vehicle.fluid.FluidAccess {
    private String fluid = "";
    private int amount;

    protected FluidTankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public abstract int getCapacity();

    /** Pompa/boru erisimi (orijinal TileFluidHandlerSynced: her yuzden, her sivi). */
    private final com.mrcrayfish.vehicle.fluid.FluidHandler handler = new com.mrcrayfish.vehicle.fluid.FluidHandler() {
        @Override
        public String getFluid() {
            return FluidTankBlockEntity.this.fluid;
        }

        @Override
        public int getAmount() {
            return FluidTankBlockEntity.this.amount;
        }

        @Override
        public int getCapacity() {
            return FluidTankBlockEntity.this.getCapacity();
        }

        @Override
        public boolean isValid(String fluidName) {
            return true;
        }

        @Override
        public int fill(String fluidName, int max) {
            return FluidTankBlockEntity.this.fill(fluidName, max);
        }

        @Override
        public int drain(int max) {
            return FluidTankBlockEntity.this.drain(FluidTankBlockEntity.this.fluid, max);
        }
    };

    @Override
    public com.mrcrayfish.vehicle.fluid.FluidHandler getFluidHandler(net.minecraft.core.Direction side) {
        return this.handler;
    }

    @Override
    public void fluidChanged() {
        this.changed();
    }

    public String getFluidName() {
        return this.fluid;
    }

    public int getAmount() {
        return this.amount;
    }

    /** Depodan en cok max mB cek (sivi adi eslesmeli); cekilen miktari doner. */
    public int drain(String fluidName, int max) {
        if (!this.fluid.equals(fluidName) || this.amount <= 0) {
            return 0;
        }
        int taken = Math.min(max, this.amount);
        this.amount -= taken;
        if (this.amount <= 0) {
            this.amount = 0;
            this.fluid = "";
        }
        this.changed();
        return taken;
    }

    /** Depoya en cok max mB doldur; doldurulan miktari doner. */
    public int fill(String fluidName, int max) {
        if (!this.fluid.isEmpty() && !this.fluid.equals(fluidName)) {
            return 0;
        }
        int added = Math.min(max, this.getCapacity() - this.amount);
        if (added <= 0) {
            return 0;
        }
        this.fluid = fluidName;
        this.amount += added;
        this.changed();
        return added;
    }

    private void changed() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    public Component describe() {
        if (this.fluid.isEmpty() || this.amount <= 0) {
            return Component.translatable("vehicle.status.tank_empty", this.getCapacity());
        }
        Component name = Component.translatable("fluid.vehicle." + this.fluid);
        return Component.translatable("vehicle.status.tank_contents", name, this.amount, this.getCapacity());
    }

    /** Ortak sag tik. Sunucuda calisir; istemcide sadece SUCCESS doner. */
    public InteractionResult interact(Player player, InteractionHand hand, ItemStack held) {
        if (this.level == null || this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        ModFluids.Set bucketFluid = ModFluids.fromBucket(held.getItem());
        if (bucketFluid != null) {
            boolean fits = (this.fluid.isEmpty() || this.fluid.equals(bucketFluid.name)) && this.getCapacity() - this.amount >= 1000;
            if (!fits) {
                this.tell(player, Component.translatable("vehicle.status.tank_no_room", this.describe()));
                return InteractionResult.SUCCESS;
            }
            this.fill(bucketFluid.name, 1000);
            if (!player.hasInfiniteMaterials()) {
                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
            }
            this.level.playSound(null, this.worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            this.tell(player, this.describe());
            return InteractionResult.SUCCESS;
        }
        if (held.is(Items.BUCKET)) {
            if (this.amount < 1000) {
                this.tell(player, Component.translatable("vehicle.status.tank_not_enough", this.describe()));
                return InteractionResult.SUCCESS;
            }
            ModFluids.Set set = ModFluids.byNameSet(this.fluid);
            if (set == null) {
                return InteractionResult.SUCCESS;
            }
            this.drain(this.fluid, 1000);
            ItemStack filled = new ItemStack(set.bucket);
            if (player.hasInfiniteMaterials()) {
                if (!player.getInventory().contains(filled)) {
                    player.getInventory().add(filled);
                }
            } else {
                held.shrink(1);
                if (held.isEmpty()) {
                    player.setItemInHand(hand, filled);
                } else if (!player.getInventory().add(filled)) {
                    this.level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(this.level, player.getX(), player.getY(), player.getZ(), filled));
                }
            }
            this.level.playSound(null, this.worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            this.tell(player, this.describe());
            return InteractionResult.SUCCESS;
        }
        if (held.getItem() instanceof JerryCanItem can) {
            if (!"fuelium".equals(this.fluid) || this.amount <= 0) {
                this.tell(player, Component.translatable("vehicle.status.jerry_can_fuelium_only", this.describe()));
                return InteractionResult.SUCCESS;
            }
            int inCan = JerryCanItem.getFuel(held);
            int taken = this.drain("fuelium", Math.min(JerryCanItem.FILL_RATE, can.getCapacity() - inCan));
            JerryCanItem.setFuel(held, inCan + taken);
            this.level.playSound(null, this.worldPosition, ModSounds.ITEM_JERRY_CAN_LIQUID_GLUG, SoundSource.BLOCKS, 1.0F, 1.0F);
            this.tell(player, Component.translatable("vehicle.status.jerry_can_contents", inCan + taken, can.getCapacity()));
            return InteractionResult.SUCCESS;
        }
        this.tell(player, this.describe());
        return InteractionResult.SUCCESS;
    }

    /** Kirilinca icindeki sivi esyayla gider (orijinal loot fonksiyonu copy_fluid_tanks). */
    public ItemStack toItem(net.minecraft.world.level.ItemLike item) {
        ItemStack stack = new ItemStack(item);
        if (!this.fluid.isEmpty() && this.amount > 0) {
            CompoundTag tag = new CompoundTag();
            tag.putString("Fluid", this.fluid);
            tag.putInt("Amount", this.amount);
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        }
        return stack;
    }

    public void readFromItem(ItemStack stack) {
        net.minecraft.world.item.component.CustomData data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (data != null) {
            CompoundTag tag = data.copyTag();
            this.fluid = tag.getStringOr("Fluid", "");
            this.amount = Math.min(this.getCapacity(), tag.getIntOr("Amount", 0));
            this.changed();
        }
    }

    protected void tell(Player player, Component text) {
        if (player instanceof ServerPlayer sp) {
            sp.sendSystemMessage(text, true);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.fluid = input.getStringOr("Fluid", "");
        this.amount = input.getIntOr("Amount", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("Fluid", this.fluid);
        output.putInt("Amount", this.amount);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveCustomOnly(registries);
    }
}
