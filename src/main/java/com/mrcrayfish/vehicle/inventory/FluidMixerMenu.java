package com.mrcrayfish.vehicle.inventory;

import com.mrcrayfish.vehicle.ModMenus;
import com.mrcrayfish.vehicle.fluid.FluidRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Sivi karistirici menusu (orijinal FluidMixerContainer, ayni yuva konumlari): yuva 0 = yakit (9,50), yuva 1 = esya (103,41),
 * 2-28 envanter (y 98), 29-37 hizli erisim (y 156). Veri: 0 ilerleme, 1 kalan yakit, 2 yakit toplam, 3-5 miktarlar, 6-8 sivi kodlari.
 */
public class FluidMixerMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerData data;
    private final BlockPos pos;

    public FluidMixerMenu(int containerId, Inventory playerInventory, BlockPos pos) {
        this(containerId, playerInventory, new SimpleContainer(2), new SimpleContainerData(9), pos);
    }

    public FluidMixerMenu(int containerId, Inventory playerInventory, Container container, ContainerData data, BlockPos pos) {
        super(ModMenus.FLUID_MIXER, containerId);
        this.container = container;
        this.data = data;
        this.pos = pos;

        this.addSlot(new FluidExtractorMenu.FuelSlot(container, 0, 9, 50));
        this.addSlot(new Slot(container, 1, 103, 41) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return FluidRecipes.isMixIngredient(stack);
            }
        });

        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 9; x++) {
                this.addSlot(new Slot(playerInventory, x + y * 9 + 9, 8 + x * 18, 98 + y * 18));
            }
        }
        for (int x = 0; x < 9; x++) {
            this.addSlot(new Slot(playerInventory, x, 8 + x * 18, 156));
        }

        this.addDataSlots(data);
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

    public int getBlazeLevel() {
        return this.data.get(3);
    }

    public int getEnderSapLevel() {
        return this.data.get(4);
    }

    public int getFueliumLevel() {
        return this.data.get(5);
    }

    public String getBlazeFluid() {
        return FluidRecipes.fluidName(this.data.get(6));
    }

    public String getEnderSapFluid() {
        return FluidRecipes.fluidName(this.data.get(7));
    }

    public String getFueliumFluid() {
        return FluidRecipes.fluidName(this.data.get(8));
    }

    public ItemStack getIngredient() {
        return this.container.getItem(1);
    }

    public BlockPos getPos() {
        return this.pos;
    }

    /** Orijinal canMix() (istemci): ekstra esya + iki giris sivisi + eslesen tarif. */
    public FluidRecipes.Mix getActiveRecipe() {
        FluidRecipes.Mix recipe = FluidRecipes.mixFor(this.getBlazeFluid(), this.getEnderSapFluid(), this.getIngredient());
        if (recipe == null) {
            return null;
        }
        if (this.getBlazeLevel() < recipe.amountOf(this.getBlazeFluid()) || this.getEnderSapLevel() < recipe.amountOf(this.getEnderSapFluid())) {
            return null;
        }
        if (this.getFueliumLevel() >= 10000 || this.getFueliumLevel() + recipe.amount() > 10000) {
            return null;
        }
        return recipe;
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
                if (FluidRecipes.isMixIngredient(slotStack)) {
                    if (!this.moveItemStackTo(slotStack, 1, 2, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (FluidExtractorMenu.isFuel(slotStack)) {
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
