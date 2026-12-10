package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import com.mrcrayfish.vehicle.inventory.WorkstationMenu;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Is tezgahi blok varligi (orijinal WorkstationTileEntity): 3 yuva saklar (0 = boya, 1 = motor, 2 = tekerlek).
 * Tezgah kirilinca icindeki esyalar duser. Menu: {@link WorkstationMenu} (orijinal WorkstationContainer).
 */
public class WorkstationBlockEntity extends BaseContainerBlockEntity implements ExtendedMenuProvider<BlockPos>, Paintable {
    private int paint = -1;
    private NonNullList<ItemStack> inventory = NonNullList.withSize(3, ItemStack.EMPTY);

    public WorkstationBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.WORKSTATION_BLOCK_ENTITY, pos, state);
    }

    @Override
    public int getPaint() {
        return this.paint;
    }

    @Override
    public void setPaint(int rgb) {
        this.paint = rgb;
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        super.loadAdditional(input);
        int old = this.paint;
        this.paint = input.getIntOr("Paint", -1);
        if (old != this.paint && this.level != null && this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 8); // gorunumu yenile
        }
    }

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Paint", this.paint);
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return this.saveCustomOnly(registries);
    }

    /** Renk esyada korunur (kirilinca esya, yerlestirilince blok). */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (this.paint >= 0) {
            builder.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(this.paint));
        }
    }

    @Override
    protected void applyImplicitComponents(net.minecraft.core.component.DataComponentGetter components) {
        super.applyImplicitComponents(components);
        net.minecraft.world.item.component.DyedItemColor dyed = components.get(net.minecraft.core.component.DataComponents.DYED_COLOR);
        this.paint = dyed == null ? -1 : dyed.rgb() & 0xFFFFFF;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return this.inventory;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.inventory = items;
    }

    @Override
    public int getContainerSize() {
        return this.inventory.size();
    }

    /** Orijinal canPlaceItem: boya yuvasina sadece boya, ve yuvada zaten 1 boya yoksa. */
    @Override
    public boolean canPlaceItem(int index, ItemStack stack) {
        return index != 0 || (stack.getItem() instanceof DyeItem && this.inventory.get(index).getCount() < 1);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.vehicle.workstation");
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory playerInventory) {
        return new WorkstationMenu(containerId, playerInventory, this, this.worldPosition);
    }

    @Override
    public BlockPos getScreenOpeningData(ServerPlayer player) {
        return this.worldPosition;
    }

    /** Tezgah kirilinca esyalar yere duser (orijinal: kirilinca duser). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            Containers.dropContents(this.level, pos, this);
        }
    }
}
