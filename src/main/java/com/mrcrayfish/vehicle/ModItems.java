package com.mrcrayfish.vehicle;

import com.mrcrayfish.vehicle.entity.EngineTier;
import com.mrcrayfish.vehicle.entity.EngineType;
import com.mrcrayfish.vehicle.entity.WheelType;
import com.mrcrayfish.vehicle.item.EngineItem;
import com.mrcrayfish.vehicle.item.WheelItem;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/**
 * Blok olmayan esyalar; ozellikler (stack, dayaniklilik) orijinal 1.16.X ModItems'tan.
 * Sprey, bidon, ingiliz anahtari, cekic ve anahtar henuz duz Item (davranis sonraki fazda).
 * Kovalar sivi kayitlarindan sonra eklenecek.
 */
public final class ModItems {
    private ModItems() {}

    /** Orijinal Config sprayCanCapacity = 20. Kalan puskurtme = dayaniklilik cubugu (max - hasar). */
    public static final int SPRAY_CAN_CAPACITY = VehicleConfig.SPRAY_CAN_CAPACITY;

    public static final Item PANEL = register("panel", Item::new, new Item.Properties());
    public static final Item STANDARD_WHEEL = register("standard_wheel", p -> new WheelItem(WheelType.STANDARD, p).setColored(), new Item.Properties());
    public static final Item SPORTS_WHEEL = register("sports_wheel", p -> new WheelItem(WheelType.SPORTS, p).setColored(), new Item.Properties());
    public static final Item RACING_WHEEL = register("racing_wheel", p -> new WheelItem(WheelType.RACING, p).setColored(), new Item.Properties());
    public static final Item OFF_ROAD_WHEEL = register("off_road_wheel", p -> new WheelItem(WheelType.OFF_ROAD, p).setColored(), new Item.Properties());
    public static final Item SNOW_WHEEL = register("snow_wheel", p -> new WheelItem(WheelType.SNOW, p).setColored(), new Item.Properties());
    public static final Item ALL_TERRAIN_WHEEL = register("all_terrain_wheel", p -> new WheelItem(WheelType.ALL_TERRAIN, p).setColored(), new Item.Properties());
    public static final Item PLASTIC_WHEEL = register("plastic_wheel", p -> new WheelItem(WheelType.PLASTIC, p), new Item.Properties());
    public static final Item IRON_SMALL_ENGINE = register("iron_small_engine", p -> new EngineItem(EngineType.SMALL_MOTOR, EngineTier.IRON, p), new Item.Properties());
    public static final Item GOLD_SMALL_ENGINE = register("gold_small_engine", p -> new EngineItem(EngineType.SMALL_MOTOR, EngineTier.GOLD, p), new Item.Properties());
    public static final Item DIAMOND_SMALL_ENGINE = register("diamond_small_engine", p -> new EngineItem(EngineType.SMALL_MOTOR, EngineTier.DIAMOND, p), new Item.Properties());
    public static final Item NETHERITE_SMALL_ENGINE = register("netherite_small_engine", p -> new EngineItem(EngineType.SMALL_MOTOR, EngineTier.NETHERITE, p), new Item.Properties());
    public static final Item IRON_LARGE_ENGINE = register("iron_large_engine", p -> new EngineItem(EngineType.LARGE_MOTOR, EngineTier.IRON, p), new Item.Properties());
    public static final Item GOLD_LARGE_ENGINE = register("gold_large_engine", p -> new EngineItem(EngineType.LARGE_MOTOR, EngineTier.GOLD, p), new Item.Properties());
    public static final Item DIAMOND_LARGE_ENGINE = register("diamond_large_engine", p -> new EngineItem(EngineType.LARGE_MOTOR, EngineTier.DIAMOND, p), new Item.Properties());
    public static final Item NETHERITE_LARGE_ENGINE = register("netherite_large_engine", p -> new EngineItem(EngineType.LARGE_MOTOR, EngineTier.NETHERITE, p), new Item.Properties());
    public static final Item IRON_ELECTRIC_ENGINE = register("iron_electric_engine", p -> new EngineItem(EngineType.ELECTRIC_MOTOR, EngineTier.IRON, p), new Item.Properties());
    public static final Item GOLD_ELECTRIC_ENGINE = register("gold_electric_engine", p -> new EngineItem(EngineType.ELECTRIC_MOTOR, EngineTier.GOLD, p), new Item.Properties());
    public static final Item DIAMOND_ELECTRIC_ENGINE = register("diamond_electric_engine", p -> new EngineItem(EngineType.ELECTRIC_MOTOR, EngineTier.DIAMOND, p), new Item.Properties());
    public static final Item NETHERITE_ELECTRIC_ENGINE = register("netherite_electric_engine", p -> new EngineItem(EngineType.ELECTRIC_MOTOR, EngineTier.NETHERITE, p), new Item.Properties());
    // Renk kodu ipucunu orijinal gibi kendimiz yaziyoruz (SprayCanClient); oyunun "Color: #..." satiri gizlenir
    public static final Item SPRAY_CAN = register("spray_can", com.mrcrayfish.vehicle.item.SprayCanItem::new, new Item.Properties().durability(SPRAY_CAN_CAPACITY)
            .component(net.minecraft.core.component.DataComponents.TOOLTIP_DISPLAY,
                    new net.minecraft.world.item.component.TooltipDisplay(false,
                            new java.util.LinkedHashSet<>(java.util.List.of(net.minecraft.core.component.DataComponents.DYED_COLOR)))));
    public static final Item JERRY_CAN = register("jerry_can", p -> new com.mrcrayfish.vehicle.item.JerryCanItem(VehicleConfig.JERRY_CAN_CAPACITY, p), new Item.Properties().stacksTo(1));
    public static final Item INDUSTRIAL_JERRY_CAN = register("industrial_jerry_can", p -> new com.mrcrayfish.vehicle.item.JerryCanItem(VehicleConfig.INDUSTRIAL_JERRY_CAN_CAPACITY, p), new Item.Properties().stacksTo(1));
    public static final Item FUEL_CAP = register("fuel_cap", com.mrcrayfish.vehicle.item.FuelCapItem::new, new Item.Properties().stacksTo(1));
    public static final Item WRENCH = register("wrench", Item::new, new Item.Properties().stacksTo(1));
    public static final Item HAMMER = register("hammer", Item::new, new Item.Properties().sword(net.minecraft.world.item.ToolMaterial.WOOD, 3.0F, -3.0F).durability(200)); // orijinal HammerItem: SwordItem(WOOD, 3, -3)
    public static final Item KEY = register("key", Item::new, new Item.Properties().stacksTo(1));

