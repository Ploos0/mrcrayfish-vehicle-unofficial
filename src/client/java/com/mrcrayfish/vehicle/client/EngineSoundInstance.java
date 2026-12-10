package com.mrcrayfish.vehicle.client;

import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * Motor sesi (donguli). Orijinal MovingSoundVehicle / MovingSoundVehicleRiding mantigi:
 *  - ses: surucu var ve motor calisiyorsa 1.0, yoksa 0.0
 *  - perde: min + (max - min) * |hiz / azami hiz|
 * Fark: orijinalde surucu icin ayri "goreli" ses vardi; burada tek, konumlu ses (araca bagli) kullaniliyor.
 */
public class EngineSoundInstance extends AbstractTickableSoundInstance {
    private final PoweredVehicleEntity vehicle;

    public EngineSoundInstance(PoweredVehicleEntity vehicle, SoundEvent sound) {
        super(sound, SoundSource.NEUTRAL, RandomSource.create());
        this.vehicle = vehicle;
        this.looping = true;
        this.delay = 0;
        // Ses 0 ile baslarsa Minecraft sesi hic baslatmaz; orijinalde de 0.001 ile baslar.
        this.volume = 0.001F;
        this.pitch = vehicle.getMinEnginePitch();
        this.syncPosition();
    }

    private void syncPosition() {
        this.x = this.vehicle.getX();
        this.y = this.vehicle.getY();
        this.z = this.vehicle.getZ();
    }

    @Override
    public void tick() {
        if (this.vehicle.isRemoved()) {
            this.stop();
            return;
        }
        this.syncPosition();
        boolean running = this.vehicle.getControllingPassenger() != null && this.vehicle.isEnginePowered();
        this.volume = running ? 1.0F : 0.001F;
        float actualSpeed = this.vehicle.currentSpeed / Math.max(1.0F, this.vehicle.getActualMaxSpeed());
        float min = this.vehicle.getMinEnginePitch();
        this.pitch = min + (this.vehicle.getMaxEnginePitch() - min) * Math.abs(actualSpeed);
    }
}
