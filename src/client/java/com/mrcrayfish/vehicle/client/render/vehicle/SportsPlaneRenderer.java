package com.mrcrayfish.vehicle.client.render.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import com.mrcrayfish.vehicle.entity.vehicle.SportsPlaneEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;

/**
 * Spor ucagi cizici (Tur 4). Orijinal: AbstractPlaneRenderer#setupTransformsAndRender + SportsPlaneRenderer#render BIREBIR
 * (govde yatisi/burun egimi, 2 kanat, 3 tekerlek kapagi + bacak + tekerlek, pervane). Parcalar: sahte ItemStack + items/sports_plane_*.json
 * (arac rengi dye tonu). Tekerlek: standart tekerlek (orijinalde de boyasiz).
 */
public class SportsPlaneRenderer extends EntityRenderer<SportsPlaneEntity, SportsPlaneRenderer.PlaneState> {
    public static class PlaneState extends EntityRenderState {
        public final ItemStackRenderState body = new ItemStackRenderState();
        public final ItemStackRenderState wing = new ItemStackRenderState();
        public final ItemStackRenderState cover = new ItemStackRenderState();
        public final ItemStackRenderState leg = new ItemStackRenderState();
        public final ItemStackRenderState propeller = new ItemStackRenderState();
        public final ItemStackRenderState wheel = new ItemStackRenderState();
        public final FuelPortModels.State fuelPort = new FuelPortModels.State();
        public float yaw;
        public float bodyPitch;
        public float bodyRoll;
        public float wheelRotation;
        public float propellerRotation;
        public boolean moving;
    }

    private static final float P = 0.0625F;

    private final VehicleProperties properties = VehicleProperties.get("sports_plane");
    private final ItemModelResolver itemModelResolver;
    private ItemStack[] stacks; // body, wing, cover, leg, propeller, wheel (yapicida olusturulamaz)

