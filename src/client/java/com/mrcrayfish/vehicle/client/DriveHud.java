package com.mrcrayfish.vehicle.client;

import com.mrcrayfish.vehicle.VehicleConfig;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Orijinal OverlayHandler + CameraHandler:
 * - Hiz gostergesi: araca binince sol ustte "BPS: x.x" (saniyede blok; orijinalde yakit yazisi da vardi, bizde yakit halkasi var).
 *   Ayar: enabledSpeedometer.
 * - Otomatik kamera KALDIRILDI (kullanici karari ADIM 49): kamera binildigi gibi kalir.
 * Atlanan: orijinaldeki "araca binikken gorus acisi (FOV) hizla degismesin" kismi.
 */
public final class DriveHud {
    private DriveHud() {}

    private static final DecimalFormat FORMAT = new DecimalFormat("0.0", DecimalFormatSymbols.getInstance(Locale.ROOT));

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(VehicleMod.MOD_ID, "speedometer"), DriveHud::extract);
    }

    private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        if (!VehicleConfig.ENABLED_SPEEDOMETER) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getVehicle() instanceof PoweredVehicleEntity vehicle)) {
            return;
        }
        double speed = Math.sqrt(Math.pow(vehicle.getX() - vehicle.xo, 2) + Math.pow(vehicle.getY() - vehicle.yo, 2)
                + Math.pow(vehicle.getZ() - vehicle.zo, 2)) * 20.0;
        Component text = Component.literal("BPS: ").withStyle(ChatFormatting.BOLD)
                .append(Component.literal(FORMAT.format(speed)).withStyle(ChatFormatting.YELLOW));
        graphics.text(mc.font, text, 10, 10, 0xFFFFFFFF, true);
    }
}