    /** Tekerlek turune karsilik gelen esya (arac tekerlegi cikarilirken kullanilir). */
    public static Item wheelItem(WheelType type) {
        return switch (type) {
            case STANDARD -> STANDARD_WHEEL;
            case SPORTS -> SPORTS_WHEEL;
            case RACING -> RACING_WHEEL;
            case OFF_ROAD -> OFF_ROAD_WHEEL;
            case SNOW -> SNOW_WHEEL;
            case ALL_TERRAIN -> ALL_TERRAIN_WHEEL;
            case PLASTIC -> PLASTIC_WHEEL;
        };
    }

    /** Motor turu + kademesine karsilik gelen esya; tur NONE ise null. */
    public static Item engineItem(EngineType type, EngineTier tier) {
        return switch (type) {
            case SMALL_MOTOR -> switch (tier) {
                case IRON -> IRON_SMALL_ENGINE;
                case GOLD -> GOLD_SMALL_ENGINE;
                case DIAMOND -> DIAMOND_SMALL_ENGINE;
                case NETHERITE -> NETHERITE_SMALL_ENGINE;
            };
            case LARGE_MOTOR -> switch (tier) {
                case IRON -> IRON_LARGE_ENGINE;
                case GOLD -> GOLD_LARGE_ENGINE;
                case DIAMOND -> DIAMOND_LARGE_ENGINE;
                case NETHERITE -> NETHERITE_LARGE_ENGINE;
            };
            case ELECTRIC_MOTOR -> switch (tier) {
                case IRON -> IRON_ELECTRIC_ENGINE;
                case GOLD -> GOLD_ELECTRIC_ENGINE;
                case DIAMOND -> DIAMOND_ELECTRIC_ENGINE;
                case NETHERITE -> NETHERITE_ELECTRIC_ENGINE;
            };
            case NONE -> null;
        };
    }

    private static <T extends Item> T register(String name, Function<Item.Properties, T> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, VehicleMod.id(name));
        T item = factory.apply(properties.setId(key));
        Registry.register(BuiltInRegistries.ITEM, key, item);
        return item;
    }

    /** Sinif yuklemesini tetikler. */
    public static void init() {}
}
