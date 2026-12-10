package com.mrcrayfish.vehicle.client;

/** EntityRenderState'e eklenen alan (VehicleShakeStateMixin): arac sallanma acisi ve cizim yonu. */
public interface VehicleShakeHolder {
    void vehicle$setShake(float angle, float yaw);

    float vehicle$getShake();

    float vehicle$getShakeYaw();

    void vehicle$setCrack(int stage);

    int vehicle$getCrack();

    net.minecraft.client.renderer.item.ItemStackRenderState vehicle$towBarModel();

    /** Cekme cubugu cizilecekse {x,y,z} (1/16 blok), yoksa null. */
    void vehicle$setTowBar(double[] pos);

    double[] vehicle$getTowBar();
}