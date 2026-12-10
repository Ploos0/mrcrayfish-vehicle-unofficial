package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import com.mrcrayfish.vehicle.fluid.FluidRecipes;
import com.mrcrayfish.vehicle.fluid.TankStore;
import com.mrcrayfish.vehicle.inventory.FluidMixerMenu;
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
 * Sivi karistirici blok varligi (orijinal FluidMixerTileEntity): yuva 0 = yakit, yuva 1 = karistirma esyasi (Glowstone Dust).
 * Uc depo: Blaze Juice girisi (5000 mB), Ender Sap girisi (5000 mB), Fuelium cikisi (10000 mB). Karistirma 100 tick.
 * Tarif: 200 mB Ender Sap + 200 mB Blaze Juice + 1 Glowstone Dust = 400 mB Fuelium.
 */
public class FluidMixerBlockEntity extends BaseContainerBlockEntity implements ExtendedMenuProvider<BlockPos>, com.mrcrayfish.vehicle.fluid.FluidAccess {
    public static final int SLOT_FUEL = 0;
    public static final int SLOT_INGREDIENT = 1;
    public static final int INPUT_CAPACITY = com.mrcrayfish.vehicle.VehicleConfig.MIXER_INPUT_CAPACITY;
    public static final int OUTPUT_CAPACITY = com.mrcrayfish.vehicle.VehicleConfig.MIXER_OUTPUT_CAPACITY;
    public static final int MIX_TIME = com.mrcrayfish.vehicle.VehicleConfig.MIXER_MIX_TIME;

    private NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
    private final TankStore tankBlaze = new TankStore(INPUT_CAPACITY, FluidRecipes::isMixInput);
    private final TankStore tankEnderSap = new TankStore(INPUT_CAPACITY, FluidRecipes::isMixInput);
    private final TankStore tankFuelium = new TankStore(OUTPUT_CAPACITY, "fuelium"::equals);
    private FluidRecipes.Mix currentRecipe;
    private int remainingFuel;
    private int fuelMaxProgress;
    private int extractionProgress;
    private boolean mixing;

