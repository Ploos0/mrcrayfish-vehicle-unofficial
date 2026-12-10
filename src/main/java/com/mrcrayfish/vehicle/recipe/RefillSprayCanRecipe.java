package com.mrcrayfish.vehicle.recipe;

import com.mrcrayfish.vehicle.ModRecipes;
import com.mrcrayfish.vehicle.item.SprayCanItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Orijinal RecipeRefillSprayCan: calisma masasinda bir RENKLI sprey kutusu + bir RENKSIZ sprey kutusu =
 * renkli kutunun tamamen dolu kopyasi (20 puskurtme). Orijinal gibi sprey kutusu olmayan baska esyalar sayilmaz (yok sayilir).
 */
public class RefillSprayCanRecipe extends CustomRecipe {
    @Override
    public boolean matches(CraftingInput input, Level level) {
        ItemStack colored = ItemStack.EMPTY;
        ItemStack empty = ItemStack.EMPTY;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (!stack.isEmpty() && stack.getItem() instanceof SprayCanItem) {
                if (SprayCanItem.hasColor(stack)) {
                    if (!colored.isEmpty()) {
                        return false;
                    }
                    colored = stack;
                } else {
                    if (!empty.isEmpty()) {
                        return false;
                    }
                    empty = stack;
                }
            }
        }
        return !colored.isEmpty() && !empty.isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack colored = ItemStack.EMPTY;
        ItemStack empty = ItemStack.EMPTY;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (!stack.isEmpty() && stack.getItem() instanceof SprayCanItem) {
                if (SprayCanItem.hasColor(stack)) {
                    if (!colored.isEmpty()) {
                        return ItemStack.EMPTY;
                    }
                    colored = stack.copy();
                } else {
                    if (!empty.isEmpty()) {
                        return ItemStack.EMPTY;
                    }
                    empty = stack.copy();
                }
            }
        }
        if (!colored.isEmpty() && !empty.isEmpty()) {
            colored.setCount(1);
            SprayCanItem.refill(colored);
            return colored;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public RecipeSerializer<RefillSprayCanRecipe> getSerializer() {
        return ModRecipes.REFILL_SPRAY_CAN;
    }
}
