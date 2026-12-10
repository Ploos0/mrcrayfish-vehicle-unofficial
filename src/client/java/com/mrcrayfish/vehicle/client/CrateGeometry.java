package com.mrcrayfish.vehicle.client;

import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Arac sandigindaki aracin OLCEGI ve KAYDIRMASI (orijinal EntityRayTracer#initializeTransforms + getCrateScaleAndOffset).
 * Orijinal: aracin "nisan alma" parcalarinin (govde, gidon/direksiyon, romork cubugu, depo kapagi, anahtar deligi, bazi araclarda motor)
 * butun ucgen koselerinin en kucuk ve en buyuk koordinati (x, y, z hepsi ayni havuzda, baslangic 0) bulunur;
 * aralik = en buyuk - en kucuk; olcek = 1 / (aralik * 1.25); kaydirma = -(en kucuk + aralik * 0.5) (sadece Z ekseninde uygulanir).
 * Parca listesi ve donusumleri her aracin ORIJINAL cizicisindeki getRayTraceTransforms'tan BIREBIR alindi.
 * FARK: ucgenler model JSON'undan (FuelPortGeometry ile ayni okuyucu) uretilir; orijinalde BakedModel dortgenleri.
 */
public final class CrateGeometry {
    private CrateGeometry() {}

    public record ScaleOffset(float scale, float offset) {}

    /** Orijinal SCALE_AND_OFFSET_DEFAULT. */
    private static final ScaleOffset DEFAULT = new ScaleOffset(0.25F, 0.0F);
    private static final Map<String, ScaleOffset> CACHE = new HashMap<>();
    private static final float P = 0.0625F;

    private interface Op {
        void apply(Matrix4f m);
    }

    private static Op t(float x, float y, float z) {
        return m -> m.translate(x, y, z);
    }

    private static Op rx(float deg) {
        return m -> m.rotateX((float) Math.toRadians(deg));
    }

    private static Op ry(float deg) {
        return m -> m.rotateY((float) Math.toRadians(deg));
    }

    private static Op rz(float deg) {
        return m -> m.rotateZ((float) Math.toRadians(deg));
    }

    private static Op s(float v) {
        return m -> m.scale(v, v, v);
    }

    private static Matrix4f chain(Matrix4f base, Op... ops) {
        Matrix4f m = new Matrix4f(base);
        for (Op op : ops) {
            op.apply(m);
        }
        return m;
    }

    /** En kucuk / en buyuk koordinat (orijinal: ikisi de 0'dan baslar). */
    private static final class Range {
        float min;
        float max;

        void add(String model, Matrix4f m) {
            float[] tris = FuelPortGeometry.trianglesFor(model);
            Vector3f v = new Vector3f();
            for (int i = 0; i + 2 < tris.length; i += 3) {
                v.set(tris[i], tris[i + 1], tris[i + 2]).mulPosition(m);
                for (float c : new float[]{v.x, v.y, v.z}) {
                    if (c < this.min) {
                        this.min = c;
                    }
                    if (c > this.max) {
                        this.max = c;
                    }
                }
            }
        }
    }

    public static ScaleOffset get(String vehicle) {
        ScaleOffset cached = CACHE.get(vehicle);
        if (cached == null) {
            try {
                cached = compute(vehicle);
            } catch (Exception e) {
                VehicleMod.LOGGER.warn("Sandik olcegi hesaplanamadi: {}", vehicle, e);
                cached = DEFAULT;
            }
            CACHE.put(vehicle, cached);
        }
        return cached;
    }

    /** Orijinal createPartTransforms(model, partPosition, ...): global + konum/16, olcek (-0.5/+0.5 ile), donus X-Y-Z. */
    private static Matrix4f position(Matrix4f body, double[] tr, double[] rot, double scale) {
        return chain(body, t((float) tr[0] * P, (float) tr[1] * P, (float) tr[2] * P), t(0, -0.5F, 0), s((float) scale), t(0, 0.5F, 0),
                rx((float) rot[0]), ry((float) rot[1]), rz((float) rot[2]));
    }

    private static void fuel(Range r, VehicleProperties p, Matrix4f body, boolean small) {
        r.add(small ? "vehicle/small_fuel_door_closed" : "vehicle/fuel_door_closed",
                position(body, p.getFuelPortTranslate(), p.getFuelPortRotation(), p.getFuelPortScale()));
    }

    private static void key(Range r, VehicleProperties p, Matrix4f body) {
        r.add("vehicle/key_hole", position(body, p.getKeyPortTranslate(), p.getKeyPortRotation(), p.getKeyPortScale()));
    }

    private static void engine(Range r, VehicleProperties p, Matrix4f body) {
        r.add("item/iron_small_engine", position(body, p.getEngineTranslate(), p.getEngineRotation(), p.getEngineScale()));
    }

    private static ScaleOffset compute(String name) {
        VehicleProperties p = VehicleProperties.get(name);
        // Orijinal createBodyTransforms (sandikta aracin yonu 0, govde donusu yok)
        Matrix4f id = new Matrix4f();
        double[] bt = p.getBodyTranslate();
        float bs = (float) p.getBodyScale();
        Matrix4f body = chain(id, t((float) bt[0], (float) bt[1], (float) bt[2]), s(bs), t(0, 0.5F, 0),
                t(0, (float) p.getAxleOffset() * P, 0), t(0, (float) p.getWheelOffset() * P, 0));
        Range r = new Range();
        String bodyModel = "vehicle/" + name + "_body";
        switch (name) {
            case "atv" -> {
                r.add(bodyModel, body);
                r.add("vehicle/atv_handles", chain(body, t(0, 0.3375F, 0.25F), rx(-45), t(0, -0.025F, 0)));
                r.add("vehicle/tow_bar", chain(id, ry(180), t(0, 0.5F, 1.05F)));
                fuel(r, p, body, true);
                key(r, p, body);
            }
            case "aluminum_boat" -> {
                r.add(bodyModel, body);
                fuel(r, p, body, false);
            }
            case "bumper_car" -> {
                r.add(bodyModel, body);
                r.add("vehicle/go_kart_steering_wheel", chain(body, t(0, 0.2F, 0), rx(-45), t(0, -0.02F, 0), s(0.9F)));
                fuel(r, p, body, false);
            }
            case "dirt_bike" -> {
                r.add(bodyModel, body);
                r.add("vehicle/dirt_bike_handles", body);
                fuel(r, p, body, true);
            }
            case "dune_buggy" -> {
                r.add(bodyModel, body);
                r.add("vehicle/dune_buggy_handles", chain(body, t(0, 0, -0.0046875F)));
                fuel(r, p, body, false);
            }
            case "go_kart" -> {
                r.add(bodyModel, body);
                r.add("vehicle/go_kart_steering_wheel", chain(body, t(0, 0.09F, 0.49F), rx(-45), t(0, -0.02F, 0), s(0.9F)));
                engine(r, p, body);
            }
            case "golf_cart" -> {
                r.add(bodyModel, body);
                r.add("vehicle/go_kart_steering_wheel", chain(body, t(-0.345F, 0.425F, 0.1F), rx(-45), t(0, -0.02F, 0), s(0.95F)));
                fuel(r, p, body, false);
                key(r, p, body);
            }
            case "jet_ski" -> {
                r.add(bodyModel, body);
                r.add("vehicle/atv_handles", chain(body, t(0, 0.375F, 0.25F), rx(-45), t(0, 0.02F, 0)));
                fuel(r, p, body, true);
            }
            case "lawn_mower" -> {
                r.add(bodyModel, body);
                r.add("vehicle/go_kart_steering_wheel", chain(body, t(0, 0.4F, -0.15F), rx(-45), s(0.9F)));
                r.add("vehicle/tow_bar", chain(id, ry(180), t(0, 0.5F, 0.6F)));
                fuel(r, p, body, false);
            }
            case "mini_bike" -> {
                r.add(bodyModel, body);
                r.add("vehicle/mini_bike_handles", body);
                engine(r, p, body);
            }
            case "mini_bus" -> {
                r.add(bodyModel, body);
                r.add("vehicle/go_kart_steering_wheel", chain(body, t(-0.2825F, 0.225F, 1.0625F), rx(-67.5F), t(0, -0.02F, 0), s(0.75F)));
                fuel(r, p, body, false);
                key(r, p, body);
            }
            case "moped" -> {
                r.add(bodyModel, body);
                r.add("vehicle/moped_handles", chain(body, t(0, -0.0625F, 0), t(0, 0.835F, 0.525F), s(0.8F)));
                r.add("vehicle/moped_mud_guard", chain(body, t(0, -0.0625F, 0), t(0, -0.12F, 0.785F), rx(-22.5F), s(0.9F)));
                fuel(r, p, body, false);
            }
            case "off_roader" -> {
                r.add(bodyModel, body);
                r.add("vehicle/go_kart_steering_wheel", chain(body, t(-0.3125F, 0.35F, 0.2F), rx(-45), t(0, -0.02F, 0), s(0.75F)));
                fuel(r, p, body, false);
                key(r, p, body);
            }
            case "shopping_cart" -> r.add(bodyModel, body);
            case "smart_car" -> {
                r.add(bodyModel, body);
                r.add("vehicle/go_kart_steering_wheel", chain(body, t(0, 0.2F, 0.3F), rx(-67.5F), t(0, -0.02F, 0), s(0.9F)));
                r.add("vehicle/tow_bar", chain(id, ry(180), t(0, 0.5F, 1.35F)));
                fuel(r, p, body, false);
            }
            case "speed_boat" -> {
                r.add(bodyModel, body);
                r.add("vehicle/go_kart_steering_wheel", chain(body, t(0, 0.215F, -0.125F), rx(-45), t(0, 0.02F, 0)));
                fuel(r, p, body, false);
            }
            case "sports_plane" -> {
                // Orijinal SportsPlaneRenderer#getRayTraceTransforms
                r.add(bodyModel, body);
                fuel(r, p, body, false);
                key(r, p, body);
                r.add("vehicle/sports_plane_wing", chain(body, t(0, -0.1875F, 0.5F), rz(180), t(0.875F, 0.0625F, 0), rx(5)));
                r.add("vehicle/sports_plane_wing", chain(body, t(0.875F, -0.1875F, 0.5F), rx(-5)));
                Matrix4f w = chain(body, t(0, -0.5F, 0), s(0.85F));
                r.add("vehicle/sports_plane_wheel_cover", chain(w, t(0, -0.1875F, 1.5F)));
                r.add("vehicle/sports_plane_leg", chain(w, t(0, -0.1875F, 1.5F)));
                r.add("vehicle/sports_plane_wheel_cover", chain(w, t(-0.46875F, -0.1875F, 0.125F)));
                r.add("vehicle/sports_plane_leg", chain(w, t(-0.46875F, -0.1875F, 0.125F), ry(-100)));
                r.add("vehicle/sports_plane_wheel_cover", chain(w, t(0.46875F, -0.1875F, 0.125F)));
                r.add("vehicle/sports_plane_leg", chain(w, t(0.46875F, -0.1875F, 0.125F), ry(100)));
            }
            case "tractor" -> {
                r.add(bodyModel, body);
                r.add("vehicle/go_kart_steering_wheel", chain(body, t(0, 0.66F, -0.475F), rx(-67.5F), t(0, -0.02F, 0), s(0.9F)));
                fuel(r, p, body, false);
                key(r, p, body);
            }
            default -> {
                return DEFAULT;
            }
        }
        float range = r.max - r.min;
        return new ScaleOffset(1.0F / (range * 1.25F), -(r.min + range * 0.5F));
    }
}
