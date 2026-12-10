package com.mrcrayfish.vehicle.book;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.common.WorkstationRecipes;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * ADIM 49: iki kitap (mod rehberi + uretim tarifleri), 9 dilde. Is tezgahi ilk kez yere konunca (oyuncu basina bir kez)
 * ya da /vehiclebook [dil] komutuyla verilir (komut hile gerektirmez). Metinler data/vehicle/books/ icindeki dosyalardan okunur.
 * Tarif kitabi sayfalari gercek tarif dosyalarindan uretilir; esya adlari oyuncunun OYUN dilinde, basliklar secilen dilde.
 */
public final class GuideBooks {
    private GuideBooks() {}

    /** Dil kodu -> dil adi (kendi dilinde). Sira chat listesindeki siradir. */
    public static final Map<String, String> LANGS = new LinkedHashMap<>();

    static {
        LANGS.put("en", "English");
        LANGS.put("tr", "Türkçe");
        LANGS.put("de", "Deutsch");
        LANGS.put("fr", "Français");
        LANGS.put("es", "Español");
        LANGS.put("ru", "Русский");
        LANGS.put("pt", "Português");
        LANGS.put("hi", "हिन्दी");
        LANGS.put("az", "Azərbaycanca");
    }

    /** Oyuncu etiketi: tezgah ilk koyulunca kitaplar bir kez verilir. */
    public static final String GIVEN_TAG = "vehicle_books_given";

