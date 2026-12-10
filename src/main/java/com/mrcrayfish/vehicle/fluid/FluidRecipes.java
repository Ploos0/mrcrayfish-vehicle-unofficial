package com.mrcrayfish.vehicle.fluid;

import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Sivi makinesi tarifleri. Orijinalde data/vehicle/recipes/*.json (blaze_juice_extracting, ender_sap_extracting, fuelium_mixing);
 * burada ayni degerler kodda (SAPMA: ozel tarif turu yerine sabit liste; icerik birebir ayni).
 */
public final class FluidRecipes {
    private FluidRecipes() {}

    /** Sivi makinelerinde ekrana gonderilen sayisal sivi kodu: 0 = bos. */
    private static final String[] IDS = {"", "fuelium", "blaze_juice", "ender_sap"};

    /** Orijinal FluidUtils#getAverageFluidColor (still dokusunun ortalama rengi, RGB). */
    private static final int[] COLORS = {0xFFFFFF, 0x96F42F, 0xFFC800, 0x0A5D50};

    public static int fluidIndex(String name) {
        for (int i = 1; i < IDS.length; i++) {
            if (IDS[i].equals(name)) {
                return i;
            }
        }
        return 0;
    }

    public static String fluidName(int index) {
        return index > 0 && index < IDS.length ? IDS[index] : "";
    }

    public static int averageColor(String name) {
        return COLORS[fluidIndex(name)];
    }

    public record Extract(Item ingredient, String fluid, int amount) {}

    public record Mix(String inputOne, int amountOne, String inputTwo, int amountTwo, Item ingredient, String result, int amount) {
        /** Orijinal getFluidAmount: giris sivisinin miktari, yoksa -1. */
        public int amountOf(String fluid) {
            if (this.inputOne.equals(fluid)) {
                return this.amountOne;
            }
            if (this.inputTwo.equals(fluid)) {
                return this.amountTwo;
            }
            return -1;
        }
    }

    public static final List<Extract> EXTRACTING = List.of(
            new Extract(Items.BLAZE_ROD, "blaze_juice", 450),
            new Extract(Items.ENDER_PEARL, "ender_sap", 600));

    public static final List<Mix> MIXING = List.of(
            new Mix("ender_sap", 200, "blaze_juice", 200, Items.GLOWSTONE_DUST, "fuelium", 400));

    public static Extract extractFor(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        for (Extract recipe : EXTRACTING) {
            if (stack.is(recipe.ingredient())) {
                return recipe;
            }
        }
        return null;
    }

    /** Orijinal FluidMixerRecipe#matches: iki giris deposundaki siviyle (kati sirasi onemsiz) ve ekstra esyayla eslesen tarif. */
    public static Mix mixFor(String blazeTankFluid, String enderSapTankFluid, ItemStack ingredient) {
        if (blazeTankFluid.isEmpty() || enderSapTankFluid.isEmpty() || ingredient.isEmpty()) {
            return null;
        }
        for (Mix recipe : MIXING) {
            boolean fluids = (recipe.inputOne().equals(enderSapTankFluid) && recipe.inputTwo().equals(blazeTankFluid))
                    || (recipe.inputOne().equals(blazeTankFluid) && recipe.inputTwo().equals(enderSapTankFluid));
            if (fluids && ingredient.is(recipe.ingredient())) {
                return recipe;
            }
        }
        return null;
    }

    public static boolean isMixIngredient(ItemStack stack) {
        for (Mix recipe : MIXING) {
            if (stack.is(recipe.ingredient())) {
                return true;
            }
        }
        return false;
    }

    /** Orijinal isValidFluid: bir tarifin girisi olan sivilar (karistirici giris depolari). */
    public static boolean isMixInput(String fluid) {
        for (Mix recipe : MIXING) {
            if (recipe.inputOne().equals(fluid) || recipe.inputTwo().equals(fluid)) {
                return true;
            }
        }
        return false;
    }
}
