package com.mrcrayfish.vehicle.client;

import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** YENI OZELLIK: kapagi acik arac hareket ederken depo girisinden yakit damlar (damla gorunumu: vanilla bal damlasi). */
public final class FuelLeakClient {
    private FuelLeakClient() {}

    public static void onClientTick(Minecraft mc) {
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof PoweredVehicleEntity vehicle && vehicle.tickCount % 3 == 0 && vehicle.isLeakingFuel()) {
                FuelPortGeometry.Frame port = FuelPortGeometry.portFrame(vehicle, 1.0F);
                Vec3 p = port.position().add(port.normal().scale(0.06));
                mc.level.addParticle(ParticleTypes.FALLING_HONEY, p.x, p.y, p.z, 0.0, 0.0, 0.0);
            }
        }
    }
}
