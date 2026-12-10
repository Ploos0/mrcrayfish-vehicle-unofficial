package com.mrcrayfish.vehicle.fluid;

import com.mrcrayfish.vehicle.VehicleMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;

/**
 * Tur 3: sivilar (orijinal ModFluids): Fuelium (yakit), Blaze Juice, Ender Sap. Her biri: kaynak + akan sivi, sivi blogu, kova.
 * Araclarin yakiti sadece FUELIUM'dur (orijinal Config validFuels).
 */
public final class ModFluids {
    private ModFluids() {}

    /** Bir sivinin tum parcalari. */
    public static final class Set {
        public final String name;
        public FlowingFluid still;
        public FlowingFluid flowing;
        public Block block;
        public Item bucket;

        Set(String name) {
            this.name = name;
        }
    }

    public static final Set FUELIUM = create("fuelium");
    public static final Set BLAZE_JUICE = create("blaze_juice");
    public static final Set ENDER_SAP = create("ender_sap");

    private static Set create(String name) {
        Set set = new Set(name);
        set.still = Registry.register(BuiltInRegistries.FLUID, VehicleMod.id(name),
                new VehicleFluid.Source(() -> set.still, () -> set.flowing, () -> set.bucket, () -> set.block));
        set.flowing = Registry.register(BuiltInRegistries.FLUID, VehicleMod.id("flowing_" + name),
                new VehicleFluid.Flowing(() -> set.still, () -> set.flowing, () -> set.bucket, () -> set.block));
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, VehicleMod.id(name));
        set.block = Registry.register(BuiltInRegistries.BLOCK, blockKey,
                new VehicleFluid.Liquid(set.still, BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).setId(blockKey)));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, VehicleMod.id(name + "_bucket"));
        set.bucket = Registry.register(BuiltInRegistries.ITEM, itemKey,
                new BucketItem(set.still, new Item.Properties().setId(itemKey).stacksTo(1)));
        return set;
    }

    /** Sivi kimligi (kayit adi, ornek "vehicle:fuelium") -> kaynak sivi; bilinmiyorsa null. */
    public static Fluid byName(String name) {
        for (Set set : new Set[]{FUELIUM, BLAZE_JUICE, ENDER_SAP}) {
            if (set.name.equals(name)) {
                return set.still;
            }
        }
        return null;
    }

    /** Kova esyasi -> sivi seti (degilse null). */
    public static Set fromBucket(Item item) {
        for (Set set : new Set[]{FUELIUM, BLAZE_JUICE, ENDER_SAP}) {
            if (set.bucket == item) {
                return set;
            }
        }
        return null;
    }

    public static Set byNameSet(String name) {
        for (Set set : new Set[]{FUELIUM, BLAZE_JUICE, ENDER_SAP}) {
            if (set.name.equals(name)) {
                return set;
            }
        }
        return null;
    }

    public static void init() {}
}
