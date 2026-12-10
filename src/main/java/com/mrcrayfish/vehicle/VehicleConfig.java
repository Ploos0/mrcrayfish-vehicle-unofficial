package com.mrcrayfish.vehicle;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Ayar dosyasi (orijinal Config sinifinin karsiligi): oyun klasorunde config/vehicle.properties.
 * Dosya yoksa aciklamalariyla birlikte kendiliginden olusturulur. Degerler oyun ACILIRKEN okunur (degistirince oyunu yeniden ac).
 * Gecersiz ya da aralik disi deger varsayilana doner (log'a uyari yazilir). Ayni dosya hem istemci hem sunucu tarafinda okunur.
 */
public final class VehicleConfig {
    private static final Map<String, String> VALUES = new HashMap<>();
    private static final StringBuilder FILE_TEXT = new StringBuilder();

    // --- Sunucu ayarlari (orijinal Config.Server) ---
    public static final double FUEL_CONSUMPTION_FACTOR;
    public static final double TRAILER_DETACH_THRESHOLD;
    public static final double MAX_HOSE_DISTANCE;
    public static final int GAS_PUMP_CAPACITY;
    public static final int PUMP_TRANSFER_AMOUNT;
    public static final int EXTRACTOR_EXTRACT_TIME;
    public static final int EXTRACTOR_CAPACITY;
    public static final int MIXER_MIX_TIME;
    public static final int MIXER_INPUT_CAPACITY;
    public static final int MIXER_OUTPUT_CAPACITY;
    public static final int FUEL_DRUM_CAPACITY;
    public static final int INDUSTRIAL_FUEL_DRUM_CAPACITY;
    public static final int JERRY_CAN_CAPACITY;
    public static final int INDUSTRIAL_JERRY_CAN_CAPACITY;
    public static final int JERRY_CAN_FILL_RATE;
    public static final int SPRAY_CAN_CAPACITY;

    // --- Istemci ayarlari (orijinal Config.Client) ---
    public static final int HOSE_SEGMENTS;
    public static final boolean FUEL_ENABLED;
    public static final boolean VEHICLE_DAMAGE;
    public static final boolean PICK_UP_VEHICLES;
    public static final java.util.List<String> DISABLED_VEHICLES;
    public static final int TRAILER_INVENTORY_SYNC_COOLDOWN;
    public static final boolean ROTATE_CAMERA_WITH_VEHICLE;
    public static final boolean WORKSTATION_ANIMATION;
    public static final boolean ENABLED_SPEEDOMETER;

    static {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("vehicle.properties");
        if (Files.exists(file)) {
            try {
                List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                for (String line : lines) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#") || !trimmed.contains("=")) {
                        continue;
                    }
                    int index = trimmed.indexOf('=');
                    VALUES.put(trimmed.substring(0, index).trim(), trimmed.substring(index + 1).trim());
                }
            } catch (IOException e) {
                VehicleMod.LOGGER.warn("Ayar dosyasi okunamadi, varsayilanlar kullaniliyor: {}", e.toString());
            }
        }

        FILE_TEXT.append("# Vehicle Mod ayarlari. Degeri degistirip kaydet, sonra oyunu YENIDEN AC.\n");
        FILE_TEXT.append("# Gecersiz ya da aralik disi deger yazarsan varsayilan deger kullanilir.\n");
        FILE_TEXT.append("# Sivi miktarlari milibucket (mB) cinsindendir: 1000 mB = 1 kova.\n\n");

        section("GENEL");
        FUEL_CONSUMPTION_FACTOR = real("fuelConsumptionModifier", 1.0, 0.0, 1000.0,
                "Araclarin yakit tuketimi bu sayiyla carpilir (1.0 = normal, 0.5 = yari yakit, 0 = yakit harcamaz).");

        FUEL_ENABLED = bool("fuelEnabled", true,
                "Kapatirsan araclar yakit istemez (yakit hic harcanmaz, yakit gostergesi ve depo kapagi calismaz).");
        VEHICLE_DAMAGE = bool("vehicleDamage", true,
                "Kapatirsan araclar hasar almaz (carpma, dusme ve vurma hasari olmaz).");
        PICK_UP_VEHICLES = bool("pickUpVehicles", true,
                "Kapatirsan oyuncular Shift + sag tikla araci kucagina alamaz.");
        DISABLED_VEHICLES = stringList("disabledVehicles",
                "Is tezgahinda uretilmesi yasaklanan araclarin listesi, virgulle ayir. Ornek: vehicle:go_kart,vehicle:atv");

        section("ROMORK");
        TRAILER_DETACH_THRESHOLD = real("trailerDetachThreshold", 6.0, 1.0, 10.0,
                "Romork, arac bu mesafeden daha fazla uzaklasirsa kopar (blok cinsinden).");

        TRAILER_INVENTORY_SYNC_COOLDOWN = integer("trailerInventorySyncCooldown", 20, 1, Integer.MAX_VALUE,
                "Romork icindeki esyalarin ekrana kac tick'te bir gonderilecegi (20 tick = 1 saniye).");

        section("BENZIN POMPASI");
        MAX_HOSE_DISTANCE = real("maxHoseDistance", 10.0, 1.0, 100.0,
                "Benzin pompasinin hortumunun kopmadan uzanabilecegi en fazla mesafe (blok cinsinden).");
        GAS_PUMP_CAPACITY = integer("gasPumpCapacity", 50000, 1, Integer.MAX_VALUE,
                "Benzin pompasi deposunun kapasitesi (mB).");

        section("SIVI POMPASI");
        PUMP_TRANSFER_AMOUNT = integer("pumpTransferAmount", 50, 1, Integer.MAX_VALUE,
                "Sivi pompasinin her tick (saniyenin 1/20'si) tasidigi sivi miktari (mB).");

        section("SIVI CIKARICI (Fluid Extractor)");
        EXTRACTOR_EXTRACT_TIME = integer("extractorExtractTime", 600, 1, Integer.MAX_VALUE,
                "Esyadan sivi cikarmanin suresi (tick; 20 tick = 1 saniye).");
        EXTRACTOR_CAPACITY = integer("extractorCapacity", 5000, 1, Integer.MAX_VALUE,
                "Sivi cikaricinin depo kapasitesi (mB).");

        section("SIVI KARISTIRICI (Fluid Mixer)");
        MIXER_MIX_TIME = integer("mixerMixTime", 100, 1, Integer.MAX_VALUE,
                "Sivilari karistirma suresi (tick; 20 tick = 1 saniye).");
        MIXER_INPUT_CAPACITY = integer("mixerInputCapacity", 5000, 1, Integer.MAX_VALUE,
                "Karistiricinin giris depolarinin (Blaze Juice, Ender Sap) kapasitesi (mB).");
        MIXER_OUTPUT_CAPACITY = integer("mixerOutputCapacity", 10000, 1, Integer.MAX_VALUE,
                "Karistiricinin cikis deposunun (Fuelium) kapasitesi (mB).");

        section("YAKIT VARILI");
        FUEL_DRUM_CAPACITY = integer("fuelDrumCapacity", 40000, 1, Integer.MAX_VALUE,
                "Yakit varilinin kapasitesi (mB).");
        INDUSTRIAL_FUEL_DRUM_CAPACITY = integer("industrialFuelDrumCapacity", 75000, 1, Integer.MAX_VALUE,
                "Endustriyel yakit varilinin kapasitesi (mB).");

        section("BIDON");
        JERRY_CAN_CAPACITY = integer("jerryCanCapacity", 5000, 1, Integer.MAX_VALUE,
                "Bidonun kapasitesi (mB).");
        INDUSTRIAL_JERRY_CAN_CAPACITY = integer("industrialJerryCanCapacity", 15000, 1, Integer.MAX_VALUE,
                "Endustriyel bidonun kapasitesi (mB).");
        JERRY_CAN_FILL_RATE = integer("fillRate", 500, 1, Integer.MAX_VALUE,
                "Bidon doldurulurken ya da bosaltilirken her tick tasinan sivi miktari (mB).");

        section("SPREY BOYA");
        SPRAY_CAN_CAPACITY = integer("sprayCanCapacity", 20, 1, Integer.MAX_VALUE,
                "Sprey boya bosalmadan once kac kez sikilabilir.");

        section("ISTEMCI (sadece gorunum)");
        HOSE_SEGMENTS = integer("hoseSegments", 10, 1, 100,
                "Benzin pompasi hortumunun cizimindeki parca sayisi. Dusuk deger daha hizli, yuksek deger daha puruzsuz gorunur.");

        ROTATE_CAMERA_WITH_VEHICLE = bool("rotateCameraWithVehicle", true,
                "Arac donerken kamera da kendiliginden doner.");
        WORKSTATION_ANIMATION = bool("workstationAnimation", true,
                "Is tezgahinda arac degistirirken gecis animasyonu gosterir.");
        ENABLED_SPEEDOMETER = bool("enabledSpeedometer", true,
                "Arac surerken sol ustte hizi (BPS = saniyede blok) gosterir.");

        if (!Files.exists(file)) {
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, FILE_TEXT.toString(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                VehicleMod.LOGGER.warn("Ayar dosyasi yazilamadi: {}", e.toString());
            }
        }
    }

    private VehicleConfig() {}

    private static void section(String name) {
        FILE_TEXT.append("\n# ===== ").append(name).append(" =====\n");
    }

    private static java.util.List<String> stringList(String key, String comment) {
        FILE_TEXT.append("# ").append(comment).append(" (varsayilan bos)\n").append(key).append("=\n\n");
        String raw = VALUES.get(key);
        java.util.List<String> out = new java.util.ArrayList<>();
        if (raw != null) {
            for (String part : raw.split(",")) {
                if (!part.trim().isEmpty()) {
                    out.add(part.trim());
                }
            }
        }
        return java.util.List.copyOf(out);
    }

    private static boolean bool(String key, boolean def, String comment) {
        FILE_TEXT.append("# ").append(comment).append(" (true / false, varsayilan ").append(def).append(")\n").append(key).append('=').append(def).append("\n\n");
        String raw = VALUES.get(key);
        if (raw == null) {
            return def;
        }
        if (raw.equalsIgnoreCase("true")) {
            return true;
        }
        if (raw.equalsIgnoreCase("false")) {
            return false;
        }
        VehicleMod.LOGGER.warn("Ayar '{}' gecersiz ({}), varsayilan {} kullaniliyor", key, raw, def);
        return def;
    }

    private static int integer(String key, int def, int min, int max, String comment) {
        FILE_TEXT.append("# ").append(comment).append(" (varsayilan ").append(def).append(")\n").append(key).append('=').append(def).append("\n\n");
        String raw = VALUES.get(key);
        if (raw == null) {
            return def;
        }
        try {
            long value = Long.parseLong(raw);
            if (value >= min && value <= max) {
                return (int) value;
            }
        } catch (NumberFormatException ignored) {
        }
        VehicleMod.LOGGER.warn("Ayar '{}' gecersiz ({}), varsayilan {} kullaniliyor", key, raw, def);
        return def;
    }

    private static double real(String key, double def, double min, double max, String comment) {
        FILE_TEXT.append("# ").append(comment).append(" (varsayilan ").append(def).append(")\n").append(key).append('=').append(def).append("\n\n");
        String raw = VALUES.get(key);
        if (raw == null) {
            return def;
        }
        try {
            double value = Double.parseDouble(raw.replace(',', '.'));
            if (value >= min && value <= max) {
                return value;
            }
        } catch (NumberFormatException ignored) {
        }
        VehicleMod.LOGGER.warn("Ayar '{}' gecersiz ({}), varsayilan {} kullaniliyor", key, raw, def);
        return def;
    }
}