package com.mrcrayfish.vehicle.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mrcrayfish.vehicle.VehicleMod;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Arac ayar dosyasi okuyucu. Orijinal 1.16.X VehicleProperties: assets/vehicle/vehicles/<arac>.json
 * (general, axles, position.body, wheels, seats). Hem sunucu (fizik, koltuk) hem istemci (cizim) ayni degerleri kullanir.
 * Dosyalar modun icinden (jar / kaynak klasoru) okunur; ilk istekte bir kez yuklenir.
 * Hiz, yakit kapasitesi, motor sesi perdesi gibi degerler orijinalde de JSON'da degil arac sinifindaydi.
 */
public final class VehicleProperties {
    /** Orijinal VehicleProperties.WHEEL_DIAMETER: standart tekerlek capi (1/16 blok). */
    public static final double WHEEL_DIAMETER = 8.0;

    private static final Map<String, VehicleProperties> CACHE = new ConcurrentHashMap<>();

    /** Bir koltuk: konum (1/16 blok, olceksiz, aracin yerel ekseni: +z = on). */
    public record Seat(double x, double y, double z, boolean driver, float yawOffset) {}

    /** Bir tekerlek: side "left"/"right", position "front"/"rear", offset (1/16 blok), olcek. */
    public record Wheel(boolean left, boolean front, double offsetX, double offsetY, double offsetZ,
                        float scaleX, float scaleY, float scaleZ, boolean particles, boolean autoScale) {}

    private final String name;
    private EngineType engineType = EngineType.NONE;
    private boolean canBeColored;
    private boolean canChangeWheels;
    private boolean hasAxles;
    private double axleOffset;      // axles.offsetToGround
    private double frontAxle;       // axles.lengthToFront
    private double rearAxle;        // axles.lengthToRear
    private double bodyScale = 1.0; // position.body.scale
    private double[] bodyTranslate = {0.0, 0.0, 0.0}; // position.body.translate (blok)
    private boolean hasEnginePosition;        // position.engine var mi (motor gorunumu icin)
    private double[] engineTranslate = {0.0, 0.0, 0.0}; // 1/16 blok
    private double[] engineRotation = {0.0, 0.0, 0.0};  // derece
    private double engineScale = 1.0;
    private boolean autoWheels;          // en az bir tekerlek autoScale (orijinal: tekerlek yuksekligi tum tekerleklerden hesaplanir)
    private double computedWheelOffset;   // autoWheels iken getWheelOffset
    private boolean hasFuelPort;              // position.fuelPort var mi (depo kapagi)
    private double[] fuelPortTranslate = {0.0, 0.0, 0.0}; // 1/16 blok
    private double[] fuelPortRotation = {0.0, 0.0, 0.0};  // derece
    private double fuelPortScale = 1.0;
    private boolean hasKeyPort;               // position.keyPort var mi (sandik olcegi icin; orijinal key port parcasi)
    private double[] keyPortTranslate = {0.0, 0.0, 0.0}; // 1/16 blok
    private double[] keyPortRotation = {0.0, 0.0, 0.0};  // derece
    private double keyPortScale = 1.0;
    private double[] heldOffset = {0.0, 0.0, 0.0}; // display.held (kriko)
    private double[] guiTranslate = {0.0, 0.0, 0.0}; // display.gui.translate (is tezgahi onizlemesi, blok)
    private double[] guiRotation = {0.0, 0.0, 0.0};  // display.gui.rotation (derece)
    private double guiScale = 1.0;                   // display.gui.scale (orijinal PartPosition.DEFAULT = 1)
    private double[] towBar = {0.0, 0.0, 0.0};       // position.towBar (1/16 blok): romork cekme noktasi (Tur 4)
    private double[] trailerOffset = {0.0, 0.0, 0.0}; // display.trailer (blok): aracin romorkta durdugu konum (Tur 4)
    private final List<Wheel> wheels = new ArrayList<>();
    private final List<Seat> seats = new ArrayList<>();

    private VehicleProperties(String name) {
        this.name = name;
    }

    /** Ornek: get("go_kart") -> assets/vehicle/vehicles/go_kart.json. Dosya yoksa/bozuksa hata verir (sessiz hatali arac olmasin). */
    public static VehicleProperties get(String name) {
        return CACHE.computeIfAbsent(name, VehicleProperties::load);
    }

