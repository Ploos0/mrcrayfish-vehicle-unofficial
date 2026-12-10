package com.mrcrayfish.vehicle.inventory;

import com.mrcrayfish.vehicle.ModMenus;
import com.mrcrayfish.vehicle.item.EngineItem;
import com.mrcrayfish.vehicle.item.WheelItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;

/**
 * Is tezgahi menusu (orijinal WorkstationContainer, ayni yuva konumlari ve ayni shift+tik sirasi).
 * Yuvalar: 0 = boya (sadece boya, 1 adet), 1 = motor (sadece motor, 1 adet), 2 = tekerlek (sadece tekerlek, 1 adet),
 * 3-29 oyuncu envanteri, 30-38 hizli erisim cubugu.
 */
public class WorkstationMenu extends AbstractContainerMenu {
    private final Container workstation;
    private final BlockPos pos;

    /** Istemci tarafi (Fabric acilis verisi: tezgahin konumu). */
    public WorkstationMenu(int containerId, Inventory playerInventory, BlockPos pos) {
        this(containerId, playerInventory, new SimpleContainer(3), pos);
    }

    public WorkstationMenu(int containerId, Inventory playerInventory, Container workstation, BlockPos pos) {
        super(ModMenus.WORKSTATION, containerId);
        this.workstation = workstation;
        this.pos = pos;

        this.addSlot(new Slot(workstation, 0, 173, 30) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof DyeItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        this.addSlot(new Slot(workstation, 1, 193, 30) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof EngineItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        this.addSlot(new Slot(workstation, 2, 213, 30) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof WheelItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 9; x++) {
                this.addSlot(new Slot(playerInventory, x + y * 9 + 9, 8 + x * 18, 102 + y * 18));
            }
        }

        for (int x = 0; x < 9; x++) {
            this.addSlot(new Slot(playerInventory, x, 8 + x * 18, 160));
        }
    }

    /**
     * Orijinalde her zaman true idi. Tezgah kirilirsa menu acik kalip esya kopyalanmasin diye (esyalar kirilinca dusuyor):
     * tezgah hala yerinde ve oyuncu yakinda mi diye bakilir (sadece bu fark; sunucu tarafi, istemcide hep gecerli).
     */
    @Override
    public boolean stillValid(Player player) {
        if (this.workstation instanceof SimpleContainer) {
            return true;
        }
        return Container.stillValidBlockEntity((net.minecraft.world.level.block.entity.BlockEntity) this.workstation, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack stack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);

        if (slot != null && slot.hasItem()) {
            ItemStack slotStack = slot.getItem();
            stack = slotStack.copy();

            if (index < 3) {
                if (!this.moveItemStackTo(slotStack, 3, 36, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (slotStack.getItem() instanceof DyeItem) {
                    if (!this.moveItemStackTo(slotStack, 0, 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (slotStack.getItem() instanceof EngineItem) {
                    if (!this.moveItemStackTo(slotStack, 1, 2, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (slotStack.getItem() instanceof WheelItem) {
                    if (!this.moveItemStackTo(slotStack, 2, 3, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index < 31) {
                    if (!this.moveItemStackTo(slotStack, 31, 39, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index < 39 && !this.moveItemStackTo(slotStack, 3, 31, false)) {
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

    public BlockPos getPos() {
        return this.pos;
    }

    public Container getWorkstation() {
        return this.workstation;
    }
}
