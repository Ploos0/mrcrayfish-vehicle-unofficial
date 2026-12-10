package com.mrcrayfish.vehicle.client.render.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import com.mrcrayfish.vehicle.entity.WheelType;
import com.mrcrayfish.vehicle.entity.vehicle.AtvEntity;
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
 * ATV cizici. Orijinal: ATVRenderer + AbstractLandVehicleRenderer (donusum zinciri BIREBIR), go-kart ile ayni teknik
 * (sahte ItemStack + items/atv_body.json, items/atv_handles.json). GoKartRenderState tekrar kullanilir
 * (steeringWheel alani = gidon).
 *
 * atv.json: govde olcegi 1.25, axleOffset -1.5, tekerlek offset x 4 / z +-10.5, tekerlek olcegi 1.156.
 * wheelOffset = 8 * 1.156 / 2 = 4.624 (orijinal VehicleProperties#getLowestSittingPosition).
 */
public class AtvRenderer extends EntityRenderer<AtvEntity, GoKartRenderState> {
    private static final float WHEEL_WIDTH = 4.0F;
    // Govde olcegi, akslar, tekerlek konum/olcegi atv.json'dan (VehicleProperties -> RenderGeometry).
    private final RenderGeometry geo = new RenderGeometry(VehicleProperties.get("atv"));
    // Gidon donusu: orijinal wheelAngle/45*15; ortak kural SteeringTurn (x3 = 45, kullanicinin onayladigi deger, DEGISMEDI).
    private static final float HANDLE_TURN_ORIGINAL = 15.0F;

    // Tekerlek boyu: WheelSize (tum araclar icin ortak, otomatik) x WHEEL_SCALE (bu aracin kendi tekerlek olcegi).

    private final ItemModelResolver itemModelResolver;
    // Yapicida ItemStack olusturulamaz ("Components not bound yet"): ilk cizimde tembel olusturulur.
    private ItemStack bodyStack;
    private ItemStack handlesStack;
    private ItemStack[] wheelStacks;

    public AtvRenderer(EntityRendererProvider.Context context) {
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
    public void extractRenderState(AtvEntity entity, GoKartRenderState state, float partialTick) {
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
            this.bodyStack = modelStack("atv_body");
            this.handlesStack = modelStack("atv_handles");
            WheelType[] types = WheelType.values();
            this.wheelStacks = new ItemStack[types.length];
            for (int i = 0; i < types.length; i++) {
                this.wheelStacks[i] = modelStack(types[i].name().toLowerCase(java.util.Locale.ROOT) + "_wheel");
            }
        }
        this.bodyStack.set(DataComponents.DYED_COLOR, new DyedItemColor(state.color));
        this.itemModelResolver.updateForNonLiving(state.body, this.bodyStack, ItemDisplayContext.NONE, entity);
        FuelPortModels.extract(entity, this.itemModelResolver, state.fuelPort);
        this.itemModelResolver.updateForNonLiving(state.steeringWheel, this.handlesStack, ItemDisplayContext.NONE, entity);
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

        // ---- Govde + gidon (orijinal ATVRenderer#render)
        pose.pushPose();
        pose.translate(0.0F, this.geo.bodyY, 0.0F);
        state.body.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        FuelPortModels.submit(state.fuelPort, pose, collector, state.lightCoords);

        pose.pushPose();
        pose.translate(0.0F, 0.3375F, 0.25F);
        pose.rotateDegrees(Axis.XP, -45.0F);
        pose.translate(0.0F, -0.025F, 0.0F);
        pose.rotateDegrees(Axis.YP, SteeringTurn.degrees(state.wheelAngle, HANDLE_TURN_ORIGINAL));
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

    /** Orijinal AbstractLandVehicleRenderer#renderWheel (go-kart ile ayni). side: -1 sol, +1 sag. */
    private void submitWheel(GoKartRenderState state, PoseStack pose, SubmitNodeCollector collector, int light, int side, boolean front) {
        pose.pushPose();
        pose.translate(this.geo.wheelX * side, this.geo.wheelY, front ? this.geo.frontZ : this.geo.rearZ);
        if (front) {
            pose.rotateDegrees(Axis.YP, state.wheelAngle);
        }
        pose.rotateDegrees(Axis.XP, -(front ? state.frontWheelRotation : state.rearWheelRotation));
        pose.translate(((WHEEL_WIDTH * this.geo.wheelScale) / 2.0F) * 0.0625F * side, 0.0F, 0.0F);
        float s = this.geo.wheelScale * WheelSize.factor(state.wheelType);
        // Model merkezi (8,8,8) oldugu icin buyutme tekerlegi aks uzerinde tutar; cap standart tekerlekle ayni olur.
        pose.scale(s, s, s);
        if (side > 0) {
            pose.rotateDegrees(Axis.YP, 180.0F);
        }
        state.wheel.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
