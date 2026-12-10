package com.mrcrayfish.vehicle.client.mixin;

import com.mrcrayfish.vehicle.client.FuelPortClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Orijinal EntityRayTracer#onMouseEvent (sag tik iptali): depo kapagina bakarken sag tik normal kullanimi (binme vb.) iptal eder;
 * dolum surerken vanilla'nin basili tutma tekrarlari da yutulur. Mantik FuelPortClient#onUseKey'de.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftUseMixin {
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void vehicle$fuelPortClick(CallbackInfo ci) {
        if (FuelPortClient.onUseKey((Minecraft) (Object) this) || com.mrcrayfish.vehicle.client.TrailerClient.onUseKey((Minecraft) (Object) this)) {
            ci.cancel();
        }
    }
}