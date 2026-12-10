package com.mrcrayfish.vehicle.client.render.vehicle;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;

/** Go-kart cizimi icin her karede varliktan cikarilan veriler (extractRenderState) + parca modelleri. */
public class GoKartRenderState extends EntityRenderState {
    public final ItemStackRenderState body = new ItemStackRenderState();
    public final ItemStackRenderState steeringWheel = new ItemStackRenderState();
    public final ItemStackRenderState wheel = new ItemStackRenderState();
    public final EngineModels.State engine = new EngineModels.State();
    public final FuelPortModels.State fuelPort = new FuelPortModels.State();

    public int color = 16383998; // arac boyasi (0xRRGGBB)
    public boolean hasWheels = true;
    public int wheelColor = -1; // tekerlek boyasi (0xRRGGBB), -1 = boyasiz
    public int wheelType = -1; // WheelType sirasi, -1 = yok

    public float yaw;
    public float wheelAngle;
    public float frontWheelRotation;
    public float rearWheelRotation;
}
