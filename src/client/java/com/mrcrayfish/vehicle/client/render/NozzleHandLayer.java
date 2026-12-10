package com.mrcrayfish.vehicle.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.client.NozzleClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/**
 * Ucuncu sahista (ve baska oyuncularda) elde pompa tabancasi (orijinal FuelingHandler#onModelRenderPost, BIREBIR donusumler).
 * Orijinalde oyuncunun eline giden hortumun ucu da buradaki tabancadir. Elindeki esya gizlenir (PlayerItemInHandMixin).
 */
public class NozzleHandLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private final ItemStackRenderState nozzle = new ItemStackRenderState();

    public NozzleHandLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !NozzleClient.holds(state.id)) {
            return;
        }
        Entity entity = mc.level.getEntity(state.id);
        if (!(entity instanceof Player player)) {
            return;
        }
        NozzleClient.resolve(this.nozzle, mc.level, NozzleClient.holderPaint(mc.level, state.id));
        pose.pushPose();
        if (state.isBaby) {
            pose.translate(0.0F, 0.75F, 0.0F);
            pose.scale(0.5F, 0.5F, 0.5F);
        }
        if (state.isCrouching) {
            pose.translate(0.0F, 0.2F, 0.0F);
        }
        this.getParentModel().translateToHand(state, HumanoidArm.RIGHT, pose);
        pose.rotateDegrees(Axis.XP, 180.0F);
        pose.rotateDegrees(Axis.YP, 180.0F);
        boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
        pose.translate((leftHanded ? -1 : 1) / 16.0F, 0.125F, -0.625F);
        pose.translate(0.0F, -9 * 0.0625F, 5.75F * 0.0625F);
        this.nozzle.submit(pose, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
