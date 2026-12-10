package com.mrcrayfish.vehicle.entity;

import com.mrcrayfish.vehicle.ModSounds;
import net.minecraft.sounds.SoundEvent;

/**
 * Orijinal PoweredVehicleEntity.FuelPortType: depo kapagi turu. DEFAULT = buyuk kapak, SMALL = kucuk kapak
 * (ATV, dirt bike, jet ski, hiz teknesi). Modeller: models/vehicle/(small_)fuel_door_(closed|open).json.
 * Ses degerleri orijinaldeki sayilar AYNEN (acma sesi hacim/perde, kapama sesi hacim/perde).
 */
public enum FuelPortType {
    DEFAULT("fuel_door_closed", "fuel_door_open", "fuel_hole",
            ModSounds.ENTITY_VEHICLE_FUEL_PORT_LARGE_OPEN, 0.25F, 0.6F, ModSounds.ENTITY_VEHICLE_FUEL_PORT_LARGE_CLOSE, 0.12F, 0.6F),
    SMALL("small_fuel_door_closed", "small_fuel_door_open", "small_fuel_hole",
            ModSounds.ENTITY_VEHICLE_FUEL_PORT_SMALL_OPEN, 0.4F, 0.6F, ModSounds.ENTITY_VEHICLE_FUEL_PORT_SMALL_CLOSE, 0.3F, 0.6F);

    public final String closedItem;
    public final String openItem;
    /** Orijinalde YOK (yeni): acik kapagin girisinde gorunen koyu delik/yuva modeli (SORUNLAR 19). */
    public final String holeItem;
    public final SoundEvent openSound;
    public final float openVolume;
    public final float openPitch;
    public final SoundEvent closeSound;
    public final float closeVolume;
    public final float closePitch;

    FuelPortType(String closedItem, String openItem, String holeItem, SoundEvent openSound, float openVolume, float openPitch,
                 SoundEvent closeSound, float closeVolume, float closePitch) {
        this.closedItem = closedItem;
        this.openItem = openItem;
        this.holeItem = holeItem;
        this.openSound = openSound;
        this.openVolume = openVolume;
        this.openPitch = openPitch;
        this.closeSound = closeSound;
        this.closeVolume = closeVolume;
        this.closePitch = closePitch;
    }
}
