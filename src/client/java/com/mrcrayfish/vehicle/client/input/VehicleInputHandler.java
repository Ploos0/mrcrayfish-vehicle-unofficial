package com.mrcrayfish.vehicle.client.input;

import com.mrcrayfish.vehicle.common.VehiclePackets;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Surucunun klavyesini (W/S/A/D = oyunun yurume tuslari) araca iletir.
 * Orijinal: VehicleHelper.getAccelerationDirection / getTurnDirection (Controllable/gamepad destegi sonra).
 */
public final class VehicleInputHandler {
    private static com.mrcrayfish.vehicle.entity.LandVehicleEntity lastDriftVehicle;
    private static float lastDriftSent;
    private static float lastPlaneTurnSent;
    private static Entity lastRidden;

    private VehicleInputHandler() {}

    /**
     * ADIM 49d/50: araca binince bakis aracin onune doner. ADIM 50: istemci tick'ini beklemeden, binildigi KAREDE
     * (CameraMixin her karede cagirir) uygulanir -> gecikme yok.
     */
    public static void applyMountYaw(LocalPlayer player) {
        Entity vehicle = player.getVehicle();
        Entity ridden = vehicle instanceof com.mrcrayfish.vehicle.entity.VehicleEntity ? vehicle : null;
        if (ridden != null && ridden != lastRidden) {
            float yaw = ridden.getYRot();
            player.setYRot(yaw);
            player.yRotO = yaw;
            player.setYHeadRot(yaw);
        }
        lastRidden = ridden;
    }

    public static void onClientTick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null) {
            return;
        }
        Entity vehicle = player.getVehicle();
        applyMountYaw(player);
        // Tur 1: C = bir sonraki bos koltuga gec (orijinal InputHandler + MessageCycleSeats). Her basista bir kez.
        // Tur 4: Sol Ctrl = romorku bagla / ayir (orijinal InputHandler + MessageHitchTrailer)
        while (ModKeys.HITCH_TRAILER.consumeClick()) {
            if (vehicle instanceof com.mrcrayfish.vehicle.entity.VehicleEntity towing && towing.canTowTrailer()) {
                ClientPlayNetworking.send(new VehiclePackets.HitchTrailerPayload(towing.getTrailer() == null));
            }
        }
        while (ModKeys.CYCLE_SEATS.consumeClick()) {
            if (vehicle instanceof com.mrcrayfish.vehicle.entity.VehicleEntity) {
                ClientPlayNetworking.send(new VehiclePackets.CycleSeatsPayload());
            }
        }
        if (vehicle instanceof PoweredVehicleEntity powered && powered.getControllingPassenger() == player) {
            Options options = client.options;
            powered.setDriverInput(
                    options.keyUp.isDown(),
                    options.keyDown.isDown(),
                    options.keyLeft.isDown(),
                    options.keyRight.isDown());
            powered.wheelieInput = options.keySprint.isDown(); // ADIM 51e: elle on kaldirma (Sol Ctrl)
            // Drift (orijinal VehicleHelper#isDrifting: Bosluk). Ek aci degisince sunucuya bildirilir (herkes gorsun).
            if (powered instanceof com.mrcrayfish.vehicle.entity.LandVehicleEntity land) {
                land.setDriftInput(options.keyJump.isDown());
                if (land != lastDriftVehicle) {
                    lastDriftVehicle = land;
                    lastDriftSent = land.getAdditionalYaw();
                }
                if (Math.abs(land.getAdditionalYaw() - lastDriftSent) > 0.25F
                        || (land.getAdditionalYaw() == 0.0F && lastDriftSent != 0.0F)) {
                    lastDriftSent = land.getAdditionalYaw();
                    ClientPlayNetworking.send(new VehiclePackets.DriftPayload(lastDriftSent));
                }
            }
            // Tur 4: ucak burun yukari (Bosluk) / asagi (Sprint). Orijinal VehicleHelper#getFlapDirection.
            if (powered instanceof com.mrcrayfish.vehicle.entity.PlaneEntity plane) {
                plane.setFlapDirection(com.mrcrayfish.vehicle.entity.PlaneEntity.FlapDirection.fromInput(
                        options.keyJump.isDown(), options.keySprint.isDown()));
                if (Math.abs(plane.turnAngle - lastPlaneTurnSent) > 0.25F || (plane.turnAngle == 0.0F && lastPlaneTurnSent != 0.0F)) {
                    lastPlaneTurnSent = plane.turnAngle;
                    ClientPlayNetworking.send(new VehiclePackets.PlaneTurnPayload(lastPlaneTurnSent));
                }
            }
            // Kamera aracin donusunu takip eder (orijinaldeki gibi arac donunce bakis da doner)
            // ESC ile duraklayinca da bu tick calisir; eski donus degeri kamerayi sonsuza kadar dondurmesin
            if (com.mrcrayfish.vehicle.VehicleConfig.ROTATE_CAMERA_WITH_VEHICLE && !client.isPaused()) {
                player.setYRot(player.getYRot() + powered.getYawChange());
            }
            // ADIM 50d: bakis araca gore en fazla +-120 derece (VehicleEntity#applyYawToEntity ile ayni sinir), kamera donusunden sonra tek yerde
            if (com.mrcrayfish.vehicle.VehicleConfig.ROTATE_CAMERA_WITH_VEHICLE) {
                float diff = net.minecraft.util.Mth.wrapDegrees(player.getYRot() - player.yBodyRot);
                float clamped = net.minecraft.util.Mth.clamp(diff, -120.0F, 120.0F);
                if (clamped != diff) {
                    player.yRotO += clamped - diff;
                    player.setYRot(player.getYRot() + clamped - diff);
                    player.setYHeadRot(player.getYRot());
                }
            }
            // Tur 1: korna (H). Degisince sunucuya bildir; kendi istemcide aninda ayarla.
            boolean horn = ModKeys.HORN.isDown();
            if (horn != powered.getHorn()) {
                powered.setHorn(horn);
                ClientPlayNetworking.send(new VehiclePackets.HornPayload(horn));
            }
        }
    }
}
