package com.mrcrayfish.vehicle.inventory;

import com.mrcrayfish.vehicle.ModMenus;
import com.mrcrayfish.vehicle.entity.EngineType;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import com.mrcrayfish.vehicle.item.EngineItem;
import com.mrcrayfish.vehicle.item.WheelItem;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Arac duzenleme menusu (Tur 4, orijinal EditVehicleContainer, ayni yuva konumlari ve ayni shift+tik sirasi).
 * Yuvalar: 0 = motor (aracin motor turune uyan motor, 1 adet), 1 = tekerlek (arac tekerlek degistirebiliyorsa, 1 adet),
 * 2-28 oyuncu envanteri, 29-37 hizli erisim. Yuvalar aracin kendi parcalarini gosterir: esya yuvaya konunca arac o parcayi alir,
 * yuvadan alinca arac parcayi kaybeder (orijinal EditVehicleContainer + PoweredVehicleEntity#updateSlots).
 */
public class EditVehicleMenu extends AbstractContainerMenu {
    private final Container vehicleInventory;
    private final PoweredVehicleEntity vehicle;

    /** Istemci tarafi (Fabric acilis verisi: aracin varlik numarasi). */
    public EditVehicleMenu(int containerId, Inventory playerInventory, int vehicleId) {
        this(containerId, playerInventory, findVehicle(playerInventory.player, vehicleId));
    }

    /** Sunucu ve istemci: arac belirli; yuva icerigi aracin mevcut motor/tekerlegi. */
    public EditVehicleMenu(int containerId, Inventory playerInventory, PoweredVehicleEntity vehicle) {
        super(ModMenus.EDIT_VEHICLE, containerId);
        this.vehicle = vehicle;
        boolean server = !playerInventory.player.level().isClientSide();
        boolean[] ready = {false};
        this.vehicleInventory = new SimpleContainer(2) {
            @Override
            public void setChanged() {
                super.setChanged();
                if (ready[0] && server && vehicle != null) {
                    vehicle.editEngineChanged(this.getItem(0));
                    vehicle.editWheelsChanged(this.getItem(1));
                }
            }
        };
        if (vehicle != null) {
            this.vehicleInventory.setItem(0, vehicle.getEditEngineStack());
            this.vehicleInventory.setItem(1, vehicle.getEditWheelStack());
        }
        ready[0] = true;

        this.addSlot(new Slot(this.vehicleInventory, 0, 8, 17) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return vehicle != null && vehicle.getEditEngineType() != EngineType.NONE && stack.getItem() instanceof EngineItem engine
                        && engine.getEngineType() == vehicle.getEditEngineType();
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        this.addSlot(new Slot(this.vehicleInventory, 1, 8, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return vehicle != null && vehicle.canChangeWheelsPublic() && stack.getItem() instanceof WheelItem;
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

    private static PoweredVehicleEntity findVehicle(Player player, int id) {
        Entity entity = player.level().getEntity(id);
        return entity instanceof PoweredVehicleEntity powered ? powered : null;
    }

    public Container getVehicleInventory() {
        return this.vehicleInventory;
    }

    public PoweredVehicleEntity getVehicle() {
        return this.vehicle;
    }

    /** Orijinal: arac yasiyor ve oyuncu 8 blok icinde. */
    @Override
    public boolean stillValid(Player player) {
        return this.vehicle != null && this.vehicle.isAlive() && this.vehicle.distanceTo(player) < 8.0F;
    }

    /** Orijinal EditVehicleContainer#quickMoveStack: yuvadan envantere; envanterden once motor yuvasina, olmazsa tekerlek yuvasina. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack slotStack = slot.getItem();
            result = slotStack.copy();
            int vehicleSlots = this.vehicleInventory.getContainerSize();
            if (index < vehicleSlots) {
                if (!this.moveItemStackTo(slotStack, vehicleSlots, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (this.getSlot(0).mayPlace(slotStack)) {
                if (!this.moveItemStackTo(slotStack, 0, 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.getSlot(1).mayPlace(slotStack) || !this.moveItemStackTo(slotStack, 1, vehicleSlots, false)) {
                return ItemStack.EMPTY;
            }
            if (slotStack.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }
}
