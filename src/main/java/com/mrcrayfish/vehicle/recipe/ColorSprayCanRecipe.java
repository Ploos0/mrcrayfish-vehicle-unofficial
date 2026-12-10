package com.mrcrayfish.vehicle.recipe;

import com.mrcrayfish.vehicle.ModRecipes;
import com.mrcrayfish.vehicle.item.SprayCanItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Orijinal RecipeColorSprayCan: calisma masasinda bir sprey kutusu + bir ya da daha fazla boya = kutu o renge boyanir
 * (renkli kutuya boya eklenirse renkler karisir). Karisim formulu SprayCanItem#dyeStack.
 */
public class ColorSprayCanRecipe extends CustomRecipe {
    @Override
    public boolean matches(CraftingInput input, Level level) {
        ItemStack can = ItemStack.EMPTY;
        int dyes = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof SprayCanItem) {
                if (!can.isEmpty()) {
                    return false;
                }
                can = stack;
            } else if (stack.is(ItemTags.DYES) && stack.has(DataComponents.DYE)) {
                dyes++;
            } else {
                return false;
            }
        }
        return !can.isEmpty() && dyes > 0;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack can = ItemStack.EMPTY;
        List<DyeColor> dyes = new ArrayList<>();
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof SprayCanItem) {
                if (!can.isEmpty()) {
                    return ItemStack.EMPTY;
                }
                can = stack;
            } else {
                DyeColor dye = stack.get(DataComponents.DYE);
                if (dye == null) {
                    return ItemStack.EMPTY;
                }
                dyes.add(dye);
            }
        }
        return !can.isEmpty() && !dyes.isEmpty() ? SprayCanItem.dyeStack(can, dyes) : ItemStack.EMPTY;
    }

    @Override
    public RecipeSerializer<ColorSprayCanRecipe> getSerializer() {
        return ModRecipes.COLOR_SPRAY_CAN;
    }
}
