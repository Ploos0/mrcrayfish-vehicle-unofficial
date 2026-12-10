package com.mrcrayfish.vehicle.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.client.VehicleShakeHolder;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ADIM 49d, orijinal EntityVehicleRenderer#setupBreakAnimation: vurulan arac sallanir. Aci durumdan (extractEntity) okunur;
 * cizim sirasinda aracin KENDI ekseni (yon donusu arasinda) etrafinda dondurulur.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class VehicleShakeDispatcherMixin {
    @Inject(method = "extractEntity", at = @At("RETURN"))
    private <E extends Entity> void vehicle$extractShake(E entity, float partialTick, CallbackInfoReturnable<EntityRenderState> cir) {
        if (entity instanceof VehicleEntity vehicle && cir.getReturnValue() instanceof VehicleShakeHolder holder) {
            float yaw = vehicle instanceof PoweredVehicleEntity powered
                    ? powered.getRenderYaw(partialTick) : Mth.rotLerp(partialTick, vehicle.yRotO, vehicle.getYRot());
            holder.vehicle$setShake(vehicle.getHitShakeAngle(partialTick), yaw);
            holder.vehicle$setCrack(vehicle.getDestroyedStage());
            // ADIM 50c: cekme cubugu (orijinal AbstractVehicleRenderer#setupTransformsAndRender: canTowTrailer ise tow_bar modeli)
            if (vehicle.canTowTrailer() && vehicle.getProperties() != null) {
                net.minecraft.world.item.ItemStack bar = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK);
                bar.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, com.mrcrayfish.vehicle.VehicleMod.id("tow_bar"));
                net.minecraft.client.Minecraft.getInstance().getItemModelResolver().updateForNonLiving(holder.vehicle$towBarModel(), bar,
                        net.minecraft.world.item.ItemDisplayContext.NONE, vehicle);
                holder.vehicle$setTowBar(vehicle.getProperties().getTowBar());
            } else {
                holder.vehicle$setTowBar(null);
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Redirect(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
    private void vehicle$shake(EntityRenderer renderer, EntityRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        com.mrcrayfish.vehicle.client.CrackContext.begin(state, state instanceof VehicleShakeHolder h ? h.vehicle$getCrack() : 0);
        try {
            this.vehicle$submitShaken(renderer, state, pose, collector, camera);
        } finally {
            com.mrcrayfish.vehicle.client.CrackContext.end();
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void vehicle$submitShaken(EntityRenderer renderer, EntityRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state instanceof VehicleShakeHolder tb && tb.vehicle$getTowBar() != null) {
            double[] t = tb.vehicle$getTowBar();
            pose.pushPose();
            pose.rotateDegrees(Axis.YP, -tb.vehicle$getShakeYaw());
            pose.rotateDegrees(Axis.YP, 180.0F);
            pose.translate((float) (t[0] * 0.0625), (float) (t[1] * 0.0625 + 0.5), (float) (-t[2] * 0.0625));
            tb.vehicle$towBarModel().submit(pose, collector, state.lightCoords, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        float shake = state instanceof VehicleShakeHolder holder ? holder.vehicle$getShake() : 0.0F;
        if (shake != 0.0F) {
            float yaw = ((VehicleShakeHolder) state).vehicle$getShakeYaw();
            pose.pushPose();
            pose.rotateDegrees(Axis.YP, -yaw);
            pose.rotateDegrees(Axis.ZP, shake);
            pose.rotateDegrees(Axis.YP, yaw);
            renderer.submit(state, pose, collector, camera);
            pose.popPose();
        } else {
            renderer.submit(state, pose, collector, camera);
        }
    }
}