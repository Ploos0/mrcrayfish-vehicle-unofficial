package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import com.mrcrayfish.vehicle.fluid.FluidRecipes;
import com.mrcrayfish.vehicle.fluid.TankStore;
import com.mrcrayfish.vehicle.inventory.FluidExtractorMenu;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;

/**
 * Sivi cikarici blok varligi (orijinal FluidExtractorTileEntity): yuva 0 = yakit, yuva 1 = eslesen esya (Blaze Rod / Ender Pearl).
 * Firin gibi yakitla calisir; esya 600 tick sonra sivi olur (blaze rod = 450 mB Blaze Juice, ender pearl = 600 mB Ender Sap).
 * Depo 5000 mB (orijinal Config extractorCapacity), sure 600 tick (extractorExtractTime).
 */
public class FluidExtractorBlockEntity extends BaseContainerBlockEntity implements ExtendedMenuProvider<BlockPos>, com.mrcrayfish.vehicle.fluid.FluidAccess {
    public static final int SLOT_FUEL = 0;
    public static final int SLOT_SOURCE = 1;
    public static final int CAPACITY = com.mrcrayfish.vehicle.VehicleConfig.EXTRACTOR_CAPACITY;
    public static final int EXTRACT_TIME = com.mrcrayfish.vehicle.VehicleConfig.EXTRACTOR_EXTRACT_TIME;

    private NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
    private final TankStore tank = new TankStore(CAPACITY, f -> true);
    private FluidRecipes.Extract currentRecipe;
    private int remainingFuel;
    private int fuelMaxProgress;
    private int extractionProgress;
    private boolean extracting;

    /** Menuye giden veri: 0 ilerleme, 1 kalan yakit, 2 yakit toplam, 3 sivi kodu, 4 sivi miktari. */
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> FluidExtractorBlockEntity.this.extractionProgress;
                case 1 -> FluidExtractorBlockEntity.this.remainingFuel;
                case 2 -> FluidExtractorBlockEntity.this.fuelMaxProgress;
                case 3 -> FluidRecipes.fluidIndex(FluidExtractorBlockEntity.this.tank.getFluid());
                case 4 -> FluidExtractorBlockEntity.this.tank.getAmount();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return 5;
        }
    };

    public FluidExtractorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.FLUID_EXTRACTOR_BLOCK_ENTITY, pos, state);
    }

    /** Orijinal TileFluidHandlerSynced: her yuzden tek depo. */
    @Override
    public com.mrcrayfish.vehicle.fluid.FluidHandler getFluidHandler(net.minecraft.core.Direction side) {
        return this.tank;
    }

    @Override
    public void fluidChanged() {
        this.changed();
    }

    public TankStore getTank() {
        return this.tank;
    }

    public ContainerData getData() {
        return this.data;
    }

    private int burnTime(ItemStack stack) {
        if (stack.isEmpty() || !(this.level instanceof ServerLevel serverLevel)) {
            return 0;
        }
        return ResolvableInt.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::burnTime, this.getLootContext(serverLevel), 0);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FluidExtractorBlockEntity be) {
        be.tick();
    }

    /** Orijinal tick(): ayni sira ve ayni kosullar. */
    private void tick() {
        ItemStack source = this.getItem(SLOT_SOURCE);
        ItemStack fuel = this.getItem(SLOT_FUEL);

        if (source.isEmpty()) {
            this.currentRecipe = null;
            this.extractionProgress = 0;
        } else if (this.currentRecipe == null || !source.is(this.currentRecipe.ingredient())) {
            this.currentRecipe = FluidRecipes.extractFor(source);
        }

        this.updateFuel(source, fuel);

        if (this.remainingFuel > 0 && this.canFillWithFluid(source)) {
            this.setExtracting(true);
            if (this.extractionProgress++ == EXTRACT_TIME) {
                this.tank.fill(this.currentRecipe.fluid(), this.currentRecipe.amount());
                this.extractionProgress = 0;
                this.shrinkItem(SLOT_SOURCE);
                this.currentRecipe = null;
                this.changed();
            }
        } else {
            this.extractionProgress = 0;
            this.setExtracting(false);
        }

        if (this.remainingFuel > 0) {
            this.remainingFuel--;
            this.updateFuel(source, fuel);
            if (this.remainingFuel == 0) {
                this.setExtracting(false);
            }
        }
    }

    private void updateFuel(ItemStack source, ItemStack fuel) {
        if (!fuel.isEmpty() && this.remainingFuel == 0 && this.canFillWithFluid(source)) {
            int burn = this.burnTime(fuel);
            if (burn > 0) {
                this.fuelMaxProgress = burn;
                this.remainingFuel = burn;
                this.shrinkItem(SLOT_FUEL);
            }
        }
    }

    private boolean canFillWithFluid(ItemStack stack) {
        FluidRecipes.Extract recipe = this.currentRecipe;
        return recipe != null && stack.is(recipe.ingredient())
                && this.tank.getAmount() < this.tank.getCapacity()
                && (this.tank.isEmpty() || this.tank.getFluid().equals(recipe.fluid()))
                && this.tank.getAmount() + recipe.amount() <= this.tank.getCapacity();
    }

    private void shrinkItem(int index) {
        ItemStack stack = this.getItem(index);
        stack.shrink(1);
        if (stack.isEmpty()) {
            this.setItem(index, ItemStack.EMPTY);
        }
        this.setChanged();
    }

    private void setExtracting(boolean state) {
        if (this.extracting != state && this.level != null) {
            this.extracting = state;
            this.level.setBlock(this.worldPosition, this.getBlockState().setValue(FluidExtractorBlock.ENABLED, state), 3);
        }
    }

    /** Sivi degisince kaydet + istemciye (cizici icin) bildir. */
    public void changed() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items = NonNullList.withSize(2, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, this.items);
        this.extractionProgress = input.getIntOr("ExtractionProgress", 0);
        this.remainingFuel = input.getIntOr("RemainingFuel", 0);
        this.fuelMaxProgress = input.getIntOr("FuelMaxProgress", 0);
        this.tank.load(input, "Tank");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items);
        output.putInt("ExtractionProgress", this.extractionProgress);
        output.putInt("RemainingFuel", this.remainingFuel);
        output.putInt("FuelMaxProgress", this.fuelMaxProgress);
        this.tank.save(output, "Tank");
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveCustomOnly(registries);
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return this.items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    public int getContainerSize() {
        return 2;
    }

    @Override
    public boolean canPlaceItem(int index, ItemStack stack) {
        if (index == SLOT_FUEL) {
            return stack.has(DataComponents.COOKING_FUEL) || stack.is(Items.BUCKET);
        }
        return index == SLOT_SOURCE && FluidRecipes.extractFor(stack) != null;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.fluid_extractor");
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory playerInventory) {
        return new FluidExtractorMenu(containerId, playerInventory, this, this.data, this.worldPosition);
    }

    @Override
    public BlockPos getScreenOpeningData(ServerPlayer player) {
        return this.worldPosition;
    }

    /** Kirilinca esyalar duser (orijinal onRemove); sivi esyayla gider (playerWillDestroy). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            Containers.dropContents(this.level, pos, this);
        }
    }
}
