package com.mrcrayfish.vehicle.client.render.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import com.mrcrayfish.vehicle.entity.WheelType;
import com.mrcrayfish.vehicle.entity.vehicle.OffRoaderEntity;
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
 * Arazi araci cizici. Orijinal: OffRoaderRenderer + AbstractLandVehicleRenderer (donusum zinciri BIREBIR), golf arabasi ile ayni teknik
 * (sahte ItemStack + items/off_roader_body.json; direksiyon go-kart direksiyon modeli). GoKartRenderState tekrar kullanilir.
 * Govde olcegi, akslar, tekerlek konum/olcegi off_roader.json'dan (RenderGeometry). Tekerlek boyu WheelSize (otomatik).
 */
public class OffRoaderRenderer extends EntityRenderer<OffRoaderEntity, GoKartRenderState> {
    private static final float WHEEL_WIDTH = 4.0F;
    // Orijinal: direksiyon donusu wheelAngle/45*25; ortak kural SteeringTurn (x3).
    private static final float STEERING_TURN_ORIGINAL = 25.0F;
    private final RenderGeometry geo = new RenderGeometry(VehicleProperties.get("off_roader"));

    private final ItemModelResolver itemModelResolver;
    // Yapicida ItemStack olusturulamaz ("Components not bound yet"): ilk cizimde tembel olusturulur.
    private ItemStack bodyStack;
    private ItemStack steeringStack;
    private ItemStack[] wheelStacks;

    public OffRoaderRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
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
    public void extractRenderState(OffRoaderEntity entity, GoKartRenderState state, float partialTick) {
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
            this.bodyStack = modelStack("off_roader_body");
            this.steeringStack = modelStack("go_kart_steering_wheel");
            WheelType[] types = WheelType.values();
            this.wheelStacks = new ItemStack[types.length];
            for (int i = 0; i < types.length; i++) {
                this.wheelStacks[i] = modelStack(types[i].name().toLowerCase(java.util.Locale.ROOT) + "_wheel");
            }
        }
        this.bodyStack.set(DataComponents.DYED_COLOR, new DyedItemColor(state.color));
        this.itemModelResolver.updateForNonLiving(state.body, this.bodyStack, ItemDisplayContext.NONE, entity);
        FuelPortModels.extract(entity, this.itemModelResolver, state.fuelPort);
        this.itemModelResolver.updateForNonLiving(state.steeringWheel, this.steeringStack, ItemDisplayContext.NONE, entity);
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

        // ---- Govde + direksiyon (orijinal OffRoaderRenderer#render)
        pose.pushPose();
        pose.translate(0.0F, this.geo.bodyY, 0.0F);
        state.body.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        FuelPortModels.submit(state.fuelPort, pose, collector, state.lightCoords);

        pose.pushPose();
        pose.translate(-0.3125F, 0.35F, 0.2F);
        pose.rotateDegrees(Axis.XP, -45.0F);
        pose.translate(0.0F, -0.02F, 0.0F);
        pose.scale(0.75F, 0.75F, 0.75F);
        pose.rotateDegrees(Axis.YP, SteeringTurn.degrees(state.wheelAngle, STEERING_TURN_ORIGINAL));
        state.steeringWheel.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
        pose.popPose();

        // ---- Tekerlekler (takili degilse cizilmez)
        if (state.hasWheels) {
            this.submitWheel(state, pose, collector, light, -1, true);
            this.submitWheel(state, pose, collector, light, 1, true);
            this.submitWheel(state, pose, collector, light, -1, false);
            this.submitWheel(state, pose, collector, light, 1, false);
        }

        pose.popPose();
    }

    /** Orijinal AbstractLandVehicleRenderer#renderWheel (go-kart/ATV ile ayni). side: -1 sol, +1 sag. */
    private void submitWheel(GoKartRenderState state, PoseStack pose, SubmitNodeCollector collector, int light, int side, boolean front) {
        pose.pushPose();
        pose.translate(this.geo.wheelX * side, this.geo.wheelY, front ? this.geo.frontZ : this.geo.rearZ);
        if (front) {
            pose.rotateDegrees(Axis.YP, state.wheelAngle);
        }
        pose.rotateDegrees(Axis.XP, -(front ? state.frontWheelRotation : state.rearWheelRotation));
        pose.translate(((WHEEL_WIDTH * this.geo.wheelScale) / 2.0F) * 0.0625F * side, 0.0F, 0.0F);
        float s = this.geo.wheelScale * WheelSize.factor(state.wheelType);
        pose.scale(s, s, s);
        if (side > 0) {
            pose.rotateDegrees(Axis.YP, 180.0F);
        }
        state.wheel.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