    public SportsPlaneRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
    }

    private static ItemStack modelStack(String itemDefinitionName) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, VehicleMod.id(itemDefinitionName));
        return stack;
    }

    /** Orijinal SportsPlaneEntity#getBoundingBoxForCulling: kutu 1.5 buyutulur (genis kanatlar kameradan erken elenmesin). SORUNLAR 23a. */
    @Override
    protected net.minecraft.world.phys.AABB getBoundingBoxForCulling(SportsPlaneEntity entity, float partialTick) {
        return super.getBoundingBoxForCulling(entity, partialTick).inflate(1.5);
    }

    @Override
    public PlaneState createRenderState() {
        return new PlaneState();
    }

    @Override
    public void extractRenderState(SportsPlaneEntity entity, PlaneState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yaw = entity.getRenderYaw(partialTick);
        state.bodyPitch = Mth.lerp(partialTick, entity.prevBodyRotationX, entity.bodyRotationX);
        state.bodyRoll = Mth.lerp(partialTick, entity.prevBodyRotationZ, entity.bodyRotationZ);
        state.wheelRotation = Mth.lerp(partialTick, entity.prevWheelRotation, entity.wheelRotation);
        state.propellerRotation = Mth.lerp(partialTick, entity.prevPropellerRotation, entity.propellerRotation);
        state.moving = entity.currentSpeed != 0; // orijinal isMoving

        if (this.stacks == null) {
            this.stacks = new ItemStack[] {
                    modelStack("sports_plane_body"), modelStack("sports_plane_wing"), modelStack("sports_plane_wheel_cover"),
                    modelStack("sports_plane_leg"), modelStack("sports_plane_propeller"), modelStack("standard_wheel")};
        }
        DyedItemColor color = new DyedItemColor(entity.getColor());
        for (int i = 0; i < 5; i++) {
            this.stacks[i].set(DataComponents.DYED_COLOR, color);
        }
        this.itemModelResolver.updateForNonLiving(state.body, this.stacks[0], ItemDisplayContext.NONE, entity);
        this.itemModelResolver.updateForNonLiving(state.wing, this.stacks[1], ItemDisplayContext.NONE, entity);
        this.itemModelResolver.updateForNonLiving(state.cover, this.stacks[2], ItemDisplayContext.NONE, entity);
        this.itemModelResolver.updateForNonLiving(state.leg, this.stacks[3], ItemDisplayContext.NONE, entity);
        this.itemModelResolver.updateForNonLiving(state.propeller, this.stacks[4], ItemDisplayContext.NONE, entity);
        this.itemModelResolver.updateForNonLiving(state.wheel, this.stacks[5], ItemDisplayContext.NONE, entity);
        FuelPortModels.extract(entity, this.itemModelResolver, state.fuelPort);
    }

    @Override
    public void submit(PlaneState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        int light = state.lightCoords;
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, -state.yaw);

        // Orijinal AbstractPlaneRenderer: govde yatisi aracin 0.5 blok ustundeki nokta etrafinda
        pose.translate(0.0F, 0.5F, 0.0F);
        pose.rotateDegrees(Axis.XP, -state.bodyPitch);
        pose.rotateDegrees(Axis.ZP, -state.bodyRoll);
        pose.translate(0.0F, -0.5F, 0.0F);

        double[] t = this.properties.getBodyTranslate();
        pose.translate((float) t[0], (float) t[1], (float) t[2]);
        float scale = (float) this.properties.getBodyScale();
        pose.scale(scale, scale, scale);
        pose.translate(0.0F, 0.5F, 0.0F);
        pose.translate(0.0F, (float) (this.properties.getAxleOffset() * P), 0.0F);
        pose.translate(0.0F, (float) (this.properties.getWheelOffset() * P), 0.0F);

        // Govde + depo kapagi
        state.body.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        FuelPortModels.submit(state.fuelPort, pose, collector, light);

        // Sag kanat
        pose.pushPose();
        pose.translate(0.0F, -3 * P, 8 * P);
        pose.translate(8 * P, 0.0F, 0.0F);
        pose.translate(6 * P, 0.0F, 0.0F);
        pose.rotateDegrees(Axis.XP, -5.0F);
        state.wing.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();

        // Sol kanat
        pose.pushPose();
        pose.translate(0.0F, -3 * P, 8 * P);
        pose.rotateDegrees(Axis.ZP, 180.0F);
        pose.translate(8 * P, P, 0.0F);
        pose.translate(6 * P, 0.0F, 0.0F);
        pose.rotateDegrees(Axis.XP, 5.0F);
        state.wing.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();

        // Tekerlekler (on, sag, sol)
        pose.pushPose();
        pose.translate(0.0F, -0.5F, 0.0F);
        pose.scale(0.85F, 0.85F, 0.85F);
        this.submitWheel(state, pose, collector, light, 0.0F, -3 * P, 24 * P, 0.0F);
        this.submitWheel(state, pose, collector, light, 7.5F * P, -3 * P, 2 * P, 100.0F);
        this.submitWheel(state, pose, collector, light, -7.5F * P, -3 * P, 2 * P, -100.0F);
        pose.popPose();

        // Pervane
        pose.pushPose();
        pose.translate(0.0F, -1.5F * P, 22.2F * P);
        pose.rotateDegrees(Axis.ZP, state.propellerRotation);
        state.propeller.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();

        pose.popPose();
    }

    /** Orijinal SportsPlaneRenderer#renderWheel. */
    private void submitWheel(PlaneState state, PoseStack pose, SubmitNodeCollector collector, int light,
                             float offsetX, float offsetY, float offsetZ, float legRotation) {
        pose.pushPose();
        pose.translate(offsetX, offsetY, offsetZ);
        state.cover.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);

        pose.pushPose();
        pose.translate(0.0F, -2.25F / 16F, 0.0F);
        pose.pushPose();
        if (state.moving) {
            pose.rotateDegrees(Axis.XP, -state.wheelRotation);
        }
        pose.scale(0.5F, 0.5F, 0.5F);
        state.wheel.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
        pose.popPose();

        pose.rotateDegrees(Axis.YP, legRotation);
        state.leg.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
