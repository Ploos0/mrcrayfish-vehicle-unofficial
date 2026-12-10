package com.mrcrayfish.vehicle.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Depo kapagina nisan alma (orijinal EntityRayTracer): kapagin KAPALI modelinin ucgenleri, aracin govde donusum zinciriyle
 * dunyaya cevrilir ve oyuncunun bakis isini ile kesistirilir (Moller/Trumbore, cift tarafli, orijinal gibi).
 * Orijinaldeki gibi en yakin parca kazanir: govde modelinin ucgenleri kapagin onunde ise nisan kapaga degil govdeye gider.
 * Donusum zinciri (orijinal createBodyTransforms + createPartTransforms): govde (donus, konum, olcek, 0.5 + aks/tekerlek yuksekligi),
 * sonra kapak (konum/16, olcek, donus X-Y-Z), sonunda model noktasi (model/16 - 0.5).
 * FARK/KORUNAN: orijinal gibi motosikletin yatmasi, teknenin egilmesi gibi anlik hareketler isinda YOK; sadece govde ve kapak
 * ucgenleri var (tekerlek, gidon, motor ucgenleri yok).
 */
public final class FuelPortGeometry {
    private FuelPortGeometry() {}

    private static final Map<String, float[]> CACHE = new HashMap<>();

    /** Sonuc: kapagin vurulan noktasi ve gozden uzakligi. */
    public record Hit(double distance, Vec3 location) {}

    /** Model JSON'unu ucgenlere cevirir (her ucgen 9 sayi, model uzayi: model/16 - 0.5). Ilk istekte bir kez yuklenir. */
    private static float[] triangles(String modelName) {
        return trianglesFor("vehicle/" + modelName);
    }

    /**
     * Model yolu "models/" altindan, uzantisiz (ornek "vehicle/atv_body", "item/iron_small_engine"). "parent" (vehicle: ad alani) izlenir.
     * Sandik animasyonu olcegi (CrateGeometry) da kullanir.
     */
    public static float[] trianglesFor(String modelPath) {
        float[] cached = CACHE.get(modelPath);
        if (cached != null) {
            return cached;
        }
        List<Float> out = new ArrayList<>();
        try {
            String current = modelPath;
            for (int depth = 0; depth < 4 && current != null; depth++) {
                String file = "assets/" + VehicleMod.MOD_ID + "/models/" + current + ".json";
                Optional<Path> path = FabricLoader.getInstance().getModContainer(VehicleMod.MOD_ID).flatMap(m -> m.findPath(file));
                if (path.isEmpty()) {
                    VehicleMod.LOGGER.warn("Nisan/olcek modeli bulunamadi: {}", file);
                    break;
                }
                String parent = null;
                try (Reader reader = Files.newBufferedReader(path.get(), StandardCharsets.UTF_8)) {
                    JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                    if (root.has("elements")) {
                        for (JsonElement e : root.getAsJsonArray("elements")) {
                            addElement(e.getAsJsonObject(), out);
                        }
                        break;
                    }
                    if (root.has("parent")) {
                        String p = root.get("parent").getAsString();
                        parent = p.startsWith(VehicleMod.MOD_ID + ":") ? p.substring(VehicleMod.MOD_ID.length() + 1) : null;
                    }
                }
                current = parent;
            }
        } catch (Exception ex) {
            VehicleMod.LOGGER.warn("Nisan/olcek modeli okunamadi: {}", modelPath, ex);
        }
        String modelName = modelPath;
        float[] arr = new float[out.size()];
        for (int i = 0; i < arr.length; i++) {
            arr[i] = out.get(i);
        }
        CACHE.put(modelName, arr);
        return arr;
    }

