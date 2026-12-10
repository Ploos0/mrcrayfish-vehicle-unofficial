package com.mrcrayfish.vehicle.client.render.vehicle;

/**
 * ORTAK direksiyon/gidon donus kurali (tum araclar).
 * Orijinal modda direksiyon tekerleklere gore cok az donuyordu (wheelAngle/45 * 15..25 derece).
 * ATV'de gidon 3 kat yapildi (15 -> 45) ve kullanici onayladi; ayni kat tum araclara uygulanir (kullanici istegi 2026-12-03).
 * Tekerleklerin donus acisi DEGISMEZ, sadece direksiyon gorunumu.
 */
public final class SteeringTurn {
    private SteeringTurn() {}

    /** Direksiyon donus carpani (orijinal degerin kac kati). */
    public static final float BOOST = 3.0F;
    /** Surucu kollarinin direksiyonu izleme carpani (ATV'de 12 -> 24 yapilmisti). */
    public static final float ARM_BOOST = 2.0F;

    /** @param originalMax orijinal koddaki deger (wheelAngle 45 iken direksiyon kac derece donuyordu) */
    public static float degrees(float wheelAngle, float originalMax) {
        return (wheelAngle / 45.0F) * originalMax * BOOST;
    }

    /** Surucu kol donusu (derece). */
    public static float arm(float wheelAngle, float originalMax) {
        return (wheelAngle / 45.0F) * originalMax * ARM_BOOST;
    }
}
