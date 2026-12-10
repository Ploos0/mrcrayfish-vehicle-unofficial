package com.mrcrayfish.vehicle.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import com.mrcrayfish.vehicle.VehicleMod;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

/**
 * Tur 1: arac tuslari (orijinal KeyBinds). Ayarlar > Kontroller'den degistirilebilir.
 * H = korna, C = koltuk degistir.
 */
public final class ModKeys {
    private ModKeys() {}

    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(VehicleMod.id("vehicle"));

    public static final KeyMapping HORN = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.vehicle.horn", InputConstants.KEY_H, CATEGORY));

    public static final KeyMapping CYCLE_SEATS = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.vehicle.cycle_seats", InputConstants.KEY_C, CATEGORY));

    /** Tur 4: romork bagla / ayir (orijinal KEY_HITCH_TRAILER, Sol Ctrl). */
    public static final KeyMapping HITCH_TRAILER = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.vehicle.hitch_trailer", InputConstants.KEY_LCONTROL, CATEGORY));

    /** Sinif yuklemesini tetikler. */
    public static void init() {}
}
