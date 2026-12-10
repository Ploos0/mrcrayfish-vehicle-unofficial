package com.mrcrayfish.vehicle.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.client.render.vehicle.BikeRenderer;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import com.mrcrayfish.vehicle.entity.vehicle.DirtBikeEntity;
import com.mrcrayfish.vehicle.entity.vehicle.MiniBikeEntity;
import com.mrcrayfish.vehicle.entity.vehicle.MopedEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Motosiklet surucusunun yana yatmasi (ADIM 16). Orijinal MopedRenderer/MiniBikeRenderer/DirtBikeRenderer#applyPlayerRender:
 * oyuncu da aracla birlikte yana yatar. Burada arac cizicisiyle AYNI aci, aracin yere basan noktasi etrafinda uygulanir
 * (oyuncu aracin ustunde durdugu icin ayni donme ekseni).
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
            at = @At("HEAD"))
    private void vehicle$leanWithBike(AvatarRenderState state, PoseStack pose, float bodyRot, float scale, CallbackInfo ci) {
        if (!state.isPassenger || Minecraft.getInstance().level == null) {
            return;
        }
        Entity entity = Minecraft.getInstance().level.getEntity(state.id);
        if (!(entity instanceof Player player)) {
            return;
        }
        Entity vehicle = player.getVehicle();
        if (vehicle instanceof com.mrcrayfish.vehicle.entity.PlaneEntity plane) {
            // Tur 4: orijinal SportsPlaneRenderer#applyPlayerRender: pilot ucakla birlikte yatar/burun egilir.
            // Donme noktasi ucak cizicisiyle ayni (aracin 0.5 blok ustu), ayni siralama ve acilar.
            float pt = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
            float pitch = plane.prevBodyRotationX + (plane.bodyRotationX - plane.prevBodyRotationX) * pt;
            float roll = plane.prevBodyRotationZ + (plane.bodyRotationZ - plane.prevBodyRotationZ) * pt;
            Vec3 d = plane.getPosition(pt).subtract(player.getPosition(pt));
            float planeYaw = plane.getRenderYaw(pt);
            pose.translate((float) d.x, (float) d.y, (float) d.z);
            pose.rotateDegrees(Axis.YP, -planeYaw);
            pose.translate(0.0F, 0.5F, 0.0F);
            pose.rotateDegrees(Axis.XP, -pitch);
            pose.rotateDegrees(Axis.ZP, -roll);
            pose.translate(0.0F, -0.5F, 0.0F);
            pose.rotateDegrees(Axis.YP, planeYaw);
            pose.translate((float) -d.x, (float) -d.y, (float) -d.z);
            return;
        }
        if (vehicle instanceof com.mrcrayfish.vehicle.entity.BoatEntity boat) {
            // Su araclari: yolcu, teknenin yana yatma + bas kalkma hareketiyle (cizici ile ayni aci/sira) birlikte doner
            float bpt = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
            float roll = boat.getTiltRoll(bpt);
            float pitch = boat.getTiltPitch(bpt);
            if (roll == 0.0F && pitch == 0.0F) {
                return;
            }
            Vec3 bd = boat.getPosition(bpt).subtract(player.getPosition(bpt));
            float byaw = boat.getRenderYaw(bpt);
            pose.translate((float) bd.x, (float) bd.y, (float) bd.z);
            pose.rotateDegrees(Axis.YP, -byaw);
            pose.rotateDegrees(Axis.ZP, roll);
            pose.rotateDegrees(Axis.XP, pitch);
            pose.rotateDegrees(Axis.YP, byaw);
            pose.translate((float) -bd.x, (float) -bd.y, (float) -bd.z);
            return;
        }
        if (!(vehicle instanceof MopedEntity || vehicle instanceof MiniBikeEntity || vehicle instanceof DirtBikeEntity)) {
            return;
        }
        PoweredVehicleEntity bike = (PoweredVehicleEntity) vehicle;
        float pt = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float lean = BikeRenderer.leanDegrees(bike, pt);
        float wheelie = bike.canWheelie() ? bike.getWheelieProgress(pt) : 0.0F; // Tur 2: sahlanma
        if (lean == 0.0F && wheelie <= 0.0F) {
            return;
        }
        Vec3 delta = bike.getPosition(pt).subtract(player.getPosition(pt));
        float yaw = bike.getRenderYaw(pt);
        pose.translate((float) delta.x, (float) delta.y, (float) delta.z);
        pose.rotateDegrees(Axis.YP, -yaw);
        pose.rotateDegrees(Axis.ZP, lean);
        if (wheelie > 0.0F && bike.getProperties() != null) {
            // Orijinal PlayerModelHandler#applyWheelieTransformations: arac ile ayni nokta (arka aks, yer) etrafinda -30 derece
            float rearZ = (float) (bike.getProperties().getRearAxle() * bike.getProperties().getBodyScale() / 16.0);
            pose.translate(0.0F, 0.0F, rearZ);
            pose.rotateDegrees(Axis.XP, -30.0F * wheelie);
            pose.translate(0.0F, 0.0F, -rearZ);
        }
        pose.rotateDegrees(Axis.YP, yaw);
        pose.translate((float) -delta.x, (float) -delta.y, (float) -delta.z);
    }
}