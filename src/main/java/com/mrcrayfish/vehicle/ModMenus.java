package com.mrcrayfish.vehicle;

import com.mrcrayfish.vehicle.inventory.WorkstationMenu;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** Menuler (orijinal ModContainers). Is tezgahi: acilista tezgahin konumu istemciye gonderilir. */
public final class ModMenus {
    private ModMenus() {}

    public static final ExtendedMenuType<WorkstationMenu, BlockPos> WORKSTATION = Registry.register(
            BuiltInRegistries.MENU, VehicleMod.id("workstation"),
            new ExtendedMenuType<>(WorkstationMenu::new, BlockPos.STREAM_CODEC));

    /** Arac duzenleme ekrani (orijinal EDIT_VEHICLE): acilista aracin varlik numarasi gonderilir. */
    public static final ExtendedMenuType<com.mrcrayfish.vehicle.inventory.EditVehicleMenu, Integer> EDIT_VEHICLE = Registry.register(
            BuiltInRegistries.MENU, VehicleMod.id("edit_vehicle"),
            new ExtendedMenuType<>((id, inv, vehicleId) -> new com.mrcrayfish.vehicle.inventory.EditVehicleMenu(id, inv, vehicleId.intValue()),
                    net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /** Sivi makineleri (orijinal FLUID_EXTRACTOR / FLUID_MIXER): acilista blok konumu gonderilir. */
    public static final ExtendedMenuType<com.mrcrayfish.vehicle.inventory.FluidExtractorMenu, BlockPos> FLUID_EXTRACTOR = Registry.register(
            BuiltInRegistries.MENU, VehicleMod.id("fluid_extractor"),
            new ExtendedMenuType<>(com.mrcrayfish.vehicle.inventory.FluidExtractorMenu::new, BlockPos.STREAM_CODEC));

    public static final ExtendedMenuType<com.mrcrayfish.vehicle.inventory.FluidMixerMenu, BlockPos> FLUID_MIXER = Registry.register(
            BuiltInRegistries.MENU, VehicleMod.id("fluid_mixer"),
            new ExtendedMenuType<>(com.mrcrayfish.vehicle.inventory.FluidMixerMenu::new, BlockPos.STREAM_CODEC));

    /** Sinif yuklemesini tetikler. */
    public static void init() {}
}
