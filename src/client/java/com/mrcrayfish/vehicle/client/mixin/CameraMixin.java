package com.mrcrayfish.vehicle.client.mixin;

import com.mrcrayfish.vehicle.entity.PlaneEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ucak 1. sahis kamerasi (SORUNLAR 23d). ORIJINALDE YOK (yeni ozellik): ucak yana yatarken / burnu egilirken ucak cizicisi ve pilotun
 * modeli (AvatarRendererMixin) aracin 0.5 blok ustundeki nokta etrafinda doner; kamera ise donmediginden ucagin govdesinin icine
 * giriyordu. Burada kamera konumu AYNI donme ile tasinir ve gorus ucagin yatisiyla birlikte yana yatar (burun egimi gorusu dondurmez,
 * oyuncunun kendi bakisi korunur).
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private Entity entity;
    @Shadow
    private Vec3 position;
    @Shadow
    private boolean detached;
    @Shadow
    private Quaternionf rotation;
    @Shadow
    private Vector3f forwards;
    @Shadow
    private Vector3f up;
    @Shadow
    private Vector3f left;
    @Shadow
    private int matrixPropertiesDirty;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "alignWithEntity(F)V", at = @At("HEAD"))
    private void vehicle$mountYaw(float partialTick, CallbackInfo ci) {
        if (this.entity instanceof net.minecraft.client.player.LocalPlayer player) {
            com.mrcrayfish.vehicle.client.input.VehicleInputHandler.applyMountYaw(player);
        }
    }

    /**
     * ADIM 51h (kullanici istedi, ORIJINALDE YOK): motosiklet on kaldirinca 1. sahis kamera de arka aks etrafinda
     * motorla (ve 3. sahis oyuncu modeliyle, AvatarRendererMixin) ayni -30 derece * sahlanma ile arkaya yatar.
     */
    @Inject(method = "alignWithEntity(F)V", at = @At("TAIL"))
    private void vehicle$wheelieCamera(float partialTick, CallbackInfo ci) {
        if (this.detached || this.entity == null || this.entity != Minecraft.getInstance().player) {
            return;
        }
        if (!(this.entity.getVehicle() instanceof com.mrcrayfish.vehicle.entity.PoweredVehicleEntity bike) || !bike.canWheelie()
                || bike.getProperties() == null) {
            return;
        }
        float wheelie = bike.getWheelieProgress(partialTick);
        if (wheelie <= 0.0F) {
            return;
        }
        float angle = (float) Math.toRadians(-30.0F * wheelie);
        float yaw = (float) Math.toRadians(bike.getRenderYaw(partialTick));
        float rearZ = (float) (bike.getProperties().getRearAxle() * bike.getProperties().getBodyScale() / 16.0);
        Vec3 pos = bike.getPosition(partialTick);
        Vector3f v = new Vector3f((float) (this.position.x - pos.x), (float) (this.position.y - pos.y), (float) (this.position.z - pos.z));
        v.rotateY(yaw);
        v.z -= rearZ;
        v.rotateX(angle);
        v.z += rearZ;
        v.rotateY(-yaw);
        this.setPosition(new Vec3(pos.x + v.x, pos.y + v.y, pos.z + v.z));
        Quaternionf q = new Quaternionf().rotateY(-yaw).rotateX(angle).rotateY(yaw);
        this.rotation.premul(q);
        q.transform(this.forwards);
        q.transform(this.up);
        q.transform(this.left);
        this.matrixPropertiesDirty |= 3;
    }

    /** Su araclari 1. sahis: kamera teknenin yana yatma + bas kalkma hareketiyle (cizici ile ayni aci/sira) birlikte doner. */
    @Inject(method = "alignWithEntity(F)V", at = @At("TAIL"))
    private void vehicle$boatCamera(float partialTick, CallbackInfo ci) {
        if (this.detached || this.entity == null || this.entity != Minecraft.getInstance().player) {
            return;
        }
        if (!(this.entity.getVehicle() instanceof com.mrcrayfish.vehicle.entity.BoatEntity boat)) {
            return;
        }
        float roll = boat.getTiltRoll(partialTick);
        float pitch = boat.getTiltPitch(partialTick);
        if (roll == 0.0F && pitch == 0.0F) {
            return;
        }
        float yaw = (float) Math.toRadians(boat.getRenderYaw(partialTick));
        float rz = (float) Math.toRadians(roll);
        float rx = (float) Math.toRadians(pitch);
        Vec3 pos = boat.getPosition(partialTick);
        Vector3f v = new Vector3f((float) (this.position.x - pos.x), (float) (this.position.y - pos.y), (float) (this.position.z - pos.z));
        v.rotateY(yaw);
        v.rotateX(rx);
        v.rotateZ(rz);
        v.rotateY(-yaw);
        this.setPosition(new Vec3(pos.x + v.x, pos.y + v.y, pos.z + v.z));
        Quaternionf q = new Quaternionf().rotateY(-yaw).rotateZ(rz).rotateX(rx).rotateY(yaw);
        this.rotation.premul(q);
        q.transform(this.forwards);
        q.transform(this.up);
        q.transform(this.left);
        this.matrixPropertiesDirty |= 3;
    }

    @Inject(method = "alignWithEntity(F)V", at = @At("TAIL"))
    private void vehicle$planeCamera(float partialTick, CallbackInfo ci) {
        if (this.detached || this.entity == null || this.entity != Minecraft.getInstance().player) {
            return;
        }
        if (!(this.entity.getVehicle() instanceof PlaneEntity plane)) {
            return;
        }
        float pitch = plane.prevBodyRotationX + (plane.bodyRotationX - plane.prevBodyRotationX) * partialTick;
        float roll = plane.prevBodyRotationZ + (plane.bodyRotationZ - plane.prevBodyRotationZ) * partialTick;
        if (pitch == 0.0F && roll == 0.0F) {
            return;
        }
        float yaw = (float) Math.toRadians(plane.getRenderYaw(partialTick));
        Vec3 planePos = plane.getPosition(partialTick);

        // Kamera konumu: ucak cizicisiyle ayni donusum (yaw -> pivot (0, 0.5, 0) -> X(-pitch), Z(-roll) -> geri)
        Vector3f v = new Vector3f((float) (this.position.x - planePos.x), (float) (this.position.y - planePos.y),
                (float) (this.position.z - planePos.z));
        v.rotateY(yaw);
        v.y -= 0.5F;
        v.rotateZ((float) Math.toRadians(-roll));
        v.rotateX((float) Math.toRadians(-pitch));
        v.y += 0.5F;
        v.rotateY(-yaw);
        this.setPosition(new Vec3(planePos.x + v.x, planePos.y + v.y, planePos.z + v.z));

        // Gorus: ucagin yatisi (dunya uzayinda, ucagin yonune gore) kameraya uygulanir
        Quaternionf q = new Quaternionf().rotateY(-yaw).rotateZ((float) Math.toRadians(-roll)).rotateY(yaw);
        this.rotation.premul(q);
        q.transform(this.forwards);
        q.transform(this.up);
        q.transform(this.left);
        this.matrixPropertiesDirty |= 3;
    }
}
