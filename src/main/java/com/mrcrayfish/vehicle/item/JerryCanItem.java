package com.mrcrayfish.vehicle.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Bidon (Tur 3, orijinal JerryCanItem). Icinde FUELIUM tutar (mB, CUSTOM_DATA "Fuel"). Kapasite: bidon 5000, endustriyel 15000;
 * dolum/bosaltma hizi 500 mB/tik (orijinal Config). Doluluk esyanin cubugunda gorunur (orijinal de cubuk gosteriyordu).
 * Doldurma: yakit varili, benzin pompasi deposu (sag tik). Bosaltma: araca sag tik.
 * Yaratici modda bidon bitmez (test kolayligi; Tur 2'ye kadarki davranis).
 */
public class JerryCanItem extends Item {
    public static final int FILL_RATE = com.mrcrayfish.vehicle.VehicleConfig.JERRY_CAN_FILL_RATE;
    private final int capacity;

    public JerryCanItem(int capacity, Properties properties) {
        super(properties);
        this.capacity = capacity;
    }

    public int getCapacity() {
        return this.capacity;
    }

    public static int getFuel(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : data.copyTag().getIntOr("Fuel", 0);
    }

    public static void setFuel(ItemStack stack, int amount) {
        int clamped = Math.max(0, amount);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("Fuel", clamped));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getFuel(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * getFuel(stack) / (float) this.capacity);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return Mth.hsvToRgb(0.15F, 0.9F, 1.0F); // sari (fuelium rengi)
    }
}
