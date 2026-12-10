package com.mrcrayfish.vehicle;

import com.mojang.serialization.MapCodec;
import com.mrcrayfish.vehicle.recipe.ColorSprayCanRecipe;
import com.mrcrayfish.vehicle.recipe.RefillSprayCanRecipe;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;

/** Ozel tarif turleri (orijinal ModRecipeSerializers: color_spray_can, refill_spray_can). */
public final class ModRecipes {
    private ModRecipes() {}

    public static final RecipeSerializer<ColorSprayCanRecipe> COLOR_SPRAY_CAN = register("color_spray_can", ColorSprayCanRecipe::new);
    public static final RecipeSerializer<RefillSprayCanRecipe> REFILL_SPRAY_CAN = register("refill_spray_can", RefillSprayCanRecipe::new);

    private static <T extends CustomRecipe> RecipeSerializer<T> register(String name, Supplier<T> factory) {
        RecipeSerializer<T> serializer = new RecipeSerializer<>(MapCodec.unit(factory), StreamCodec.unit(factory.get()));
        return Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, VehicleMod.id(name), serializer);
    }

    /** Sinif yuklemesini tetikler. */
    public static void init() {}
}
