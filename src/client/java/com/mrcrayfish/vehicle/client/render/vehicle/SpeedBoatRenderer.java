package com.mrcrayfish.vehicle.client.render.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import com.mrcrayfish.vehicle.entity.vehicle.SpeedBoatEntity;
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
 * Hiz teknesi cizici (ADIM 15). Orijinal: AbstractBoatRenderer#setupTransformsAndRender + SpeedBoatEntity renderer.
 * Donerken yana yatar (-15 derece), hizlandikca bas kalkar (-8 derece). Govde: sahte ItemStack + items/speed_boat_body.json (boya rengi dye tonu).
 * Direksiyon/gidon donusu ortak kural (SteeringTurn x3). Orijinalde su maskesi sadece aluminyum teknede var.
 */
public class SpeedBoatRenderer extends EntityRenderer<SpeedBoatEntity, SpeedBoatRenderer.BoatState> {
    public static class BoatState extends EntityRenderState {
        public final ItemStackRenderState body = new ItemStackRenderState();
        public final FuelPortModels.State fuelPort = new FuelPortModels.State();
        public final ItemStackRenderState steering = new ItemStackRenderState();
        public int color = 16383998;
        public float yaw;
        public float speedNormal;
        public float turnNormal;
        public float wheelAngle;
    }

    private final VehicleProperties properties = VehicleProperties.get("speed_boat");
    private final ItemModelResolver itemModelResolver;
    private ItemStack bodyStack; // yapicida olusturulamaz ("Components not bound yet")
    private ItemStack steeringStack;

    public SpeedBoatRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
    }

    private static ItemStack modelStack(String itemDefinitionName) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, VehicleMod.id(itemDefinitionName));
        return stack;
    }

    @Override
    public BoatState createRenderState() {
        return new BoatState();
    }

    @Override
    public void extractRenderState(SpeedBoatEntity entity, BoatState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yaw = entity.getRenderYaw(partialTick);
        state.color = entity.getColor();
        float speed = Mth.lerp(partialTick, entity.prevCurrentSpeed, entity.currentSpeed);
        float turn = Mth.lerp(partialTick, entity.prevTurnAngle, entity.turnAngle);
        state.speedNormal = speed / entity.getMaxSpeed();
        state.turnNormal = turn / entity.getMaxTurnAngle();
        state.wheelAngle = Mth.lerp(partialTick, entity.prevWheelAngle, entity.wheelAngle);

        if (this.bodyStack == null) {
            this.bodyStack = modelStack("speed_boat_body");
            this.steeringStack = modelStack("go_kart_steering_wheel");
        }
        this.bodyStack.set(DataComponents.DYED_COLOR, new DyedItemColor(state.color));
        this.itemModelResolver.updateForNonLiving(state.body, this.bodyStack, ItemDisplayContext.NONE, entity);
        FuelPortModels.extract(entity, this.itemModelResolver, state.fuelPort);
        this.itemModelResolver.updateForNonLiving(state.steering, this.steeringStack, ItemDisplayContext.NONE, entity);
    }

    @Override
    public void submit(BoatState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        int light = state.lightCoords;
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, -state.yaw);
        // Yana yatma + bas kalkma (orijinal AbstractBoatRenderer)
        pose.rotateDegrees(Axis.ZP, state.turnNormal * state.speedNormal * -15.0F);
        pose.rotateDegrees(Axis.XP, -8.0F * Math.min(1.0F, state.speedNormal));
        // Govde konumu (ayar dosyasi): konum, olcek, modelin ortasi (0.5) + aks yuksekligi
        double[] t = this.properties.getBodyTranslate();
        pose.translate((float) t[0], (float) t[1], (float) t[2]);
        float scale = (float) this.properties.getBodyScale();
        pose.scale(scale, scale, scale);
        pose.translate(0.0F, 0.5F + (float) (this.properties.getAxleOffset() * 0.0625), 0.0F);
        state.body.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        FuelPortModels.submit(state.fuelPort, pose, collector, state.lightCoords);

        // Direksiyon (orijinal SpeedBoatRenderer)
        pose.pushPose();
        pose.translate(0.0F, 0.215F, -0.125F);
        pose.rotateDegrees(Axis.XP, -45.0F);
        pose.translate(0.0F, 0.02F, 0.0F);
        pose.rotateDegrees(Axis.YP, SteeringTurn.degrees(state.wheelAngle, 15.0F));
        state.steering.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
        pose.popPose();
    }
}