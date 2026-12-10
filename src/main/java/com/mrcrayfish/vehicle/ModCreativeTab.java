package com.mrcrayfish.vehicle;

// NOT: FabricCreativeModeTab import yolunu IDE ile dogrulayin (26.2 dokumaninda "FabricCreativeModeTab.builder()").
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public final class ModCreativeTab {
    private ModCreativeTab() {}

    public static final ResourceKey<CreativeModeTab> KEY =
            ResourceKey.create(BuiltInRegistries.CREATIVE_MODE_TAB.key(), VehicleMod.id("vehicle"));

    public static void init() {
        CreativeModeTab tab = FabricCreativeModeTab.builder()
                .icon(() -> new ItemStack(ModItems.IRON_SMALL_ENGINE))   // orijinalle ayni simge
                .title(Component.translatable("itemGroup.vehicle"))      // orijinal lang anahtari
                .displayItems((params, output) -> {
                    output.accept(ModItems.PANEL);
                    output.accept(ModItems.STANDARD_WHEEL);
                    output.accept(ModItems.SPORTS_WHEEL);
                    output.accept(ModItems.RACING_WHEEL);
                    output.accept(ModItems.OFF_ROAD_WHEEL);
                    output.accept(ModItems.SNOW_WHEEL);
                    output.accept(ModItems.ALL_TERRAIN_WHEEL);
                    output.accept(ModItems.PLASTIC_WHEEL);
                    output.accept(ModItems.IRON_SMALL_ENGINE);
                    output.accept(ModItems.GOLD_SMALL_ENGINE);
                    output.accept(ModItems.DIAMOND_SMALL_ENGINE);
                    output.accept(ModItems.NETHERITE_SMALL_ENGINE);
                    output.accept(ModItems.IRON_LARGE_ENGINE);
                    output.accept(ModItems.GOLD_LARGE_ENGINE);
                    output.accept(ModItems.DIAMOND_LARGE_ENGINE);
                    output.accept(ModItems.NETHERITE_LARGE_ENGINE);
                    output.accept(ModItems.IRON_ELECTRIC_ENGINE);
                    output.accept(ModItems.GOLD_ELECTRIC_ENGINE);
                    output.accept(ModItems.DIAMOND_ELECTRIC_ENGINE);
                    output.accept(ModItems.NETHERITE_ELECTRIC_ENGINE);
                    output.accept(ModItems.SPRAY_CAN);
                    output.accept(ModItems.JERRY_CAN);
                    output.accept(ModItems.INDUSTRIAL_JERRY_CAN);
                    output.accept(ModItems.FUEL_CAP);
                    output.accept(ModItems.WRENCH);
                    output.accept(ModItems.HAMMER);
                    output.accept(ModItems.KEY);
                    output.accept(ModBlocks.JACK_ITEM);
                    output.accept(ModBlocks.TRAFFIC_CONE_ITEM);
                    output.accept(ModBlocks.BOOST_PAD_ITEM);
                    // Tur 3
                    output.accept(ModBlocks.WORKSTATION_ITEM);
                    output.accept(ModBlocks.FUEL_DRUM_ITEM);
                    output.accept(ModBlocks.INDUSTRIAL_FUEL_DRUM_ITEM);
                    output.accept(ModBlocks.GAS_PUMP_ITEM);
                    output.accept(ModBlocks.FLUID_EXTRACTOR_ITEM);
                    output.accept(ModBlocks.FLUID_MIXER_ITEM);
                    output.accept(ModBlocks.FLUID_PIPE_ITEM);
                    output.accept(ModBlocks.FLUID_PUMP_ITEM);
                    output.accept(com.mrcrayfish.vehicle.fluid.ModFluids.FUELIUM.bucket);
                    output.accept(com.mrcrayfish.vehicle.fluid.ModFluids.BLAZE_JUICE.bucket);
                    output.accept(com.mrcrayfish.vehicle.fluid.ModFluids.ENDER_SAP.bucket);
                    // Orijinal: her arac icin "yaratici sandik" (demir motor + standart tekerlekle acilir)
                    for (String vehicle : com.mrcrayfish.vehicle.common.WorkstationRecipes.VEHICLES) {
                        output.accept(com.mrcrayfish.vehicle.block.VehicleCrateBlock.create(vehicle,
                                com.mrcrayfish.vehicle.entity.VehicleEntity.DEFAULT_COLOR, ItemStack.EMPTY, ItemStack.EMPTY, true));
                    }
                })
                .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, KEY, tab);
    }
}