    /** Menuye giden veri: 0 ilerleme, 1 kalan yakit, 2 yakit toplam, 3-5 miktarlar (blaze, ender, fuelium), 6-8 sivi kodlari. */
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            FluidMixerBlockEntity be = FluidMixerBlockEntity.this;
            return switch (index) {
                case 0 -> be.extractionProgress;
                case 1 -> be.remainingFuel;
                case 2 -> be.fuelMaxProgress;
                case 3 -> be.tankBlaze.getAmount();
                case 4 -> be.tankEnderSap.getAmount();
                case 5 -> be.tankFuelium.getAmount();
                case 6 -> FluidRecipes.fluidIndex(be.tankBlaze.getFluid());
                case 7 -> FluidRecipes.fluidIndex(be.tankEnderSap.getFluid());
                case 8 -> FluidRecipes.fluidIndex(be.tankFuelium.getFluid());
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return 9;
        }
    };

    public FluidMixerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.FLUID_MIXER_BLOCK_ENTITY, pos, state);
    }

    /** Orijinal getCapability: yuze gore depo (sol = Blaze Juice, on = Ender Sap, sag = Fuelium); diger yuzler yok. */
    @Override
    public com.mrcrayfish.vehicle.fluid.FluidHandler getFluidHandler(net.minecraft.core.Direction side) {
        net.minecraft.core.Direction facing = this.getBlockState().getValue(FluidMixerBlock.FACING);
        if (side == facing.getCounterClockWise()) {
            return this.tankBlaze;
        }
        if (side == facing) {
            return this.tankEnderSap;
        }
        if (side == facing.getClockWise()) {
            return this.tankFuelium;
        }
        return null;
    }

    @Override
    public void fluidChanged() {
        this.changed();
    }

    public TankStore getTankBlaze() {
        return this.tankBlaze;
    }

    public TankStore getTankEnderSap() {
        return this.tankEnderSap;
    }

    public TankStore getTankFuelium() {
        return this.tankFuelium;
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

    public static void serverTick(Level level, BlockPos pos, BlockState state, FluidMixerBlockEntity be) {
        be.tick();
    }

    /** Orijinal tick(): ayni sira ve ayni kosullar. */
    private void tick() {
        ItemStack ingredient = this.getItem(SLOT_INGREDIENT);
        ItemStack fuel = this.getItem(SLOT_FUEL);

        if (this.currentRecipe == null && !ingredient.isEmpty()) {
            this.currentRecipe = FluidRecipes.mixFor(this.tankBlaze.getFluid(), this.tankEnderSap.getFluid(), ingredient);
        } else if (!this.canMix(this.currentRecipe)) {
            this.currentRecipe = null;
            this.extractionProgress = 0;
        }

        if (this.canMix(this.currentRecipe)) {
            this.updateFuel(fuel);
            if (this.remainingFuel > 0) {
                this.setMixing(true);
                if (this.extractionProgress++ == MIX_TIME) {
                    FluidRecipes.Mix recipe = this.currentRecipe;
                    this.tankFuelium.fill(recipe.result(), recipe.amount());
                    this.tankBlaze.drain(recipe.amountOf(this.tankBlaze.getFluid()));
                    this.tankEnderSap.drain(recipe.amountOf(this.tankEnderSap.getFluid()));
                    this.shrinkItem(SLOT_INGREDIENT);
                    this.extractionProgress = 0;
                    this.currentRecipe = null;
                    this.changed();
                }
            } else {
                this.extractionProgress = 0;
                this.setMixing(false);
            }
        } else {
            this.extractionProgress = 0;
            this.setMixing(false);
        }

        if (this.remainingFuel > 0) {
            this.remainingFuel--;
            this.updateFuel(fuel);
            if (this.remainingFuel == 0) {
                this.setMixing(false);
            }
        }
    }

    private void updateFuel(ItemStack fuel) {
        if (!fuel.isEmpty() && this.remainingFuel == 0 && this.canMix(this.currentRecipe)) {
            int burn = this.burnTime(fuel);
            if (burn > 0) {
                this.fuelMaxProgress = burn;
                this.remainingFuel = burn;
                this.shrinkItem(SLOT_FUEL);
            }
        }
    }

    private boolean canMix(FluidRecipes.Mix recipe) {
        if (recipe == null) {
            return false;
        }
        ItemStack ingredient = this.getItem(SLOT_INGREDIENT);
        if (!ingredient.is(recipe.ingredient())) {
            return false;
        }
        if (this.tankBlaze.isEmpty() || this.tankEnderSap.isEmpty()) {
            return false;
        }
        if (this.tankBlaze.getAmount() < recipe.amountOf(this.tankBlaze.getFluid())) {
            return false;
        }
        if (this.tankEnderSap.getAmount() < recipe.amountOf(this.tankEnderSap.getFluid())) {
            return false;
        }
        if (this.tankFuelium.getAmount() >= this.tankFuelium.getCapacity()) {
            return false;
        }
        return this.tankFuelium.getAmount() + recipe.amount() <= this.tankFuelium.getCapacity();
    }

    private void shrinkItem(int index) {
        ItemStack stack = this.getItem(index);
        stack.shrink(1);
        if (stack.isEmpty()) {
            this.setItem(index, ItemStack.EMPTY);
        }
        this.setChanged();
    }

    private void setMixing(boolean state) {
        if (this.mixing != state && this.level != null) {
            this.mixing = state;
            this.level.setBlock(this.worldPosition, this.getBlockState().setValue(FluidMixerBlock.ENABLED, state), 3);
        }
    }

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
        this.tankBlaze.load(input, "TankBlaze");
        this.tankEnderSap.load(input, "TankEnderSap");
        this.tankFuelium.load(input, "TankFuelium");
        this.remainingFuel = input.getIntOr("RemainingFuel", 0);
        this.fuelMaxProgress = input.getIntOr("FuelMaxProgress", 0);
        this.extractionProgress = input.getIntOr("ExtractionProgress", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items);
        this.tankBlaze.save(output, "TankBlaze");
        this.tankEnderSap.save(output, "TankEnderSap");
        this.tankFuelium.save(output, "TankFuelium");
        output.putInt("RemainingFuel", this.remainingFuel);
        output.putInt("FuelMaxProgress", this.fuelMaxProgress);
        output.putInt("ExtractionProgress", this.extractionProgress);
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
        return index == SLOT_INGREDIENT && FluidRecipes.isMixIngredient(stack);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.fluid_mixer");
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory playerInventory) {
        return new FluidMixerMenu(containerId, playerInventory, this, this.data, this.worldPosition);
    }

    @Override
    public BlockPos getScreenOpeningData(ServerPlayer player) {
        return this.worldPosition;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            Containers.dropContents(this.level, pos, this);
        }
    }
}
