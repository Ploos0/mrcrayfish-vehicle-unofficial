package com.mrcrayfish.vehicle.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.client.FuelPortClient;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Orijinal FuelingHandler#onRenderHand: depo kapagini doldururken (bidon) dolumu yapan elin esyasi/kolu yukari kalkip hafifce sallanir:
 * translate(0, 0.35 + sin((sayac + kare)/3)*0.1, -0.2), X -25 derece. (Pompa tabancasinin kendi sallanmasi FirstPersonHandsMixin'de.)
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FuelHandShakeMixin {
    @Unique
    private boolean vehicle$pushed;

    @Inject(method = "submitArmWithItem", at = @At("HEAD"))
    private void vehicle$shakeStart(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState handsState, float a, float b,
                                    InteractionHand hand, float c, ItemStack stack, float d, PoseStack pose,
                                    SubmitNodeCollector collector, int light, CallbackInfo ci) {
        this.vehicle$pushed = false;
        if (FuelPortClient.isFueling() && FuelPortClient.fuelHand() == hand) {
            pose.pushPose();
            this.vehicle$pushed = true;
            double offset = FuelPortClient.fuelingBob(net.minecraft.client.Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
            pose.translate(0.0F, (float) (0.35 + offset), -0.2F);
            pose.rotateDegrees(Axis.XP, -25.0F);
        }
    }

    @Inject(method = "submitArmWithItem", at = @At("RETURN"))
    private void vehicle$shakeEnd(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState handsState, float a, float b,
                                  InteractionHand hand, float c, ItemStack stack, float d, PoseStack pose,
                                  SubmitNodeCollector collector, int light, CallbackInfo ci) {
        if (this.vehicle$pushed) {
            pose.popPose();
            this.vehicle$pushed = false;
        }
    }
}