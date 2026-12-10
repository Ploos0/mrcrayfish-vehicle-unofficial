package com.mrcrayfish.vehicle.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mrcrayfish.vehicle.client.CrackContext;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ADIM 50, orijinal RenderUtil#renderDamagedVehicleModel: hasar asamasina gore (1..9) govde modelinin ustune blok kirma catlak
 * dokusu (destroy_stage_N) cizilir. 26.3'te ayni govde kareleri crumbling cizim turuyle (SheetedDecalTextureGenerator) tekrar cizilir.
 */
@Mixin(ItemStackRenderState.LayerRenderState.class)
public abstract class CrackLayerMixin {
    @Shadow
    @Final
    ItemStackRenderState this$0;
    @Shadow
    private ItemQuads quads;

    @Inject(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitItem(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;III[ILnet/minecraft/client/resources/model/geometry/ItemQuads;Lnet/minecraft/client/renderer/item/ItemStackRenderState$FoilType;)V",
            shift = At.Shift.AFTER))
    private void vehicle$cracks(PoseStack pose, SubmitNodeCollector collector, int light, int overlay, int outline, CallbackInfo ci) {
        int stage = CrackContext.stage;
        if (stage <= 0 || this.this$0 != CrackContext.body) {
            return;
        }
        Identifier texture = Identifier.withDefaultNamespace("textures/block/destroy_stage_" + (Math.min(stage, 10) - 1) + ".png");
        ItemQuads q = this.quads;
        collector.submitCustomGeometry(pose, RenderTypes.crumbling(texture), (Pose, consumer) -> {
            VertexConsumer wrapped = new SheetedDecalTextureGenerator(consumer, Pose, 1.0F);
            QuadInstance inst = new QuadInstance();
            inst.setColor(-1);
            inst.setLightCoords(light);
            inst.setOverlayCoords(OverlayTexture.NO_OVERLAY);
            for (BakedQuad quad : q.all()) {
                wrapped.putBakedQuad(Pose, quad, inst);
            }
        });
    }
}
