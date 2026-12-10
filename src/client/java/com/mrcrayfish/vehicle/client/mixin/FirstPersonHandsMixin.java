package com.mrcrayfish.vehicle.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.client.NozzleClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Birinci sahista elde pompa tabancasi (orijinal FuelingHandler#onRenderHand): ana el cizimi iptal, yerine tabanca
 * (translate(+-0.65, -0.27, -0.72), X 45 derece). Dolum sirasinda el yukari kalkip hafifce sallanir (translate(0, 0.35 + sin, -0.2), X -25).
 * Kol/esya cizilmez; ikinci el normal cizilir. (Birinci sahis KOL modeli degil: sadece tabanca.)
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsMixin {
    @Unique
    private final ItemStackRenderState vehicle$nozzle = new ItemStackRenderState();

    @Inject(method = "submitHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState;)V",
            at = @At("HEAD"))
    private void vehicle$drawNozzle(float partialTick, PoseStack pose, SubmitNodeCollector collector, PlayerRenderState playerState,
                                    FirstPersonHandsAndItemsRenderState handsState, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !NozzleClient.holds(mc.player.getId())) {
            return;
        }
        NozzleClient.resolve(this.vehicle$nozzle, mc.level, mc.player == null ? -1 : NozzleClient.holderPaint(mc.level, mc.player.getId()));
        int handOffset = mc.player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        pose.pushPose();
        if (NozzleClient.isFueling()) {
            double offset = NozzleClient.fuelingBob(partialTick);
            pose.translate(0.0F, (float) (0.35 + offset), -0.2F);
            pose.rotateDegrees(Axis.XP, -25.0F);
        }
        pose.translate(handOffset * 0.65F, -0.27F, -0.72F);
        pose.rotateDegrees(Axis.XP, 45.0F);
        this.vehicle$nozzle.submit(pose, collector, playerState.avatarRenderState.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
        // Orijinal: ana el iptal; sadece ikinci el cizilir
        handsState.handRenderSelection = FirstPersonHandsAndItemsRenderState.HandRenderSelection.RENDER_OFF_HAND_ONLY;
    }
}
