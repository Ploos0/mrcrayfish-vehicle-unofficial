package com.mrcrayfish.vehicle.client.mixin;

import com.mrcrayfish.vehicle.VehicleConfig;
import com.mrcrayfish.vehicle.entity.VehicleEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ADIM 50f: arac surucusunun bakisi mouse ile cevrilirken HEMEN sinirda durur (araca gore en fazla +-120 derece,
 * orijinal applyYawToEntity siniri). Sinir her tick'te degil, mouse hareketi aninda uygulanir -> sinira zorlayinca
 * ileri geri gidip gelme (titreme) olmaz.
 */
@Mixin(Entity.class)
public abstract class HeadLimitMixin {
    @Inject(method = "turn", at = @At("RETURN"))
    private void vehicle$limitHead(double yRot, double xRot, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!(self instanceof net.minecraft.world.entity.player.Player player) || !player.isLocalPlayer() || !(self.getVehicle() instanceof VehicleEntity) || !VehicleConfig.ROTATE_CAMERA_WITH_VEHICLE) {
            return;
        }
        float diff = Mth.wrapDegrees(self.getYRot() - player.yBodyRot);
        float clamped = Mth.clamp(diff, -120.0F, 120.0F);
        if (clamped != diff) {
            float fix = clamped - diff;
            self.setYRot(self.getYRot() + fix);
            self.yRotO += fix;
            self.setYHeadRot(self.getYRot());
        }
    }
}