    private static VehicleProperties load(String name) {
        String file = "assets/" + VehicleMod.MOD_ID + "/vehicles/" + name + ".json";
        ModContainer mod = FabricLoader.getInstance().getModContainer(VehicleMod.MOD_ID)
                .orElseThrow(() -> new IllegalStateException("Mod bulunamadi: " + VehicleMod.MOD_ID));
        Optional<Path> path = mod.findPath(file);
        if (path.isEmpty()) {
            throw new IllegalStateException("Arac ayar dosyasi bulunamadi: " + file);
        }
        try (Reader reader = Files.newBufferedReader(path.get(), StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            VehicleProperties props = new VehicleProperties(name);
            props.parse(root);
            VehicleMod.LOGGER.info("Arac ayarlari yuklendi: {} (aks {}/{}, govde {}, {} tekerlek, {} koltuk)", name,
                    props.frontAxle, props.rearAxle, props.bodyScale, props.wheels.size(), props.seats.size());
            return props;
        } catch (Exception e) {
            throw new IllegalStateException("Arac ayar dosyasi okunamadi: " + file, e);
        }
    }

    private void parse(JsonObject root) {
        JsonObject general = object(root, "general");
        if (general != null) {
            String engine = string(general, "engineType", "vehicle:none");
            String enginePath = engine.contains(":") ? engine.substring(engine.indexOf(':') + 1) : engine;
            for (EngineType type : EngineType.values()) {
                if (type.getId().getPath().equals(enginePath)) {
                    this.engineType = type;
                }
            }
            this.canBeColored = bool(general, "canBeColored", false);
            this.canChangeWheels = bool(general, "canChangeWheels", false);
        }

        JsonObject axles = object(root, "axles");
        if (axles != null) {
            this.hasAxles = true;
            this.axleOffset = number(axles, "offsetToGround", 0.0);
            this.frontAxle = number(axles, "lengthToFront", 0.0);
            this.rearAxle = number(axles, "lengthToRear", 0.0);
        }

        // Orijinal "display.held": aracin tutma/kriko noktasi (1/16 blok). Kriko yuksekligi ve yatay kaydirmasi bundan.
        JsonObject display = object(root, "display");
        if (display != null) {
            this.heldOffset = vec(display, "held", 0.0);
            this.trailerOffset = vec(display, "trailer", 0.0);
            JsonObject gui = object(display, "gui");
            if (gui != null) {
                this.guiTranslate = vec(gui, "translate", 0.0);
                this.guiRotation = vec(gui, "rotation", 0.0);
                this.guiScale = number(gui, "scale", 1.0);
            }
        }

        JsonObject position = object(root, "position");
        if (position != null) {
            JsonObject body = object(position, "body");
            if (body != null) {
                this.bodyScale = number(body, "scale", 1.0);
                this.bodyTranslate = vec(body, "translate", 0.0);
            }
            this.towBar = vec(position, "towBar", 0.0);
            JsonObject engine = object(position, "engine");
            if (engine != null) {
                this.hasEnginePosition = true;
                this.engineTranslate = vec(engine, "translate", 0.0);
                this.engineRotation = vec(engine, "rotation", 0.0);
                this.engineScale = number(engine, "scale", 1.0);
            }
            JsonObject fuelPort = object(position, "fuelPort");
            if (fuelPort != null) {
                this.hasFuelPort = true;
                this.fuelPortTranslate = vec(fuelPort, "translate", 0.0);
                this.fuelPortRotation = vec(fuelPort, "rotation", 0.0);
                this.fuelPortScale = number(fuelPort, "scale", 1.0);
            }
            JsonObject keyPort = object(position, "keyPort");
            if (keyPort != null) {
                this.hasKeyPort = true;
                this.keyPortTranslate = vec(keyPort, "translate", 0.0);
                this.keyPortRotation = vec(keyPort, "rotation", 0.0);
                this.keyPortScale = number(keyPort, "scale", 1.0);
            }
        }

        if (root.has("wheels") && root.get("wheels").isJsonArray()) {
            for (JsonElement e : root.getAsJsonArray("wheels")) {
                JsonObject w = e.getAsJsonObject();
                double[] offset = vec(w, "offset", 0.0);
                boolean auto = bool(w, "autoScale", false);
                // autoScale tekerlekte "scale" yoksa 0 (= otomatik hesapla), yoksa orijinaldeki gibi 1
                double[] scale = vec(w, "scale", auto ? 0.0 : 1.0);
                this.wheels.add(new Wheel(
                        !"right".equals(string(w, "side", "none").toLowerCase(Locale.ROOT)),
                        "front".equals(string(w, "position", "none").toLowerCase(Locale.ROOT)),
                        offset[0], offset[1], offset[2],
                        (float) scale[0], (float) scale[1], (float) scale[2],
                        bool(w, "particles", false), auto));
            }
            this.resolveAutoScale();
        }

        if (root.has("seats") && root.get("seats").isJsonArray()) {
            for (JsonElement e : root.getAsJsonArray("seats")) {
                JsonObject s = e.getAsJsonObject();
                double[] pos = vec(s, "position", 0.0);
                this.seats.add(new Seat(pos[0], pos[1], pos[2], bool(s, "driver", false),
                        (float) number(s, "yawOffset", 0.0)));
            }
        }
    }

    // ---------------------------------------------------------------- degerler

    public String getName() { return this.name; }
    public EngineType getEngineType() { return this.engineType; }
    public boolean canBeColored() { return this.canBeColored; }
    public boolean canChangeWheels() { return this.canChangeWheels; }
    public boolean hasAxles() { return this.hasAxles; }
    public double getAxleOffset() { return this.axleOffset; }
    public double getFrontAxle() { return this.frontAxle; }
    public double getRearAxle() { return this.rearAxle; }
    public double getBodyScale() { return this.bodyScale; }
    /** Govde konumu (x, y, z; blok). Su araclari cizicisi kullanir. */
    public double getBodyZ() { return this.bodyTranslate[2]; }
    public double[] getBodyTranslate() { return this.bodyTranslate; }
    /** Motor gorunum konumu (position.engine). */
    public boolean hasEnginePosition() { return this.hasEnginePosition; }
    public double[] getEngineTranslate() { return this.engineTranslate; }
    public double[] getEngineRotation() { return this.engineRotation; }
    public double getEngineScale() { return this.engineScale; }
    /** Depo kapagi konumu (position.fuelPort): translate (1/16 blok), rotation (derece), scale. */
    public boolean hasFuelPort() { return this.hasFuelPort; }
    public double[] getFuelPortTranslate() { return this.fuelPortTranslate; }
    public double[] getFuelPortRotation() { return this.fuelPortRotation; }
    public double getFuelPortScale() { return this.fuelPortScale; }
    /** Anahtar deligi konumu (position.keyPort): translate (1/16 blok), rotation (derece), scale. */
    public boolean hasKeyPort() { return this.hasKeyPort; }
    public double[] getKeyPortTranslate() { return this.keyPortTranslate; }
    public double[] getKeyPortRotation() { return this.keyPortRotation; }
    public double getKeyPortScale() { return this.keyPortScale; }
    /** position.towBar (1/16 blok) ve display.trailer (blok); orijinal getTowBarPosition / getTrailerOffset. */
    public double[] getTowBar() { return this.towBar; }
    public double[] getTrailerOffset() { return this.trailerOffset; }
    /** display.held {x, y, z} (1/16 blok). */
    public double[] getHeldOffset() { return this.heldOffset; }
    /** display.gui (is tezgahi 3B onizlemesi): translate (blok), rotation (derece), scale. */
    public double[] getGuiTranslate() { return this.guiTranslate; }
    public double[] getGuiRotation() { return this.guiRotation; }
    public double getGuiScale() { return this.guiScale; }
    public List<Wheel> getWheels() { return this.wheels; }
    public List<Seat> getSeats() { return this.seats; }

    /** Ilk tekerlek (tekerleksiz aracta null). Kara araclarinda tum tekerlekler ayni yan uzaklik/olcekte. */
    public Wheel getFirstWheel() {
        return this.wheels.isEmpty() ? null : this.wheels.get(0);
    }

    /** Tekerlek olcegi (Y). Tekerlek yoksa 1. */
    public float getWheelScale() {
        Wheel w = this.getFirstWheel();
        return w != null ? w.scaleY() : 1.0F;
    }

    /** Tekerlek yan uzakligi (1/16 blok, olceksiz). */
    public double getWheelSide() {
        Wheel w = this.getFirstWheel();
        return w != null ? w.offsetX() : 0.0;
    }

    /** On / arka tekerleklerin z konumu (1/16 blok). Tekerlek yoksa aks degeri. */
    public double getWheelZ(boolean front) {
        for (Wheel w : this.wheels) {
            if (w.front() == front) {
                return w.offsetZ();
            }
        }
        return front ? this.frontAxle : this.rearAxle;
    }

    /**
     * Orijinal VehicleProperties#getWheelOffset: tekerlek yaricapi kadar yukseklik (1/16 blok) = 8 * olcek / 2.
     * Govde ve koltuklar bu kadar yukari kalkar.
     */
    public double getWheelOffset() {
        if (this.autoWheels) {
            return this.computedWheelOffset;
        }
        // Orijinal calculateWheelOffset: tum tekerleklerin en alcak oturma noktasinin en buyugu (moped, mini bike: on/arka farkli)
        double best = 0.0;
        boolean first = true;
        for (Wheel w : this.wheels) {
            double lowest = WHEEL_DIAMETER * w.scaleY() / 2.0 - w.offsetY();
            if (first || lowest > best) {
                best = lowest;
                first = false;
            }
        }
        return best;
    }

    /**
     * Orijinal VehicleProperties.Builder#calculateWheelOffset + generateScaledWheels: autoScale tekerlek varsa govde yuksekligi
     * (wheelOffset) autoScale OLMAYAN tekerleklerin en alcak oturma noktasindan bulunur; autoScale tekerlek zemine degecek boyda olceklenir
     * (olcegi 0 olan eksenler icin). Hic autoScale tekerlek yoksa eski hesap (ilk tekerlek) aynen kalir.
     */
    private void resolveAutoScale() {
        boolean any = false;
        for (Wheel w : this.wheels) {
            any |= w.autoScale();
        }
        if (!any) {
            return;
        }
        double offset = 0.0;
        boolean first = true;
        for (Wheel w : this.wheels) {
            if (!w.autoScale()) {
                double lowest = WHEEL_DIAMETER * w.scaleY() / 2.0 - w.offsetY();
                if (first || lowest > offset) {
                    offset = lowest;
                    first = false;
                }
            }
        }
        this.autoWheels = true;
        this.computedWheelOffset = offset;
        for (int i = 0; i < this.wheels.size(); i++) {
            Wheel w = this.wheels.get(i);
            if (w.autoScale()) {
                double s = ((offset + w.offsetY()) * 2.0) / WHEEL_DIAMETER;
                this.wheels.set(i, new Wheel(w.left(), w.front(), w.offsetX(), w.offsetY(), w.offsetZ(),
                        w.scaleX() != 0.0F ? w.scaleX() : (float) s,
                        w.scaleY() != 0.0F ? w.scaleY() : (float) s,
                        w.scaleZ() != 0.0F ? w.scaleZ() : (float) s, w.particles(), true));
            }
        }
    }

    /** On (true) veya arka tekerlek (ilk eslesen); yoksa ilk tekerlek, tekerlek yoksa null. */
    public Wheel getAxleWheel(boolean front) {
        for (Wheel w : this.wheels) {
            if (w.front() == front) {
                return w;
            }
        }
        return this.getFirstWheel();
    }

    // ---------------------------------------------------------------- JSON yardimcilari

    private static JsonObject object(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : null;
    }

    private static String string(JsonObject o, String key, String def) {
        return o.has(key) ? o.get(key).getAsString() : def;
    }

    private static boolean bool(JsonObject o, String key, boolean def) {
        return o.has(key) ? o.get(key).getAsBoolean() : def;
    }

    private static double number(JsonObject o, String key, double def) {
        return o.has(key) ? o.get(key).getAsDouble() : def;
    }

    private static double[] vec(JsonObject o, String key, double def) {
        double[] v = {def, def, def};
        if (o.has(key) && o.get(key).isJsonArray()) {
            JsonArray a = o.getAsJsonArray(key);
            for (int i = 0; i < 3 && i < a.size(); i++) {
                v[i] = a.get(i).getAsDouble();
            }
        }
        return v;
    }
}

