package com.mrcrayfish.vehicle.client.render.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import com.mrcrayfish.vehicle.entity.WheelType;
import com.mrcrayfish.vehicle.entity.vehicle.DuneBuggyEntity;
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
 * Buggy cizici. Orijinal: DuneBuggyRenderer + AbstractLandVehicleRenderer (donusum zinciri BIREBIR), ATV ile ayni teknik
 * (sahte ItemStack + items/dune_buggy_body.json / dune_buggy_handles.json). GoKartRenderState tekrar kullanilir.
 * 3 tekerlek: arkada 2 tekerlek normal cizilir; ondeki tek tekerlek ("render": false) gidona bagli cizilir (orijinal gibi).
 * Govde olcegi, akslar, tekerlek konum/olcegi dune_buggy.json'dan (RenderGeometry). Tekerlek boyu WheelSize (otomatik).
 * Govde boyanamaz (modelde renk katmani yok, sari).
 */
public class DuneBuggyRenderer extends EntityRenderer<DuneBuggyEntity, GoKartRenderState> {
    private static final float WHEEL_WIDTH = 4.0F;
    // Orijinal: gidon donusu wheelAngle/45*15; ortak kural SteeringTurn (x3).
    private static final float HANDLE_TURN_ORIGINAL = 15.0F;
    private final RenderGeometry geo = new RenderGeometry(VehicleProperties.get("dune_buggy"));

    private final ItemModelResolver itemModelResolver;
    // Yapicida ItemStack olusturulamaz ("Components not bound yet"): ilk cizimde tembel olusturulur.
    private ItemStack bodyStack;
    private ItemStack handlesStack;
    private ItemStack[] wheelStacks;

    public DuneBuggyRenderer(EntityRendererProvider.Context context) {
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
    public void extractRenderState(DuneBuggyEntity entity, GoKartRenderState state, float partialTick) {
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
            this.bodyStack = modelStack("dune_buggy_body");
            this.handlesStack = modelStack("dune_buggy_handles");
            WheelType[] types = WheelType.values();
            this.wheelStacks = new ItemStack[types.length];
            for (int i = 0; i < types.length; i++) {
                this.wheelStacks[i] = modelStack(types[i].name().toLowerCase(java.util.Locale.ROOT) + "_wheel");
            }
        }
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

        // ---- Govde + gidon + on tekerlek (orijinal DuneBuggyRenderer#render)
        pose.pushPose();
        pose.translate(0.0F, this.geo.bodyY, 0.0F);
        state.body.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        FuelPortModels.submit(state.fuelPort, pose, collector, state.lightCoords);

        pose.pushPose();
        pose.translate(0.0F, 0.0F, 3.125F * 0.0625F);
        pose.rotateDegrees(Axis.XP, -22.5F);
        pose.rotateDegrees(Axis.YP, SteeringTurn.degrees(state.wheelAngle, HANDLE_TURN_ORIGINAL));
        pose.rotateDegrees(Axis.XP, 22.5F);
        pose.translate(0.0F, 0.0F, -0.2F);
        state.steeringWheel.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);

        // On tek tekerlek: gidonla birlikte doner
        if (state.hasWheels) {
            pose.pushPose();
            pose.translate(0.0F, -0.355F, 0.33F);
            pose.rotateDegrees(Axis.XP, -state.frontWheelRotation);
            float s = this.geo.wheelScale * WheelSize.factor(state.wheelType);
            pose.scale(s, s, s);
            pose.rotateDegrees(Axis.YP, 180.0F);
            state.wheel.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
        pose.popPose();

        // ---- Arka 2 tekerlek (takili degilse cizilmez)
        if (state.hasWheels) {
            this.submitRearWheel(state, pose, collector, light, -1);
            this.submitRearWheel(state, pose, collector, light, 1);
        }

        pose.popPose();
    }

    /** Orijinal AbstractLandVehicleRenderer#renderWheel (arka tekerlek). side: -1 sol, +1 sag. */
    private void submitRearWheel(GoKartRenderState state, PoseStack pose, SubmitNodeCollector collector, int light, int side) {
        pose.pushPose();
        pose.translate(this.geo.wheelX * side, this.geo.wheelY, this.geo.rearZ);
        pose.rotateDegrees(Axis.XP, -state.rearWheelRotation);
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
