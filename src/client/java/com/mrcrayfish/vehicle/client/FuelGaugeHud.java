package com.mrcrayfish.vehicle.client;

import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.Locale;

/**
 * YENI OZELLIK (SORUNLAR 20, orijinalde yok): arac surerken sag altta kucuk simit yakit gostergesi.
 * Dolu depo = tam halka, yakit azaldikca kisalir; ortada kalan litre (1 L = 100 mB).
 */
public final class FuelGaugeHud {
    private FuelGaugeHud() {}

    private static final float OUTER = 19.0F;
    private static final float INNER = 15.5F;
    private static final int MARGIN = 8;
    private static final float TEXT_SCALE = 0.75F;
    private static final int TRACK_COLOR = 0x60000000;
    private static final int FUEL_COLOR = 0xB0D8D2A8;
    private static final int LOW_COLOR = 0xC0D89050; // depo %20 altinda
    private static final int TEXT_COLOR = 0xFFE0E0E0;

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(VehicleMod.MOD_ID, "fuel_gauge"), FuelGaugeHud::extract);
    }

    private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!com.mrcrayfish.vehicle.VehicleConfig.FUEL_ENABLED) {
            return;
        }
        if (mc.player == null || !(mc.player.getVehicle() instanceof PoweredVehicleEntity vehicle)
                || vehicle.getControllingPassenger() != mc.player || vehicle.getFuelCapacity() <= 0F) {
            return;
        }
        float fraction = Math.max(0.0F, Math.min(1.0F, vehicle.getFuel() / vehicle.getFuelCapacity()));
        float cx = graphics.guiWidth() - MARGIN - OUTER;
        float cy = graphics.guiHeight() - MARGIN - OUTER;
        drawRing(graphics, mc, cx, cy, fraction);

        String text = String.format(Locale.ROOT, "%.1f L", vehicle.getFuel() / 100.0F);
        if (mc.getLanguageManager().getSelected().startsWith("tr")) {
            text = text.replace('.', ',');
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx, cy);
        graphics.pose().scale(TEXT_SCALE, TEXT_SCALE);
        graphics.text(mc.font, text, -mc.font.width(text) / 2, -4, TEXT_COLOR, true);
        graphics.pose().popMatrix();
    }

    /** Halka ekranin gercek piksellerinde, satir satir cizilir (arayuz olceginde kenarlar tirtikli olmasin). */
    private static void drawRing(GuiGraphicsExtractor graphics, Minecraft mc, float cx, float cy, float fraction) {
        float scale = (float) mc.getWindow().getGuiScale();
        int outer = Math.round(OUTER * scale);
        float inner = INNER * scale;
        double filled = fraction * Math.PI * 2.0;
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx, cy);
        graphics.pose().scale(1.0F / scale, 1.0F / scale);
        for (int y = -outer; y < outer; y++) {
            int runStart = -outer;
            int runColor = 0;
            for (int x = -outer; x <= outer; x++) {
                int color = 0;
                if (x < outer) {
                    double px = x + 0.5;
                    double py = y + 0.5;
                    double distance = Math.sqrt(px * px + py * py);
                    if (distance <= outer && distance >= inner) {
                        double angle = Math.atan2(px, -py); // 0 = ust, saat yonu
                        if (angle < 0.0) {
                            angle += Math.PI * 2.0;
                        }
                        color = angle <= filled ? (fraction < 0.2F ? LOW_COLOR : FUEL_COLOR) : TRACK_COLOR;
                    }
                }
                if (color != runColor) {
                    if (runColor != 0) {
                        graphics.fill(runStart, y, x, y + 1, runColor);
                    }
                    runStart = x;
                    runColor = color;
                }
            }
        }
        graphics.pose().popMatrix();
    }
}
