package com.mrcrayfish.vehicle.client.screen;

import com.mrcrayfish.vehicle.VehicleMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.network.chat.Component;

/** Sivi makinesi ekranlari icin ortak cizim yardimcilari (orijinal FluidUtils#drawFluidTankInGUI / RenderUtil#drawGradientRectHorizontal). */
final class FluidGui {
    private FluidGui() {}

    /** Orijinal drawFluidTankInGUI: sivinin kendi (hareketli) dokusuyla alttan yukari dolan sutun; 16 pikselde bir doku tekrari. */
    static void drawFluidTank(GuiGraphicsExtractor g, String fluid, int x, int y, double percent, int height) {
        if (fluid.isEmpty() || percent <= 0.0) {
            return;
        }
        TextureAtlasSprite sprite = g.getSprite(new SpriteId(TextureAtlas.LOCATION_BLOCKS, VehicleMod.id("block/" + fluid + "_still")));
        double tankLevel = percent * height;
        int count = 1 + ((int) Math.ceil(tankLevel)) / 16;
        for (int i = 0; i < count; i++) {
            double subHeight = Math.min(16.0, tankLevel - (16.0 * i));
            if (subHeight <= 0.0) {
                continue;
            }
            double offsetY = height - 16.0 * i - subHeight;
            int top = y + (int) Math.round(offsetY);
            int bottom = top + (int) Math.round(subHeight);
            // Dokunun alt kismi gorunsun (orijinal UV): tam dokuyu bottom'a hizala, fazlasini kes
            g.enableScissor(x, top, x + 16, bottom);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, bottom - 16, 16, 16);
            g.disableScissor();
        }
    }

    /** Orijinal drawGradientRectHorizontal: soldan saga renk gecisi (ARGB). */
    static void fillHorizontalGradient(GuiGraphicsExtractor g, int left, int top, int right, int bottom, int startColor, int endColor) {
        int width = right - left;
        if (width <= 0 || bottom <= top) {
            return;
        }
        if (startColor == endColor) {
            g.fill(left, top, right, bottom, startColor);
            return;
        }
        for (int i = 0; i < width; i++) {
            float t = width == 1 ? 0.0F : i / (float) (width - 1);
            int a = lerp(startColor >>> 24, endColor >>> 24, t);
            int r = lerp(startColor >> 16 & 255, endColor >> 16 & 255, t);
            int gr = lerp(startColor >> 8 & 255, endColor >> 8 & 255, t);
            int b = lerp(startColor & 255, endColor & 255, t);
            g.fill(left + i, top, left + i + 1, bottom, (a << 24) | (r << 16) | (gr << 8) | b);
        }
    }

    private static int lerp(int a, int b, float t) {
        return Math.round(a + (b - a) * t);
    }

    /** Depo ustune gelince: sivi adi + miktar / kapasite mB, bos ise "No Fluid". */
    static List<Component> tankTooltip(String fluid, int level, int capacity) {
        List<Component> lines = new ArrayList<>();
        if (!fluid.isEmpty() && level > 0) {
            lines.add(Component.translatable("fluid.vehicle." + fluid));
            lines.add(Component.literal(level + "/" + capacity + " mB").withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable("vehicle.tooltip.no_fluid"));
        }
        return lines;
    }
}
