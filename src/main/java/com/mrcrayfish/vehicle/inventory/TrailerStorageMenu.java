package com.mrcrayfish.vehicle.inventory;

import java.util.function.Predicate;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Romork depolama menusu (orijinal StorageContainer, 3 satir x 9). Yuvalar filtreli: ekici sadece tohum, gubreleyici sadece kemik tozu
 * (orijinal IStorage#isStorageItem). Istemcide vanilla sandik ekrani acilir (GENERIC_9x3); yerlesim ayni, filtreyi sunucu uygular.
 */
public class TrailerStorageMenu extends AbstractContainerMenu {
    private static final int ROWS = 3;
    private final Container container;

    public TrailerStorageMenu(int containerId, Inventory playerInventory, Container container, Predicate<ItemStack> filter) {
        super(MenuType.GENERIC_9x3, containerId);
        this.container = container;
        container.startOpen(playerInventory.player);
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(container, col + row * 9, 8 + col * 18, 18 + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return filter.test(stack);
                    }
                });
            }
        }
        this.addStandardInventorySlots(playerInventory, 8, 84);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            int storageSlots = ROWS * 9;
            if (index < storageSlots) {
                if (!this.moveItemStackTo(stack, storageSlots, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(stack, 0, storageSlots, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.container.stopOpen(player);
    }
}
