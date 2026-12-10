package com.mrcrayfish.vehicle.client.render.vehicle;

import com.mrcrayfish.vehicle.entity.WheelType;

/**
 * TUM ARACLAR ICIN ORTAK tekerlek boyu duzeltmesi.
 *
 * Tekerlek modellerinin yaricaplari farkli (dondurulmus parcalar dahil olculdu, modelin merkezinden zemine degen en dis nokta):
 * standart/plastik 4.0, kar 2.6, arazi 2.6, spor/yaris/her arazi 2.5 birim.
 * Her tur standart tekerlek yaricapina getirilir. Boylece tekerlegin GERCEK boyunu sadece aracin kendi tekerlek olcegi belirler
 * (vehicles/*.json "wheels.scale": go-kart 0.8, ATV 1.156): her arac kendi cinsine gore otomatik dogru boyda tekerlek gosterir,
 * yeni arac eklenince ayar gerekmez. Standart/plastik = 1.0 (degismez).
 */
public final class WheelSize {
    private WheelSize() {}

    private static final float STANDARD_RADIUS = 4.0F;

    /** Model yaricapi (1/16 blok), WheelType adina gore. */
    private static float modelRadius(WheelType type) {
        return switch (type) {
            case STANDARD, PLASTIC -> 4.0F;
            case OFF_ROAD, SNOW -> 2.6F;
            case SPORTS, RACING, ALL_TERRAIN -> 2.501F;
        };
    }

    /** Takili tekerlek turu (sira) icin carpan; bilinmeyen/yok = 1.0. */
    public static float factor(int wheelTypeOrdinal) {
        WheelType[] types = WheelType.values();
        if (wheelTypeOrdinal < 0 || wheelTypeOrdinal >= types.length) {
            return 1.0F;
        }
        return STANDARD_RADIUS / modelRadius(types[wheelTypeOrdinal]);
    }
}