    private static float[] arr3(JsonArray a) {
        return new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()};
    }

    /** Bir model elemani: var olan her yuz bir dortgen (iki ucgen). Eleman donusu (origin/axis/angle) uygulanir. */
    private static void addElement(JsonObject el, List<Float> out) {
        if (!el.has("from") || !el.has("to") || !el.has("faces")) {
            return;
        }
        float[] f = arr3(el.getAsJsonArray("from"));
        float[] t = arr3(el.getAsJsonArray("to"));
        float x0 = f[0], y0 = f[1], z0 = f[2], x1 = t[0], y1 = t[1], z1 = t[2];
        float[] origin = null;
        String axis = null;
        float angle = 0.0F;
        if (el.has("rotation") && el.get("rotation").isJsonObject()) {
            JsonObject r = el.getAsJsonObject("rotation");
            origin = arr3(r.getAsJsonArray("origin"));
            axis = r.get("axis").getAsString();
            angle = r.get("angle").getAsFloat();
        }
        JsonObject faces = el.getAsJsonObject("faces");
        for (String face : faces.keySet()) {
            float[][] q = switch (face) {
                case "up" -> new float[][]{{x0, y1, z0}, {x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}};
                case "down" -> new float[][]{{x0, y0, z1}, {x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}};
                case "north" -> new float[][]{{x1, y1, z0}, {x1, y0, z0}, {x0, y0, z0}, {x0, y1, z0}};
                case "south" -> new float[][]{{x0, y1, z1}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}};
                case "west" -> new float[][]{{x0, y1, z0}, {x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}};
                case "east" -> new float[][]{{x1, y1, z1}, {x1, y0, z1}, {x1, y0, z0}, {x1, y1, z0}};
                default -> null;
            };
            if (q == null) {
                continue;
            }
            for (float[] p : q) {
                if (axis != null) {
                    rotate(p, origin, axis, angle);
                }
                p[0] = p[0] / 16.0F - 0.5F;
                p[1] = p[1] / 16.0F - 0.5F;
                p[2] = p[2] / 16.0F - 0.5F;
            }
            addTri(out, q[0], q[1], q[2]);
            addTri(out, q[0], q[2], q[3]);
        }
    }

    private static void addTri(List<Float> out, float[] a, float[] b, float[] c) {
        for (float[] p : new float[][]{a, b, c}) {
            out.add(p[0]);
            out.add(p[1]);
            out.add(p[2]);
        }
    }

    /** Model eleman donusu: origin etrafinda eksen (x/y/z) uzerinde angle derece. */
    private static void rotate(float[] p, float[] o, String axis, float angleDeg) {
        double a = Math.toRadians(angleDeg);
        float c = (float) Math.cos(a);
        float s = (float) Math.sin(a);
        float x = p[0] - o[0], y = p[1] - o[1], z = p[2] - o[2];
        switch (axis) {
            case "x" -> {
                float ny = y * c - z * s;
                float nz = y * s + z * c;
                y = ny;
                z = nz;
            }
            case "y" -> {
                float nx = x * c + z * s;
                float nz = -x * s + z * c;
                x = nx;
                z = nz;
            }
            default -> {
                float nx = x * c - y * s;
                float ny = x * s + y * c;
                x = nx;
                y = ny;
            }
        }
        p[0] = x + o[0];
        p[1] = y + o[1];
        p[2] = z + o[2];
    }

    /** Depo girisinin dunya konumu (kapagin DIS YUZEYI) ve yuzeyin dis normali (birim vektor); tabanca ve hortum icin. */
    public record Frame(Vec3 position, Vec3 normal) {}

    private static final Map<String, float[]> OUTER = new HashMap<>();

    /** Kapali kapak modelinin dis yuzey merkezi (model uzayi): x/y = sinir kutusu ortasi, z = en dis yuzey (modelin +Z yuzu dis yuzdur). */
    public static float[] outerCenter(String closedModel) {
        float[] c = OUTER.get(closedModel);
        if (c != null) {
            return c;
        }
        float[] t = triangles(closedModel);
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        for (int i = 0; i + 2 < t.length; i += 3) {
            minX = Math.min(minX, t[i]);
            maxX = Math.max(maxX, t[i]);
            minY = Math.min(minY, t[i + 1]);
            maxY = Math.max(maxY, t[i + 1]);
            maxZ = Math.max(maxZ, t[i + 2]);
        }
        c = t.length == 0 ? new float[]{0.0F, 0.0F, 0.0F} : new float[]{(minX + maxX) * 0.5F, (minY + maxY) * 0.5F, maxZ};
        OUTER.put(closedModel, c);
        return c;
    }

    /** Depo girisi: kapagin gercek dis yuzeyinin ortasi + dis normali (kapak donusumuyle). */
    public static Frame portFrame(PoweredVehicleEntity vehicle, float partialTick) {
        VehicleProperties p = vehicle.getProperties();
        Vec3 origin = vehicle.getPosition(partialTick);
        if (p == null) {
            return new Frame(origin.add(0.0, 0.5, 0.0), new Vec3(0.0, 0.0, 1.0));
        }
        Matrix4f door = doorMatrix(bodyMatrix(vehicle, p, partialTick), p);
        float[] c = outerCenter("" + vehicle.getFuelPortType().closedItem);
        Vector3f v = new Vector3f(c[0], c[1], c[2]).mulPosition(door);
        Vector3f n = new Vector3f(0.0F, 0.0F, 1.0F).mulDirection(door).normalize();
        return new Frame(origin.add(v.x, v.y, v.z), new Vec3(n.x, n.y, n.z));
    }

    /** Depo girisinin dunya konumu (eski ad; yuzey merkezi). */
    public static Vec3 portPosition(PoweredVehicleEntity vehicle, float partialTick) {
        return portFrame(vehicle, partialTick).position();
    }

    /** Govde donusumu (aracin konumuna gore): donus, govde konumu, olcek, 0.5 + (aks + tekerlek) yuksekligi. */
    private static Matrix4f bodyMatrix(PoweredVehicleEntity vehicle, VehicleProperties p, float partialTick) {
        Matrix4f m = new Matrix4f();
        m.rotateY((float) Math.toRadians(-vehicle.getRenderYaw(partialTick)));
        double[] bt = p.getBodyTranslate();
        m.translate((float) bt[0], (float) bt[1], (float) bt[2]);
        float s = (float) p.getBodyScale();
        m.scale(s, s, s);
        m.translate(0.0F, 0.5F + (float) ((p.getAxleOffset() + p.getWheelOffset()) * 0.0625), 0.0F);
        return m;
    }

    /** Kapagin donusumu (orijinal createPartTransforms). */
    private static Matrix4f doorMatrix(Matrix4f body, VehicleProperties p) {
        double[] t = p.getFuelPortTranslate();
        double[] r = p.getFuelPortRotation();
        float s = (float) p.getFuelPortScale();
        Matrix4f m = new Matrix4f(body);
        m.translate((float) t[0] * 0.0625F, (float) t[1] * 0.0625F, (float) t[2] * 0.0625F);
        m.translate(0.0F, -0.5F, 0.0F);
        m.scale(s, s, s);
        m.translate(0.0F, 0.5F, 0.0F);
        m.rotateX((float) Math.toRadians(r[0]));
        m.rotateY((float) Math.toRadians(r[1]));
        m.rotateZ((float) Math.toRadians(r[2]));
        return m;
    }

    /** En yakin kesisim mesafesi (ray: eye + dir * t, 0 < t <= reach); yoksa +sonsuz. Ucgenler matrisle donusturulur. */
    private static double nearest(float[] tris, Matrix4f m, Vec3 eyeRel, Vec3 dir, double reach, Vec3[] hitOut) {
        double best = Double.MAX_VALUE;
        Vector3f a = new Vector3f(), b = new Vector3f(), c = new Vector3f();
        for (int i = 0; i + 8 < tris.length; i += 9) {
            a.set(tris[i], tris[i + 1], tris[i + 2]).mulPosition(m);
            b.set(tris[i + 3], tris[i + 4], tris[i + 5]).mulPosition(m);
            c.set(tris[i + 6], tris[i + 7], tris[i + 8]).mulPosition(m);
            double t = intersect(eyeRel, dir, a, b, c);
            if (t > 0.0 && t <= reach && t < best) {
                best = t;
                if (hitOut != null) {
                    hitOut[0] = eyeRel.add(dir.scale(t));
                }
            }
        }
        return best;
    }

    /** Moller/Trumbore, cift tarafli (orijinal gibi arka yuz elenmez). Kesisim yoksa -1. */
    private static double intersect(Vec3 o, Vec3 d, Vector3f v0, Vector3f v1, Vector3f v2) {
        double e1x = v1.x - v0.x, e1y = v1.y - v0.y, e1z = v1.z - v0.z;
        double e2x = v2.x - v0.x, e2y = v2.y - v0.y, e2z = v2.z - v0.z;
        double px = d.y * e2z - d.z * e2y, py = d.z * e2x - d.x * e2z, pz = d.x * e2y - d.y * e2x;
        double det = e1x * px + e1y * py + e1z * pz;
        if (det > -1.0E-9 && det < 1.0E-9) {
            return -1.0;
        }
        double inv = 1.0 / det;
        double tx = o.x - v0.x, ty = o.y - v0.y, tz = o.z - v0.z;
        double u = (tx * px + ty * py + tz * pz) * inv;
        if (u < 0.0 || u > 1.0) {
            return -1.0;
        }
        double qx = ty * e1z - tz * e1y, qy = tz * e1x - tx * e1z, qz = tx * e1y - ty * e1x;
        double v = (d.x * qx + d.y * qy + d.z * qz) * inv;
        if (v < 0.0 || u + v > 1.0) {
            return -1.0;
        }
        return (e2x * qx + e2y * qy + e2z * qz) * inv;
    }

    /**
     * Oyuncu bu aracin depo kapagina bakiyor mu. eye / dir (birim vektor) dunya uzayinda, reach blok.
     * Kapak, govdenin onunde (en yakin parca) olmali.
     */
    public static Hit trace(PoweredVehicleEntity vehicle, Vec3 eye, Vec3 dir, double reach, float partialTick) {
        VehicleProperties p = vehicle.getProperties();
        if (p == null || !vehicle.hasFuelPort()) {
            return null;
        }
        Vec3 origin = vehicle.getPosition(partialTick);
        Vec3 eyeRel = eye.subtract(origin);
        Matrix4f body = bodyMatrix(vehicle, p, partialTick);
        Matrix4f door = doorMatrix(body, p);
        Vec3[] hit = new Vec3[1];
        double tDoor = nearest(triangles(vehicle.getFuelPortType().closedItem), door, eyeRel, dir, reach, hit);
        if (tDoor == Double.MAX_VALUE) {
            return null;
        }
        double tBody = nearest(triangles(p.getName() + "_body"), body, eyeRel, dir, reach, null);
        if (tBody < tDoor - 0.005) {
            return null; // govde kapagin onunde
        }
        return new Hit(tDoor, hit[0].add(origin));
    }
}
