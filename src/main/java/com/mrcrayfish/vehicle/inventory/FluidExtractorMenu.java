package com.mrcrayfish.vehicle.inventory;

import com.mrcrayfish.vehicle.ModMenus;
import com.mrcrayfish.vehicle.block.FluidExtractorBlockEntity;
import com.mrcrayfish.vehicle.fluid.FluidRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Sivi cikarici menusu (orijinal FluidExtractorContainer, ayni yuva konumlari): yuva 0 = yakit (33,34), yuva 1 = esya (64,33),
 * 2-28 envanter, 29-37 hizli erisim cubugu. Veri: 0 ilerleme, 1 kalan yakit, 2 yakit toplam, 3 sivi kodu, 4 sivi miktari.
 */
public class FluidExtractorMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerData data;
    private final BlockPos pos;

    public FluidExtractorMenu(int containerId, Inventory playerInventory, BlockPos pos) {
        this(containerId, playerInventory, new SimpleContainer(2), new SimpleContainerData(5), pos);
    }

    public FluidExtractorMenu(int containerId, Inventory playerInventory, Container container, ContainerData data, BlockPos pos) {
        super(ModMenus.FLUID_EXTRACTOR, containerId);
        this.container = container;
        this.data = data;
        this.pos = pos;

        this.addSlot(new FuelSlot(container, 0, 33, 34));
        this.addSlot(new Slot(container, 1, 64, 33) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return FluidRecipes.extractFor(stack) != null;
            }
        });

        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 9; x++) {
                this.addSlot(new Slot(playerInventory, x + y * 9 + 9, 8 + x * 18, 84 + y * 18));
            }
        }
        for (int x = 0; x < 9; x++) {
            this.addSlot(new Slot(playerInventory, x, 8 + x * 18, 142));
        }

        this.addDataSlots(data);
    }

    /** Orijinal FuelSlot: yakit ya da kova (kova 1 adet). */
    public static class FuelSlot extends Slot {
        public FuelSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return isFuel(stack) || stack.is(Items.BUCKET);
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return stack.is(Items.BUCKET) ? 1 : super.getMaxStackSize(stack);
        }
    }

    public static boolean isFuel(ItemStack stack) {
        return stack.has(DataComponents.COOKING_FUEL);
    }

    public int getExtractionProgress() {
        return this.data.get(0);
    }

    public int getRemainingFuel() {
        return this.data.get(1);
    }

    public int getFuelMaxProgress() {
        return this.data.get(2);
    }

    public String getFluidName() {
        return FluidRecipes.fluidName(this.data.get(3));
    }

    public int getFluidLevel() {
        return this.data.get(4);
    }

    public BlockPos getPos() {
        return this.pos;
    }

    /** Orijinal canExtract(): esyaya gore tarif var, depoda yer var, sivi ayni. */
    public FluidRecipes.Extract getActiveRecipe() {
        FluidRecipes.Extract recipe = FluidRecipes.extractFor(this.container.getItem(1));
        if (recipe == null) {
            return null;
        }
        int amount = this.getFluidLevel();
        String fluid = this.getFluidName();
        int capacity = FluidExtractorBlockEntity.CAPACITY;
        boolean ok = amount < capacity && (amount <= 0 || fluid.equals(recipe.fluid())) && amount + recipe.amount() <= capacity;
        return ok ? recipe : null;
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.container instanceof SimpleContainer) {
            return true;
        }
        return Container.stillValidBlockEntity((net.minecraft.world.level.block.entity.BlockEntity) this.container, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack stack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack slotStack = slot.getItem();
            stack = slotStack.copy();

            if (index == 0 || index == 1) {
                if (!this.moveItemStackTo(slotStack, 2, 38, true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (FluidRecipes.extractFor(slotStack) != null) {
                    if (!this.moveItemStackTo(slotStack, 1, 2, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (isFuel(slotStack)) {
                    if (!this.moveItemStackTo(slotStack, 0, 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index < 29) {
                    if (!this.moveItemStackTo(slotStack, 29, 38, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index < 38 && !this.moveItemStackTo(slotStack, 2, 29, false)) {
                    return ItemStack.EMPTY;
                }
            }

            if (slotStack.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            if (slotStack.getCount() == stack.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, slotStack);
        }
        return stack;
    }
}
