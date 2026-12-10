package com.mrcrayfish.vehicle.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mrcrayfish.vehicle.client.NozzleClient;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Orijinal FuelingHandler#onRenderThirdPerson (RenderItemEvent.Held.Pre iptal): pompa tabancasi tutan oyuncunun elindeki
 * esya ucuncu sahista cizilmez (elde zaten tabanca var).
 */
@Mixin(PlayerItemInHandLayer.class)
public abstract class PlayerItemInHandLayerMixin {
    @Inject(method = "submitArmWithItem(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V",
            at = @At("HEAD"), cancellable = true)
    private void vehicle$hideItemWhileFueling(AvatarRenderState state, ItemStackRenderState itemState, ItemStack stack, HumanoidArm arm,
                                              PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        if (NozzleClient.holds(state.id)) {
            ci.cancel();
        }
    }
}
