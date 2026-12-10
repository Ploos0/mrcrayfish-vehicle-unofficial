package com.mrcrayfish.vehicle.client.mixin;

import com.mrcrayfish.vehicle.client.VehicleShakeHolder;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(EntityRenderState.class)
public abstract class VehicleShakeStateMixin implements VehicleShakeHolder {
    private float vehicle$shake;
    private float vehicle$shakeYaw;
    private int vehicle$crack;
    private final net.minecraft.client.renderer.item.ItemStackRenderState vehicle$towBarModel = new net.minecraft.client.renderer.item.ItemStackRenderState();
    private double[] vehicle$towBar;

    @Override
    public net.minecraft.client.renderer.item.ItemStackRenderState vehicle$towBarModel() {
        return this.vehicle$towBarModel;
    }

    @Override
    public void vehicle$setTowBar(double[] pos) {
        this.vehicle$towBar = pos;
    }

    @Override
    public double[] vehicle$getTowBar() {
        return this.vehicle$towBar;
    }

    @Override
    public void vehicle$setCrack(int stage) {
        this.vehicle$crack = stage;
    }

    @Override
    public int vehicle$getCrack() {
        return this.vehicle$crack;
    }

    @Override
    public void vehicle$setShake(float angle, float yaw) {
        this.vehicle$shake = angle;
        this.vehicle$shakeYaw = yaw;
    }

    @Override
    public float vehicle$getShake() {
        return this.vehicle$shake;
    }

    @Override
    public float vehicle$getShakeYaw() {
        return this.vehicle$shakeYaw;
    }
}