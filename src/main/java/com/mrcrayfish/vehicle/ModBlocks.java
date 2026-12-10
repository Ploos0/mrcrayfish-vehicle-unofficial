package com.mrcrayfish.vehicle;

import com.mrcrayfish.vehicle.block.JackBlock;
import com.mrcrayfish.vehicle.block.JackBlockEntity;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Bloklar. ADIM 11: sadece kriko (Jack). Diger bloklar (workstation, benzin pompasi...) sonra.
 */
public final class ModBlocks {
    private ModBlocks() {}

    private static final ResourceKey<Block> JACK_KEY = ResourceKey.create(Registries.BLOCK, VehicleMod.id("jack"));

    // Orijinal Material.PISTON: piston benzeri sertlik/ses
    public static final Block JACK = Registry.register(BuiltInRegistries.BLOCK, JACK_KEY,
            new JackBlock(BlockBehaviour.Properties.of().setId(JACK_KEY).strength(1.5F).sound(SoundType.METAL).noOcclusion()));

    public static final Item JACK_ITEM = registerBlockItem("jack", JACK);

    public static final BlockEntityType<JackBlockEntity> JACK_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, VehicleMod.id("jack"),
            new BlockEntityType<>(JackBlockEntity::new, Set.of(JACK)));

    // Tur 1: trafik konisi (orijinal Material.CLAY, sertlik 0.5) ve hiz pedi (orijinal Material.STONE, sertlik 0.6)
    private static final ResourceKey<Block> TRAFFIC_CONE_KEY = ResourceKey.create(Registries.BLOCK, VehicleMod.id("traffic_cone"));
    public static final Block TRAFFIC_CONE = Registry.register(BuiltInRegistries.BLOCK, TRAFFIC_CONE_KEY,
            new com.mrcrayfish.vehicle.block.TrafficConeBlock(BlockBehaviour.Properties.of().setId(TRAFFIC_CONE_KEY)
                    .strength(0.5F).sound(SoundType.STONE).noOcclusion()));
    // ADIM 50: orijinal ItemTrafficCone getEquipmentSlot=HEAD -> basa takilabilir (sapka). Yerlestirme de korunur (kereviz gibi).
    public static final Item TRAFFIC_CONE_ITEM = registerHeadBlockItem("traffic_cone", TRAFFIC_CONE);

    private static final ResourceKey<Block> BOOST_PAD_KEY = ResourceKey.create(Registries.BLOCK, VehicleMod.id("boost_pad"));
    public static final Block BOOST_PAD = Registry.register(BuiltInRegistries.BLOCK, BOOST_PAD_KEY,
            new com.mrcrayfish.vehicle.block.BoostPadBlock(BlockBehaviour.Properties.of().setId(BOOST_PAD_KEY)
                    .strength(0.6F).sound(SoundType.STONE).noOcclusion()));
    public static final Item BOOST_PAD_ITEM = registerBlockItem("boost_pad", BOOST_PAD);

    // Tur 3: is tezgahi (orijinal Material.METAL, sertlik 1.0) ve arac sandigi (orijinal Material.METAL, 1.5 / 5.0)
    private static final ResourceKey<Block> WORKSTATION_KEY = ResourceKey.create(Registries.BLOCK, VehicleMod.id("workstation"));
    public static final Block WORKSTATION = Registry.register(BuiltInRegistries.BLOCK, WORKSTATION_KEY,
            new com.mrcrayfish.vehicle.block.WorkstationBlock(BlockBehaviour.Properties.of().setId(WORKSTATION_KEY)
                    .strength(1.0F).sound(SoundType.METAL).noOcclusion()));
    public static final Item WORKSTATION_ITEM = registerBlockItem("workstation", WORKSTATION);
    public static final BlockEntityType<com.mrcrayfish.vehicle.block.WorkstationBlockEntity> WORKSTATION_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, VehicleMod.id("workstation"),
            new BlockEntityType<>(com.mrcrayfish.vehicle.block.WorkstationBlockEntity::new, Set.of(WORKSTATION)));

    private static final ResourceKey<Block> VEHICLE_CRATE_KEY = ResourceKey.create(Registries.BLOCK, VehicleMod.id("vehicle_crate"));
    public static final Block VEHICLE_CRATE = Registry.register(BuiltInRegistries.BLOCK, VEHICLE_CRATE_KEY,
            new com.mrcrayfish.vehicle.block.VehicleCrateBlock(BlockBehaviour.Properties.of().setId(VEHICLE_CRATE_KEY)
                    .strength(1.5F, 5.0F).sound(SoundType.METAL).noOcclusion()));
    public static final Item VEHICLE_CRATE_ITEM = registerBlockItem("vehicle_crate", VEHICLE_CRATE);
    public static final BlockEntityType<com.mrcrayfish.vehicle.block.VehicleCrateBlockEntity> VEHICLE_CRATE_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, VehicleMod.id("vehicle_crate"),
            new BlockEntityType<>(com.mrcrayfish.vehicle.block.VehicleCrateBlockEntity::new, Set.of(VEHICLE_CRATE)));

    // Tur 3: yakit varilleri (orijinal Material.METAL, 1.0) ve benzin pompasi (orijinal Material.HEAVY_METAL, 1.0)
    private static final ResourceKey<Block> FUEL_DRUM_KEY = ResourceKey.create(Registries.BLOCK, VehicleMod.id("fuel_drum"));
    public static final Block FUEL_DRUM = Registry.register(BuiltInRegistries.BLOCK, FUEL_DRUM_KEY,
            new com.mrcrayfish.vehicle.block.FuelDrumBlock(com.mrcrayfish.vehicle.VehicleConfig.FUEL_DRUM_CAPACITY, BlockBehaviour.Properties.of().setId(FUEL_DRUM_KEY)
                    .strength(1.0F).sound(SoundType.METAL).noOcclusion()));
    public static final Item FUEL_DRUM_ITEM = registerBlockItem("fuel_drum", FUEL_DRUM);
    private static final ResourceKey<Block> INDUSTRIAL_FUEL_DRUM_KEY = ResourceKey.create(Registries.BLOCK, VehicleMod.id("industrial_fuel_drum"));
    public static final Block INDUSTRIAL_FUEL_DRUM = Registry.register(BuiltInRegistries.BLOCK, INDUSTRIAL_FUEL_DRUM_KEY,
            new com.mrcrayfish.vehicle.block.FuelDrumBlock(com.mrcrayfish.vehicle.VehicleConfig.INDUSTRIAL_FUEL_DRUM_CAPACITY, BlockBehaviour.Properties.of().setId(INDUSTRIAL_FUEL_DRUM_KEY)
                    .strength(1.0F).sound(SoundType.METAL).noOcclusion()));
    public static final Item INDUSTRIAL_FUEL_DRUM_ITEM = registerBlockItem("industrial_fuel_drum", INDUSTRIAL_FUEL_DRUM);
    public static final BlockEntityType<com.mrcrayfish.vehicle.block.FuelDrumBlockEntity> FUEL_DRUM_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, VehicleMod.id("fuel_drum"),
            new BlockEntityType<>(com.mrcrayfish.vehicle.block.FuelDrumBlockEntity::new, Set.of(FUEL_DRUM, INDUSTRIAL_FUEL_DRUM)));

    private static final ResourceKey<Block> GAS_PUMP_KEY = ResourceKey.create(Registries.BLOCK, VehicleMod.id("gas_pump"));
    public static final Block GAS_PUMP = Registry.register(BuiltInRegistries.BLOCK, GAS_PUMP_KEY,
            new com.mrcrayfish.vehicle.block.GasPumpBlock(BlockBehaviour.Properties.of().setId(GAS_PUMP_KEY)
                    .strength(1.0F).sound(SoundType.METAL).noOcclusion()));
    public static final Item GAS_PUMP_ITEM = registerBlockItem("gas_pump", GAS_PUMP);
    public static final BlockEntityType<com.mrcrayfish.vehicle.block.GasPumpBlockEntity> GAS_PUMP_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, VehicleMod.id("gas_pump"),
            new BlockEntityType<>(com.mrcrayfish.vehicle.block.GasPumpBlockEntity::new, Set.of(GAS_PUMP)));
    /** Pompanin UST blogu (orijinal GasPumpTileEntity): tabancayi tutan oyuncu bilgisi. */
    public static final BlockEntityType<com.mrcrayfish.vehicle.block.GasPumpTopBlockEntity> GAS_PUMP_TOP_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, VehicleMod.id("gas_pump_top"),
            new BlockEntityType<>(com.mrcrayfish.vehicle.block.GasPumpTopBlockEntity::new, Set.of(GAS_PUMP)));

    // Tur 5: sivi makineleri (orijinal Material.HEAVY_METAL, sertlik 1.0; cikarici noOcclusion, karistirici tam blok)
    private static final ResourceKey<Block> FLUID_EXTRACTOR_KEY = ResourceKey.create(Registries.BLOCK, VehicleMod.id("fluid_extractor"));
    public static final Block FLUID_EXTRACTOR = Registry.register(BuiltInRegistries.BLOCK, FLUID_EXTRACTOR_KEY,
            new com.mrcrayfish.vehicle.block.FluidExtractorBlock(BlockBehaviour.Properties.of().setId(FLUID_EXTRACTOR_KEY)
                    .strength(1.0F).sound(SoundType.METAL).noOcclusion()));
    public static final Item FLUID_EXTRACTOR_ITEM = registerBlockItem("fluid_extractor", FLUID_EXTRACTOR);
    public static final BlockEntityType<com.mrcrayfish.vehicle.block.FluidExtractorBlockEntity> FLUID_EXTRACTOR_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, VehicleMod.id("fluid_extractor"),
            new BlockEntityType<>(com.mrcrayfish.vehicle.block.FluidExtractorBlockEntity::new, Set.of(FLUID_EXTRACTOR)));

    private static final ResourceKey<Block> FLUID_MIXER_KEY = ResourceKey.create(Registries.BLOCK, VehicleMod.id("fluid_mixer"));
    public static final Block FLUID_MIXER = Registry.register(BuiltInRegistries.BLOCK, FLUID_MIXER_KEY,
            new com.mrcrayfish.vehicle.block.FluidMixerBlock(BlockBehaviour.Properties.of().setId(FLUID_MIXER_KEY)
                    .strength(1.0F).sound(SoundType.METAL)));
    public static final Item FLUID_MIXER_ITEM = registerBlockItem("fluid_mixer", FLUID_MIXER);
    public static final BlockEntityType<com.mrcrayfish.vehicle.block.FluidMixerBlockEntity> FLUID_MIXER_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, VehicleMod.id("fluid_mixer"),
            new BlockEntityType<>(com.mrcrayfish.vehicle.block.FluidMixerBlockEntity::new, Set.of(FLUID_MIXER)));

    // Tur 5 / 2. parca: sivi borusu ve pompasi (orijinal Material.HEAVY_METAL? NETHERITE sesi, sertlik 0.5)
    private static final ResourceKey<Block> FLUID_PIPE_KEY = ResourceKey.create(Registries.BLOCK, VehicleMod.id("fluid_pipe"));
    public static final Block FLUID_PIPE = Registry.register(BuiltInRegistries.BLOCK, FLUID_PIPE_KEY,
            new com.mrcrayfish.vehicle.block.FluidPipeBlock(BlockBehaviour.Properties.of().setId(FLUID_PIPE_KEY)
                    .strength(0.5F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()));
    public static final Item FLUID_PIPE_ITEM = registerBlockItem("fluid_pipe", FLUID_PIPE);
    public static final BlockEntityType<com.mrcrayfish.vehicle.block.PipeBlockEntity> FLUID_PIPE_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, VehicleMod.id("fluid_pipe"),
            new BlockEntityType<>(com.mrcrayfish.vehicle.block.PipeBlockEntity::new, Set.of(FLUID_PIPE)));

    private static final ResourceKey<Block> FLUID_PUMP_KEY = ResourceKey.create(Registries.BLOCK, VehicleMod.id("fluid_pump"));
    public static final Block FLUID_PUMP = Registry.register(BuiltInRegistries.BLOCK, FLUID_PUMP_KEY,
            new com.mrcrayfish.vehicle.block.FluidPumpBlock(BlockBehaviour.Properties.of().setId(FLUID_PUMP_KEY)
                    .strength(0.5F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()));
    public static final Item FLUID_PUMP_ITEM = registerBlockItem("fluid_pump", FLUID_PUMP);
    public static final BlockEntityType<com.mrcrayfish.vehicle.block.PumpBlockEntity> FLUID_PUMP_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, VehicleMod.id("fluid_pump"),
            new BlockEntityType<>(com.mrcrayfish.vehicle.block.PumpBlockEntity::new, Set.of(FLUID_PUMP)));
    private static Item registerBlockItem(String name, Block block) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, VehicleMod.id(name));
        Item item = new BlockItem(block, new Item.Properties().setId(key).useBlockDescriptionPrefix());
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    private static Item registerHeadBlockItem(String name, Block block) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, VehicleMod.id(name));
        Item item = new BlockItem(block, new Item.Properties().setId(key).useBlockDescriptionPrefix()
                .component(net.minecraft.core.component.DataComponents.EQUIPPABLE,
                        net.minecraft.world.item.equipment.Equippable.builder(net.minecraft.world.entity.EquipmentSlot.HEAD)
                                .setSwappable(false).build()));
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    /** Sinif yuklemesini tetikler. */
    public static void init() {}
}
