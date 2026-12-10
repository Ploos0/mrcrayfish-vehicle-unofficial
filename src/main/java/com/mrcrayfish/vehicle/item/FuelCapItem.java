package com.mrcrayfish.vehicle.item;

import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Arac depo kapagi (YENI OZELLIK, orijinalde yok). Cikarilinca bu esya verilir; her kapak, kapagi cikik her araca takilir.
 * Yere dusen kapak her esya gibi 5 dakikada yok olur. "Vehicle" (arac kimligi) etiketi eskiden geri donus icindi.
 */
public class FuelCapItem extends Item {
    public FuelCapItem(Properties properties) {
        super(properties);
    }

    public static ItemStack create(UUID vehicle) {
        ItemStack stack = new ItemStack(com.mrcrayfish.vehicle.ModItems.FUEL_CAP);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString("Vehicle", vehicle.toString()));
        return stack;
    }

    /** Bagli arac; baglanmamissa null. */
    public static UUID getVehicle(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return null;
        }
        return data.copyTag().getString("Vehicle").map(s -> {
            try {
                return UUID.fromString(s);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }).orElse(null);
    }
}