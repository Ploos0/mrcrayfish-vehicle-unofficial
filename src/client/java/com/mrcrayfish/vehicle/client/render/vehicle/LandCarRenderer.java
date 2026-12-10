package com.mrcrayfish.vehicle.client.render.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import com.mrcrayfish.vehicle.entity.WheelType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;

/**
 * ORTAK dort tekerlekli arac cizici (ADIM 16): govde (sahte ItemStack + items/&lt;ad&gt;_body.json) + istege bagli direksiyon + 4 tekerlek.
 * Orijinal AbstractLandVehicleRenderer donusum zinciri (smart car ile ayni). On / arka tekerlek konumu, olcegi ve yuksekligi AYRI
 * (traktor, cim bicme makinesi). Direksiyon donusu ortak kural (SteeringTurn x3).
 */
public class LandCarRenderer<T extends PoweredVehicleEntity> extends EntityRenderer<T, GoKartRenderState> {
    private static final float WHEEL_WIDTH = 4.0F;

    /** Direksiyon: konum, X egimi, 2. y kaydirma, olcek, orijinal donus derecesi. item = items/ altindaki model adi. */
    public record Steering(String item, float x, float y, float z, float rotX, float y2, float scale, float turnOriginal) {}

    private final String bodyItem;
    private final Steering steering;
    private final RenderGeometry geo;
    private final VehicleProperties properties;
    private final boolean renderEngine;
    private final ItemModelResolver itemModelResolver;
    // Yapicida ItemStack olusturulamaz ("Components not bound yet"): ilk cizimde tembel olusturulur.
    private ItemStack bodyStack;
    private ItemStack steeringStack;
    private ItemStack[] wheelStacks;

    public LandCarRenderer(EntityRendererProvider.Context context, String name, Steering steering) {
        this(context, name, steering, false);
    }

    /** renderEngine: orijinalde shouldRenderEngine() true olan araclar (traktor) takili motoru gosterir. */
    public LandCarRenderer(EntityRendererProvider.Context context, String name, Steering steering, boolean renderEngine) {
        super(context);
        this.renderEngine = renderEngine;
        this.properties = VehicleProperties.get(name);
        this.itemModelResolver = context.getItemModelResolver();
        this.bodyItem = name + "_body";
        this.steering = steering;
        this.geo = new RenderGeometry(VehicleProperties.get(name));
    }

    private static ItemStack modelStack(String itemDefinitionName) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, VehicleMod.id(itemDefinitionName));
        return stack;
    }

    @Override
    public GoKartRenderState createRenderState() {
        return new GoKartRenderState();
    }

    @Override
    public void extractRenderState(T entity, GoKartRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yaw = entity.getRenderYaw(partialTick);
        state.wheelAngle = entity.getRenderWheelAngle(partialTick);
        state.frontWheelRotation = entity.getRenderFrontWheelRotation(partialTick);
        state.rearWheelRotation = entity.getRenderRearWheelRotation(partialTick);
        state.color = entity.getColor();
        state.hasWheels = entity.hasWheels();
        state.wheelColor = entity.getWheelColor();
        WheelType wheelType = entity.getWheelType();
        state.wheelType = wheelType != null ? wheelType.ordinal() : -1;

        if (this.bodyStack == null) {
            this.bodyStack = modelStack(this.bodyItem);
            if (this.steering != null) {
                this.steeringStack = modelStack(this.steering.item());
            }
            WheelType[] types = WheelType.values();
            this.wheelStacks = new ItemStack[types.length];
            for (int i = 0; i < types.length; i++) {
                this.wheelStacks[i] = modelStack(types[i].name().toLowerCase(java.util.Locale.ROOT) + "_wheel");
            }
        }
        this.bodyStack.set(DataComponents.DYED_COLOR, new DyedItemColor(state.color));
        this.itemModelResolver.updateForNonLiving(state.body, this.bodyStack, ItemDisplayContext.NONE, entity);
        FuelPortModels.extract(entity, this.itemModelResolver, state.fuelPort);
        if (this.renderEngine) {
            EngineModels.extract(entity, this.properties, this.itemModelResolver, state.engine);
        } else {
            state.engine.visible = false;
        }
        if (this.steeringStack != null) {
            this.itemModelResolver.updateForNonLiving(state.steeringWheel, this.steeringStack, ItemDisplayContext.NONE, entity);
        }
        int wheelIndex = state.wheelType >= 0 && state.wheelType < this.wheelStacks.length ? state.wheelType : 0;
        ItemStack wheelStack = this.wheelStacks[wheelIndex];
        if (state.wheelColor >= 0) {
            wheelStack.set(DataComponents.DYED_COLOR, new DyedItemColor(state.wheelColor));
        } else {
            wheelStack.remove(DataComponents.DYED_COLOR);
        }
        this.itemModelResolver.updateForNonLiving(state.wheel, wheelStack, ItemDisplayContext.NONE, entity);
    }

    @Override
    public void submit(GoKartRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        int light = state.lightCoords;

        pose.pushPose();
        pose.rotateDegrees(Axis.YP, -state.yaw);
        pose.scale(this.geo.bodyScale, this.geo.bodyScale, this.geo.bodyScale);

        pose.pushPose();
        pose.translate(0.0F, this.geo.bodyY, 0.0F);
        state.body.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        FuelPortModels.submit(state.fuelPort, pose, collector, state.lightCoords);
        EngineModels.submit(state.engine, this.properties, pose, collector, light);
        if (this.steering != null) {
            Steering s = this.steering;
            pose.pushPose();
            pose.translate(s.x(), s.y(), s.z());
            pose.rotateDegrees(Axis.XP, s.rotX());
            pose.translate(0.0F, s.y2(), 0.0F);
            pose.scale(s.scale(), s.scale(), s.scale());
            pose.rotateDegrees(Axis.YP, SteeringTurn.degrees(state.wheelAngle, s.turnOriginal()));
            state.steeringWheel.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();

        if (state.hasWheels) {
            this.submitWheel(state, pose, collector, light, -1, true);
            this.submitWheel(state, pose, collector, light, 1, true);
            this.submitWheel(state, pose, collector, light, -1, false);
            this.submitWheel(state, pose, collector, light, 1, false);
        }
        pose.popPose();
    }

    /** Orijinal AbstractLandVehicleRenderer#renderWheel. side: -1 sol, +1 sag. On/arka ayri konum, yukseklik ve olcek. */
    private void submitWheel(GoKartRenderState state, PoseStack pose, SubmitNodeCollector collector, int light, int side, boolean front) {
        float x = front ? this.geo.frontX : this.geo.rearX;
        float y = this.geo.wheelY + (front ? this.geo.frontY : this.geo.rearY);
        float sx = front ? this.geo.frontSX : this.geo.rearSX;
        float sy = front ? this.geo.frontSY : this.geo.rearSY;
        float sz = front ? this.geo.frontSZ : this.geo.rearSZ;
        pose.pushPose();
        pose.translate(x * side, y, front ? this.geo.frontZ : this.geo.rearZ);
        if (front) {
            pose.rotateDegrees(Axis.YP, state.wheelAngle);
        }
        pose.rotateDegrees(Axis.XP, -(front ? state.frontWheelRotation : state.rearWheelRotation));
        pose.translate(((WHEEL_WIDTH * sx) / 2.0F) * 0.0625F * side, 0.0F, 0.0F);
        float f = WheelSize.factor(state.wheelType);
        pose.scale(sx * f, sy * f, sz * f);
        if (side > 0) {
            pose.rotateDegrees(Axis.YP, 180.0F);
        }
        state.wheel.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}