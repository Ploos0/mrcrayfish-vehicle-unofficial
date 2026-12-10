package com.mrcrayfish.vehicle.common;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mrcrayfish.vehicle.VehicleMod;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Is tezgahi (workstation) tarifleri (Tur 3). Orijinal: WorkstationRecipe ("vehicle:workstation" tarif turu).
 * Ozel tarif turu kaydetmek yerine ayni JSON dosyalari mod icinden okunur: data/vehicle/workstation/<arac>.json
 * ({"vehicle": "vehicle:go_kart", "materials": [{"ingredient": "#c:ingots/iron" veya esya, "count": 48}, ...]}).
 * Malzemeler OYUNCUNUN ENVANTERINDEN alinir (orijinal WorkstationRecipe#hasMaterials / consumeMaterials).
 */
public final class WorkstationRecipes {
    private WorkstationRecipes() {}

    /** Siralama orijinal yaratici sekme / tezgah sirasina yakin. */
    public static final List<String> VEHICLES = List.of(
            "go_kart", "atv", "dune_buggy", "golf_cart", "off_roader", "smart_car", "bumper_car", "lawn_mower",
            "tractor", "shopping_cart", "mini_bus", "moped", "mini_bike", "dirt_bike", "aluminum_boat", "speed_boat", "jet_ski", "sports_plane",
            "vehicle_trailer", "storage_trailer", "fluid_trailer", "seeder", "fertilizer");

    /** Tek malzeme: etiket (#c:ingots/iron) ya da esya, adet. */
    public record Material(String ingredient, int count) {
        public boolean isTag() {
            return this.ingredient.startsWith("#");
        }

        public boolean matches(ItemStack stack) {
            if (stack.isEmpty()) {
                return false;
            }
            if (this.isTag()) {
                TagKey<Item> tag = TagKey.create(Registries.ITEM, Identifier.parse(this.ingredient.substring(1)));
                return stack.is(tag);
            }
            return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(Identifier.parse(this.ingredient));
        }

        /**
         * Orijinal MaterialItem#displayStacks: malzemeyi saglayan TUM esyalar (etiketse etiketteki hepsi), adet = gereken adet.
         * Ekran bunlari saniyede bir sirayla gosterir.
         */
        public java.util.List<ItemStack> displayStacks() {
            java.util.List<ItemStack> list = new ArrayList<>();
            if (this.isTag()) {
                TagKey<Item> tag = TagKey.create(Registries.ITEM, Identifier.parse(this.ingredient.substring(1)));
                for (Item item : BuiltInRegistries.ITEM) {
                    if (item.builtInRegistryHolder().is(tag)) {
                        list.add(new ItemStack(item, this.count));
                    }
                }
            }
            if (list.isEmpty()) {
                list.add(this.displayStack());
            }
            return list;
        }

        /** Ekranda gosterilecek ornek esya. */
        public ItemStack displayStack() {
            if (this.isTag()) {
                TagKey<Item> tag = TagKey.create(Registries.ITEM, Identifier.parse(this.ingredient.substring(1)));
                for (Item item : BuiltInRegistries.ITEM) {
                    if (item.builtInRegistryHolder().is(tag)) {
                        return new ItemStack(item, this.count);
                    }
                }
                // etiket bos ise (istemci etiketleri yuklenmeden) bilinen yedekler
                String path = this.ingredient.substring(1);
                Item fallback = path.contains("iron") ? net.minecraft.world.item.Items.IRON_INGOT
                        : path.contains("gold") ? net.minecraft.world.item.Items.GOLD_INGOT
                        : path.contains("glass") ? net.minecraft.world.item.Items.GLASS_PANE
                        : net.minecraft.world.item.Items.BARRIER;
                return new ItemStack(fallback, this.count);
            }
            return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(this.ingredient)), this.count);
        }

        /** Oyuncunun envanterindeki uygun esya sayisi. */
        public int countIn(Inventory inventory) {
            int total = 0;
            for (int i = 0; i < 36; i++) { // orijinal: sadece ana envanter (36 yuva)
                ItemStack stack = inventory.getItem(i);
                if (this.matches(stack)) {
                    total += stack.getCount();
                }
            }
            return total;
        }
    }

    public record Recipe(String vehicle, List<Material> materials) {
        public Optional<EntityType<?>> entityType() {
            return BuiltInRegistries.ENTITY_TYPE.getOptional(VehicleMod.id(this.vehicle));
        }

        public boolean hasMaterials(Player player) {
            for (Material m : this.materials) {
                if (m.countIn(player.getInventory()) < m.count()) {
                    return false;
                }
            }
            return true;
        }

        /** Orijinal consumeMaterials: her malzemeden gereken kadar envanterden silinir. */
        public void consumeMaterials(Player player) {
            Inventory inventory = player.getInventory();
            for (Material m : this.materials) {
                int left = m.count();
                for (int i = 0; i < 36 && left > 0; i++) { // orijinal: sadece ana envanter
                    ItemStack stack = inventory.getItem(i);
                    if (m.matches(stack)) {
                        int take = Math.min(left, stack.getCount());
                        stack.shrink(take);
                        left -= take;
                    }
                }
            }
            inventory.setChanged();
        }
    }

    private static Map<String, Recipe> recipes;

    public static synchronized Map<String, Recipe> all() {
        if (recipes == null) {
            Map<String, Recipe> map = new LinkedHashMap<>();
            for (String name : VEHICLES) {
                // Orijinal Config.disabledVehicles: listedeki araclar tezgahta uretilemez
                if (VehicleMod.MOD_ID != null && com.mrcrayfish.vehicle.VehicleConfig.DISABLED_VEHICLES.contains(VehicleMod.MOD_ID + ":" + name)) {
                    continue;
                }
                Recipe recipe = load(name);
                if (recipe != null) {
                    map.put(name, recipe);
                }
            }
            recipes = Collections.unmodifiableMap(map);
            VehicleMod.LOGGER.info("Is tezgahi tarifleri yuklendi: {} arac", map.size());
        }
        return recipes;
    }

    public static Recipe get(String vehicle) {
        return all().get(vehicle);
    }

    private static Recipe load(String name) {
        String file = "data/" + VehicleMod.MOD_ID + "/workstation/" + name + ".json";
        try {
            Optional<Path> path = FabricLoader.getInstance().getModContainer(VehicleMod.MOD_ID).flatMap(m -> m.findPath(file));
            if (path.isEmpty()) {
                VehicleMod.LOGGER.error("Is tezgahi tarifi bulunamadi: {}", file);
                return null;
            }
            try (Reader reader = Files.newBufferedReader(path.get(), StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                List<Material> materials = new ArrayList<>();
                JsonArray array = json.getAsJsonArray("materials");
                for (JsonElement element : array) {
                    JsonObject o = element.getAsJsonObject();
                    materials.add(new Material(o.get("ingredient").getAsString(), o.has("count") ? o.get("count").getAsInt() : 1));
                }
                return new Recipe(name, List.copyOf(materials));
            }
        } catch (Exception e) {
            VehicleMod.LOGGER.error("Is tezgahi tarifi okunamadi: {}", file, e);
            return null;
        }
    }
}
