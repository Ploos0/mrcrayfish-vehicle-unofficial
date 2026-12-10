package com.mrcrayfish.vehicle.item;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;

/**
 * Sprey boya (orijinal SprayCanItem + IDyeable). Orijinalde renk NBT "Color", kalan puskurtme NBT "RemainingSprays" idi;
 * burada renk = DYED_COLOR bilesenii (yoksa kutu renksiz), kalan puskurtme = dayaniklilik (kapasite - hasar, kapasite 20).
 * Renk calisma masasinda boyayla verilir (ColorSprayCanRecipe), yeniden doldurma RefillSprayCanRecipe.
 * Dayaniklilik cubugu orijinal gibi SADECE renkliyken ve kullanilmisken gorunur (orijinal showDurabilityBar).
 */
public class SprayCanItem extends Item {
    public SprayCanItem(Properties properties) {
        super(properties);
    }

    /** Orijinal IDyeable#hasColor. */
    public static boolean hasColor(ItemStack stack) {
        return stack.has(DataComponents.DYED_COLOR);
    }

    /** Orijinal IDyeable#getColor (renk yoksa -1). */
    public static int getColor(ItemStack stack) {
        DyedItemColor dyed = stack.get(DataComponents.DYED_COLOR);
        return dyed == null ? -1 : dyed.rgb() & 0xFFFFFF;
    }

    /** Orijinal SprayCanItem#getRemainingSprays: kalan puskurtme orani (0..1). */
    public static float getRemainingFraction(ItemStack stack) {
        int max = stack.getMaxDamage();
        return max <= 0 ? 0.0F : (max - stack.getDamageValue()) / (float) max;
    }

    /** Orijinal SprayCanItem#showDurabilityBar: renkli VE kullanilmis (kalan < kapasite). */
    @Override
    public boolean isBarVisible(ItemStack stack) {
        return hasColor(stack) && stack.isDamaged();
    }

    /** Kutuya karistirilan boyalarin adlari (virgullu, sirayla; bos olabilir). */
    public static String getDyeNames(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? "" : data.copyTag().getStringOr("Dyes", "");
    }

    /** Orijinal SprayCanItem#refill: kutuyu tamamen doldur (kalan = kapasite). */
    public static void refill(ItemStack stack) {
        stack.setDamageValue(0);
    }

    /**
     * Orijinal IDyeable#dyeStack: kutunun mevcut rengi (varsa) + boyalar ortalamasi (deri zirh boyama formulu);
     * kutuyu kopyalar (kalan puskurtme korunur). Boya listesi bos olamaz.
     */
    public static ItemStack dyeStack(ItemStack stack, List<DyeColor> dyes) {
        if (!(stack.getItem() instanceof SprayCanItem)) {
            return ItemStack.EMPTY;
        }
        ItemStack result = stack.copy();
        result.setCount(1);
        int[] combined = new int[3];
        int maxColor = 0;
        int colorCount = 0;
        if (hasColor(stack)) {
            int color = getColor(result);
            float red = (color >> 16 & 255) / 255.0F;
            float green = (color >> 8 & 255) / 255.0F;
            float blue = (color & 255) / 255.0F;
            maxColor = (int) (maxColor + Math.max(red, Math.max(green, blue)) * 255.0F);
            combined[0] = (int) (combined[0] + red * 255.0F);
            combined[1] = (int) (combined[1] + green * 255.0F);
            combined[2] = (int) (combined[2] + blue * 255.0F);
            colorCount++;
        }
        for (DyeColor dye : dyes) {
            int rgb = dye.getTextureDiffuseColor();
            int red = rgb >> 16 & 255;
            int green = rgb >> 8 & 255;
            int blue = rgb & 255;
            maxColor += Math.max(red, Math.max(green, blue));
            combined[0] += red;
            combined[1] += green;
            combined[2] += blue;
            colorCount++;
        }
        if (colorCount == 0) {
            return ItemStack.EMPTY;
        }
        int red = combined[0] / colorCount;
        int green = combined[1] / colorCount;
        int blue = combined[2] / colorCount;
        float averageColor = (float) maxColor / (float) colorCount;
        float maxValue = (float) Math.max(red, Math.max(green, blue));
        red = (int) (red * averageColor / maxValue);
        green = (int) (green * averageColor / maxValue);
        blue = (int) (blue * averageColor / maxValue);
        int finalColor = (red << 8) + green;
        finalColor = (finalColor << 8) + blue;
        result.set(DataComponents.DYED_COLOR, new DyedItemColor(finalColor & 0xFFFFFF));
        // Yeni ozellik (kullanici istedi): karistirilan boyalarin adlari kutuda saklanir (SHIFT ipucunda gosterilir)
        StringBuilder names = new StringBuilder(getDyeNames(stack));
        for (DyeColor dye : dyes) {
            if (names.length() > 0) {
                names.append(',');
            }
            names.append(dye.getName());
        }
        final String joined = names.toString();
        CustomData.update(DataComponents.CUSTOM_DATA, result, tag -> tag.putString("Dyes", joined));
        return result;
    }
}
