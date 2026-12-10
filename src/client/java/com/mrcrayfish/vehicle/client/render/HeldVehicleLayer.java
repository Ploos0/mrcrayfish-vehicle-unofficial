package com.mrcrayfish.vehicle.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.client.HeldVehicleClient;
import com.mrcrayfish.vehicle.entity.VehicleEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Oyuncunun kucagindaki (basinin ustundeki) araci cizer, ucuncu sahis gorunumde ve diger oyunculara (ADIM 13).
 * Orijinal LayerHeldVehicle'in donusum zinciri BIREBIR; arac, kendi cizicisiyle (GoKartRenderer vb.) cizilir.
 * Birinci sahista oyuncu modeli cizilmedigi icin bu katman da gorunmez (orijinalde de boyle; birinci sahis kol modeli YOK).
 */
public class HeldVehicleLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final CameraRenderState NO_CAMERA = new CameraRenderState();

    public HeldVehicleLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Entity entity = mc.level.getEntity(state.id);
        if (!(entity instanceof Player player)) {
            return;
        }
        VehicleEntity vehicle = HeldVehicleClient.getVehicle(player);
        if (vehicle == null) {
            return;
        }
        float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        // Sahte arac oyuncunun yerinde dursun (isik hesabi icin), yonu sabit 0 (yon asagidaki donusumlerle verilir)
        vehicle.setPos(player.getX(), player.getY() + 2.0, player.getZ());
        vehicle.setYRot(0.0F);
        vehicle.yRotO = 0.0F;

        EntityRenderer<VehicleEntity, EntityRenderState> renderer =
                (EntityRenderer<VehicleEntity, EntityRenderState>) (EntityRenderer<?, ?>) mc.getEntityRenderDispatcher().getRenderer(vehicle);
        EntityRenderState vehicleState = renderer.createRenderState(vehicle, partialTick);
        vehicleState.lightCoords = light;
        vehicleState.nameTag = null;

        pose.pushPose();
        float progress = HeldVehicleClient.getProgress(player, partialTick);
        float halfWidth = vehicle.getBbWidth() / 2.0F;
        pose.translate(0.0F, 1.0F - progress, (float) (-0.5F * Math.sin(Math.PI * progress)) - halfWidth * (1.0F - progress));
        double[] held = vehicle.getProperties() != null ? vehicle.getProperties().getHeldOffset() : new double[]{0, 0, 0};
        pose.translate(held[0] * 0.0625, held[1] * 0.0625, held[2] * 0.0625);
        pose.rotateDegrees(Axis.XP, 180.0F);
        pose.rotateDegrees(Axis.YP, -90.0F);
        pose.translate(0.0F, state.isCrouching ? 0.3125F : 0.5625F, 0.0F);
        renderer.submit(vehicleState, pose, collector, NO_CAMERA);
        pose.popPose();
    }
}
