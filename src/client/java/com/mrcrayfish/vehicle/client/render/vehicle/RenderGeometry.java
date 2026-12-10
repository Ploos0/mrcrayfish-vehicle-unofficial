package com.mrcrayfish.vehicle.client.render.vehicle;

import com.mrcrayfish.vehicle.entity.VehicleProperties;

/**
 * Kara araci cizim olculeri, arac ayar dosyasindan (VehicleProperties). Orijinal AbstractLandVehicleRenderer zinciri.
 * Butun degerler blok biriminde ve govde olcegi UYGULANMIS uzayda (cizici once bodyScale ile buyutur).
 */
public final class RenderGeometry {
    private static final float PX = 0.0625F; // 1/16 blok

    public final float bodyScale;   // position.body.scale
    public final float wheelScale;  // wheels.scale
    public final float bodyY;       // govde yuksekligi: 0.5 + (axleOffset + wheelOffset)/16
    public final float wheelY;      // tekerlek merkezi: bodyY - 0.5 - axleOffset/16
    public final float wheelX;      // tekerlek yan uzakligi
    public final float frontZ;      // on tekerlekler
    public final float rearZ;       // arka tekerlekler

    // Eksene gore ayri tekerlek verisi (ADIM 16: traktor, cim bicme makinesi gibi on/arka farkli tekerlekli araclar)
    public final float frontX, frontY, frontSX, frontSY, frontSZ;
    public final float rearX, rearY, rearSX, rearSY, rearSZ;

    public RenderGeometry(VehicleProperties p) {
        VehicleProperties.Wheel fw = p.getAxleWheel(true);
        VehicleProperties.Wheel rw = p.getAxleWheel(false);
        this.frontX = fw != null ? (float) fw.offsetX() * PX : 0.0F;
        this.frontY = fw != null ? (float) fw.offsetY() * PX : 0.0F;
        this.frontSX = fw != null ? fw.scaleX() : 1.0F;
        this.frontSY = fw != null ? fw.scaleY() : 1.0F;
        this.frontSZ = fw != null ? fw.scaleZ() : 1.0F;
        this.rearX = rw != null ? (float) rw.offsetX() * PX : 0.0F;
        this.rearY = rw != null ? (float) rw.offsetY() * PX : 0.0F;
        this.rearSX = rw != null ? rw.scaleX() : 1.0F;
        this.rearSY = rw != null ? rw.scaleY() : 1.0F;
        this.rearSZ = rw != null ? rw.scaleZ() : 1.0F;
        float axleOffset = (float) p.getAxleOffset();
        this.bodyScale = (float) p.getBodyScale();
        this.wheelScale = p.getWheelScale();
        this.bodyY = 0.5F + (axleOffset + (float) p.getWheelOffset()) * PX;
        this.wheelY = this.bodyY - 0.5F - axleOffset * PX;
        this.wheelX = (float) p.getWheelSide() * PX;
        this.frontZ = (float) p.getWheelZ(true) * PX;
        this.rearZ = (float) p.getWheelZ(false) * PX;
    }
}