    private static final String[] CRAFT_FILES = {
            "wrench", "hammer", "jack", "key", "workstation", "fuel_cap", "spray_can", "color_spray_can", "refill_spray_can",
            "jerry_can", "industrial_jerry_can", "fuel_drum", "industrial_fuel_drum", "gas_pump", "fluid_extractor", "fluid_mixer",
            "fluid_pipe", "fluid_pump", "panel", "traffic_cone",
            "iron_small_engine", "gold_small_engine", "diamond_small_engine", "netherite_small_engine_smithing",
            "iron_large_engine", "gold_large_engine", "diamond_large_engine", "netherite_large_engine_smithing",
            "iron_electric_engine", "gold_electric_engine", "diamond_electric_engine", "netherite_electric_engine_smithing",
            "wheel_standard", "wheel_sports", "wheel_racing", "wheel_off_road", "wheel_all_terrain", "wheel_snow", "wheel_plastic"};

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                dispatcher.register(Commands.literal("vehiclebook")
                        .executes(ctx -> run(ctx.getSource().getPlayerOrException(), "en"))
                        .then(Commands.argument("lang", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    for (String code : LANGS.keySet()) {
                                        builder.suggest(code);
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> run(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "lang"))))));
    }

    private static int run(ServerPlayer player, String lang) {
        lang = lang.toLowerCase(java.util.Locale.ROOT);
        if (!LANGS.containsKey(lang)) {
            player.sendSystemMessage(Component.literal("Unknown language: " + lang).withStyle(ChatFormatting.RED));
            player.sendSystemMessage(languageList());
            return 0;
        }
        give(player, lang); // ADIM 51d: dil listesi sadece is tezgahi ilk koyulunca gelir (kullanici istedi)
        // ADIM 51g: sohbete degil, hotbar ustundeki (action bar) satira kisa bilgi
        player.sendSystemMessage(Component.literal(switch (lang) {
            case "tr" -> "Vehicle Mod kitapları verildi.";
            case "de" -> "Vehicle-Mod-Bücher wurden gegeben.";
            case "fr" -> "Les livres du Vehicle Mod ont été donnés.";
            case "es" -> "Se entregaron los libros de Vehicle Mod.";
            case "ru" -> "Книги Vehicle Mod выданы.";
            case "pt" -> "Os livros do Vehicle Mod foram entregues.";
            case "hi" -> "Vehicle Mod की किताबें दे दी गईं।";
            case "az" -> "Vehicle Mod kitabları verildi.";
            default -> "Vehicle Mod books given.";
        }).withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    /** Iki kitabi ver; yer yoksa oyuncu atmis gibi yere dusur. */
    public static void give(ServerPlayer player, String lang) {
        for (ItemStack book : new ItemStack[]{guide(lang), recipes(lang)}) {
            if (!player.getInventory().add(book)) {
                player.spawnAtLocation(player.level(), book);
            }
        }
    }

    /** Chat yazisi: komut -> dil. Tiklayinca komut sohbet kutusuna yazilir. */
    public static Component languageList() {
        MutableComponent text = Component.literal("Vehicle Mod books. Other languages / get the books again:").withStyle(ChatFormatting.GOLD);
        for (Map.Entry<String, String> e : LANGS.entrySet()) {
            String command = "/vehiclebook " + e.getKey();
            text.append(Component.literal("\n"));
            text.append(Component.literal(command).withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA)
                    .withClickEvent(new ClickEvent.SuggestCommand(command))));
            text.append(Component.literal(" → " + e.getValue()).withStyle(ChatFormatting.WHITE));
        }
        return text;
    }

    // ---------------------------------------------------------------- okuma

    private static List<String> readLines(String file) {
        try {
            java.util.Optional<Path> path = FabricLoader.getInstance().getModContainer(VehicleMod.MOD_ID)
                    .flatMap(m -> m.findPath("data/" + VehicleMod.MOD_ID + "/books/" + file));
            if (path.isPresent()) {
                return Files.readAllLines(path.get(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            VehicleMod.LOGGER.error("Kitap dosyasi okunamadi: {}", file, e);
        }
        return null;
    }

    private static List<String> linesFor(String kind, String lang) {
        List<String> lines = readLines(kind + "_" + lang + ".txt");
        return lines != null ? lines : readLines(kind + "_en.txt") != null ? readLines(kind + "_en.txt") : new ArrayList<>();
    }

    /** "# " ile baslayan satir kalin baslik olur. */
    private static Component pageText(String text) {
        MutableComponent page = Component.empty();
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.startsWith("# ")) {
                page.append(Component.literal(line.substring(2)).withStyle(ChatFormatting.BOLD, ChatFormatting.DARK_BLUE));
            } else {
                page.append(Component.literal(line));
            }
            if (i < lines.length - 1) {
                page.append(Component.literal("\n"));
            }
        }
        return page;
    }

    private static ItemStack book(String title, List<Component> pages) {
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> list = new ArrayList<>();
        for (Component page : pages) {
            list.add(Filterable.passThrough(page));
        }
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), "Vehicle Mod", 0, list, true));
        // Alt yazilar (yazar, 'Original' vb.) gorunmesin
        stack.set(DataComponents.TOOLTIP_DISPLAY, new net.minecraft.world.item.component.TooltipDisplay(false,
                new java.util.LinkedHashSet<>(java.util.List.of(DataComponents.WRITTEN_BOOK_CONTENT))));
        return stack;
    }

    // ---------------------------------------------------------------- rehber

    public static ItemStack guide(String lang) {
        List<String> lines = linesFor("guide", lang);
        String title = lines.isEmpty() ? "Vehicle Mod Guide" : lines.get(0);
        List<Component> pages = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).equals("----")) {
                pages.add(pageText(current.toString().strip()));
                current.setLength(0);
            } else {
                current.append(lines.get(i)).append('\n');
            }
        }
        if (!current.toString().isBlank()) {
            pages.add(pageText(current.toString().strip()));
        }
        return book(title, pages);
    }

    // ---------------------------------------------------------------- tarifler

    private static Map<String, String> strings(String lang) {
        Map<String, String> map = new HashMap<>();
        for (String line : linesFor("recipes", lang)) {
            int eq = line.indexOf('=');
            if (eq > 0) {
                map.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim().replace("\\n", "\n"));
            }
        }
        return map;
    }

    public static ItemStack recipes(String lang) {
        Map<String, String> s = strings(lang);
        List<Component> pages = new ArrayList<>();
        pages.add(pageText("# " + s.getOrDefault("title", "Recipes") + "\n\n" + s.getOrDefault("intro", "")));

        // 1) Is tezgahi: arac malzemeleri
        for (WorkstationRecipes.Recipe recipe : WorkstationRecipes.all().values()) {
            MutableComponent page = Component.empty();
            Component name = BuiltInRegistries.ENTITY_TYPE.getValue(VehicleMod.id(recipe.vehicle())).getDescription();
            page.append(name.copy().withStyle(ChatFormatting.BOLD, ChatFormatting.DARK_BLUE));
            page.append(Component.literal("\n" + s.getOrDefault("workstation", "Workstation") + ":"));
            int lineCount = 0;
            for (WorkstationRecipes.Material m : recipe.materials()) {
                if (lineCount == 11) { // sayfaya sigmazsa yeni sayfa
                    pages.add(page);
                    page = Component.empty();
                    page.append(name.copy().withStyle(ChatFormatting.BOLD, ChatFormatting.DARK_BLUE));
                    lineCount = 0;
                }
                page.append(Component.literal("\n" + m.count() + "x ")).append(m.displayStack().getHoverName());
                lineCount++;
            }
            pages.add(page);
        }

        // 2) Uretim masasi / demirci masasi
        for (String file : CRAFT_FILES) {
            Component page = craftPage(file, s);
            if (page != null) {
                pages.add(page);
            }
        }
        pages.add(pageText("# " + s.getOrDefault("spray_title", "Spray Can") + "\n\n" + s.getOrDefault("spray", "")));
        return book(s.getOrDefault("title", "Recipes"), pages);
    }

    private static Component ingredientName(String id) {
        if (id.startsWith("#")) {
            return new WorkstationRecipes.Material(id, 1).displayStack().getHoverName();
        }
        Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
        return new ItemStack(item).getHoverName();
    }

    private static String ingredientId(JsonElement element) {
        if (element.isJsonPrimitive()) {
            return element.getAsString();
        }
        JsonObject o = element.getAsJsonObject();
        if (o.has("tag")) {
            return "#" + o.get("tag").getAsString();
        }
        return o.has("item") ? o.get("item").getAsString() : "minecraft:barrier";
    }

    private static Component craftPage(String file, Map<String, String> s) {
        try {
            java.util.Optional<Path> path = FabricLoader.getInstance().getModContainer(VehicleMod.MOD_ID)
                    .flatMap(m -> m.findPath("data/" + VehicleMod.MOD_ID + "/recipe/" + file + ".json"));
            if (path.isEmpty()) {
                return null;
            }
            JsonObject json;
            try (Reader reader = Files.newBufferedReader(path.get(), StandardCharsets.UTF_8)) {
                json = JsonParser.parseReader(reader).getAsJsonObject();
            }
            String type = json.get("type").getAsString();
            JsonObject result = json.has("result") ? json.getAsJsonObject("result") : null;
            Component resultName = result != null
                    ? new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(result.get("id").getAsString()))).getHoverName()
                    : Component.literal(file);
            int count = result != null && result.has("count") ? result.get("count").getAsInt() : 1;
            MutableComponent page = Component.empty();
            page.append((count > 1 ? Component.literal(count + "x ").append(resultName) : resultName.copy())
                    .withStyle(ChatFormatting.BOLD, ChatFormatting.DARK_BLUE));
            if (type.endsWith("crafting_shaped")) {
                page.append(Component.literal("\n" + s.getOrDefault("crafting", "Crafting table") + ":"));
                JsonArray pattern = json.getAsJsonArray("pattern");
                for (JsonElement row : pattern) {
                    page.append(Component.literal("\n  " + String.join(" ", row.getAsString().split(""))));
                }
                JsonObject key = json.getAsJsonObject("key");
                for (Map.Entry<String, JsonElement> e : key.entrySet()) {
                    page.append(Component.literal("\n" + e.getKey() + " = ")).append(ingredientName(ingredientId(e.getValue())));
                }
            } else if (type.endsWith("crafting_shapeless")) {
                page.append(Component.literal("\n" + s.getOrDefault("crafting", "Crafting table") + ":"));
                for (JsonElement e : json.getAsJsonArray("ingredients")) {
                    page.append(Component.literal("\n+ ")).append(ingredientName(ingredientId(e)));
                }
            } else if (type.endsWith("smithing_transform")) {
                page.append(Component.literal("\n" + s.getOrDefault("smithing", "Smithing table") + ":"));
                page.append(Component.literal("\n")).append(ingredientName(ingredientId(json.get("base"))));
                page.append(Component.literal("\n+ ")).append(ingredientName(ingredientId(json.get("addition"))));
                page.append(Component.literal("\n+ ")).append(ingredientName(ingredientId(json.get("template"))));
            } else {
                return null; // sprey tarifleri ayri sayfada aciklanir
            }
            return page;
        } catch (Exception e) {
            VehicleMod.LOGGER.error("Tarif sayfasi uretilemedi: {}", file, e);
            return null;
        }
    }
}
