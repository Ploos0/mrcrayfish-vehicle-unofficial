package com.mrcrayfish.vehicle.client.mixin;

import com.mrcrayfish.vehicle.client.render.vehicle.SteeringTurn;
import com.mrcrayfish.vehicle.entity.vehicle.AtvEntity;
import com.mrcrayfish.vehicle.entity.vehicle.AluminumBoatEntity;
import com.mrcrayfish.vehicle.entity.vehicle.BumperCarEntity;
import com.mrcrayfish.vehicle.entity.vehicle.DirtBikeEntity;
import com.mrcrayfish.vehicle.entity.vehicle.MiniBikeEntity;
import com.mrcrayfish.vehicle.entity.vehicle.MopedEntity;
import com.mrcrayfish.vehicle.entity.vehicle.LawnMowerEntity;
import com.mrcrayfish.vehicle.entity.vehicle.MiniBusEntity;
import com.mrcrayfish.vehicle.entity.vehicle.ShoppingCartEntity;
import com.mrcrayfish.vehicle.entity.vehicle.TractorEntity;
import com.mrcrayfish.vehicle.entity.vehicle.JetSkiEntity;
import com.mrcrayfish.vehicle.entity.vehicle.SpeedBoatEntity;
import com.mrcrayfish.vehicle.entity.vehicle.DuneBuggyEntity;
import com.mrcrayfish.vehicle.entity.vehicle.GoKartEntity;
import com.mrcrayfish.vehicle.entity.vehicle.GolfCartEntity;
import com.mrcrayfish.vehicle.entity.vehicle.OffRoaderEntity;
import com.mrcrayfish.vehicle.entity.vehicle.SmartCarEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import com.mrcrayfish.vehicle.client.HeldVehicleClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Oyuncu pozu (orijinal: Obfuscate PlayerModelEvent.SetupAngles.Post + <Arac>Renderer#applyPlayerModel, BIREBIR degerler).
 * Fabric'te bu olay yok; vanilla PlayerModel#setupAnim'in SONUNA eklenir.
 * Go-kart: bacaklar one, kollar direksiyona. ATV: surucu gidonda, yolcu kollari yanda.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void vehicle$applyVehiclePose(AvatarRenderState state, CallbackInfo ci) {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        Entity player = Minecraft.getInstance().level.getEntity(state.id);
        if (player == null) {
            return;
        }
        PlayerModel model = (PlayerModel) (Object) this;
        if (player instanceof Player p) {
            // ADIM 13: arac kucaktayken kollar yukarida (orijinal HeldVehicleHandler#onSetupAngles)
            float progress = HeldVehicleClient.getProgress(p, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
            if (progress > 0.0F) {
                applyHeldVehiclePose(model, progress, state.isCrouching);
            }
        }
        if (player instanceof Player p2 && com.mrcrayfish.vehicle.client.NozzleClient.holds(p2.getId())) {
            // Orijinal FuelingHandler#applyFuelingPose: pompa tabancasi tutan oyuncunun ana kolu -20 derece one (baska poz uygulanmaz)
            if (p2.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) {
                model.rightArm.xRot = (float) Math.toRadians(-20.0);
                model.rightArm.yRot = 0.0F;
                model.rightArm.zRot = 0.0F;
            } else {
                model.leftArm.xRot = (float) Math.toRadians(-20.0);
                model.leftArm.yRot = 0.0F;
                model.leftArm.zRot = 0.0F;
            }
            return;
        }
        if (player instanceof Player sprayer && sprayer.getVehicle() == null) {
            // Orijinal SprayCanHandler#applySprayCanPose: sprey tutan kol bakis yonune kalkar (araca binmisken degil).
            // Orijinal sol elde model.leftArm.copyFrom(head) ile kolun KONUMUNU da basin konumuna tasiyordu (kol govdenin ortasina
            // kayiyordu); burada sag eldeki gibi sadece donus acilari kopyalanir (konum kaymasi alinmadi).
            boolean rightHanded = sprayer.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
            net.minecraft.world.item.ItemStack rightItem = rightHanded ? sprayer.getMainHandItem() : sprayer.getOffhandItem();
            net.minecraft.world.item.ItemStack leftItem = rightHanded ? sprayer.getOffhandItem() : sprayer.getMainHandItem();
            if (rightItem.is(com.mrcrayfish.vehicle.ModItems.SPRAY_CAN)) {
                model.rightArm.xRot = model.head.xRot + (float) Math.toRadians(-80.0);
                model.rightArm.yRot = model.head.yRot;
                model.rightArm.zRot = model.head.zRot;
            }
            if (leftItem.is(com.mrcrayfish.vehicle.ModItems.SPRAY_CAN)) {
                model.leftArm.xRot = model.head.xRot + (float) Math.toRadians(-80.0);
                model.leftArm.yRot = model.head.yRot;
                model.leftArm.zRot = model.head.zRot;
            }
        }
        if (!state.isPassenger) {
            return;
        }
        if (player.getVehicle() instanceof GoKartEntity kart) {
            applyGoKartPose(model, kart);
        } else if (player.getVehicle() instanceof AtvEntity atv) {
            applyAtvPose(model, atv, atv.getControllingPassenger() == player);
        } else if (player.getVehicle() instanceof GolfCartEntity cart) {
            applyGolfCartPose(model, cart, cart.getControllingPassenger() == player);
        } else if (player.getVehicle() instanceof OffRoaderEntity offRoader) {
            applyOffRoaderPose(model, offRoader, offRoader.getSeatIndex(player), offRoader.getControllingPassenger() == player);
        } else if (player.getVehicle() instanceof SmartCarEntity smartCar) {
            applySmartCarPose(model, smartCar);
        } else if (player.getVehicle() instanceof DuneBuggyEntity buggy) {
            applyDuneBuggyPose(model, buggy);
        } else if (player.getVehicle() instanceof AluminumBoatEntity) {
            // Orijinal AluminumBoatRenderer#applyPlayerModel: herkes oturur (bacaklar one)
            model.rightLeg.xRot = (float) Math.toRadians(-85.0);
            model.rightLeg.yRot = (float) Math.toRadians(20.0);
            model.leftLeg.xRot = (float) Math.toRadians(-85.0);
            model.leftLeg.yRot = (float) Math.toRadians(-20.0);
        } else if (player.getVehicle() instanceof SpeedBoatEntity boat) {
            applySpeedBoatPose(model, boat);
        } else if (player.getVehicle() instanceof JetSkiEntity ski) {
            applyJetSkiPose(model, ski, ski.getControllingPassenger() == player);
        } else if (player.getVehicle() instanceof com.mrcrayfish.vehicle.entity.vehicle.SportsPlaneEntity) {
            // Orijinal SportsPlaneRenderer#applyPlayerModel: bacaklar one (kollar yanda)
            setLegs(model, -85.0, 10.0);
        } else if (player.getVehicle() instanceof BumperCarEntity car) {
            setLegs(model, -85.0, 10.0);
            setArms(model, SteeringTurn.arm(car.wheelAngle, 6.0F), -65.0, -7.0);
        } else if (player.getVehicle() instanceof LawnMowerEntity mower) {
            setLegs(model, -65.0, 20.0);
            setArms(model, SteeringTurn.arm(mower.wheelAngle, 6.0F), -55.0, -7.0);
        } else if (player.getVehicle() instanceof TractorEntity tractor) {
            setLegs(model, -75.0, 20.0);
            setArms(model, SteeringTurn.arm(tractor.wheelAngle, 6.0F), -55.0, -10.0);
        } else if (player.getVehicle() instanceof ShoppingCartEntity) {
            // Orijinal ShoppingCartRenderer#applyPlayerModel: kollar sepette, bacaklar one
            model.rightArm.xRot = (float) Math.toRadians(-70.0);
            model.rightArm.yRot = (float) Math.toRadians(5.0);
            model.leftArm.xRot = (float) Math.toRadians(-70.0);
            model.leftArm.yRot = (float) Math.toRadians(-5.0);
            setLegs(model, -90.0, 15.0);
        } else if (player.getVehicle() instanceof MopedEntity moped) {
            setArms(model, SteeringTurn.arm(moped.wheelAngle, 6.0F), -65.0, 5.0);
            model.rightLeg.xRot = (float) Math.toRadians(-62.0);
            model.leftLeg.xRot = (float) Math.toRadians(-62.0);
        } else if (player.getVehicle() instanceof MiniBikeEntity bike) {
            setArms(model, SteeringTurn.arm(bike.wheelAngle, 8.0F), -55.0, 0.0);
            setLegs(model, -65.0, 30.0);
        } else if (player.getVehicle() instanceof DirtBikeEntity dirt) {
            if (dirt.getSeatIndex(player) == 1) {
                // Yolcu: surucunun omuzlarinda
                model.rightArm.xRot = (float) Math.toRadians(-45.0);
                model.rightArm.zRot = (float) Math.toRadians(-10.0);
                model.leftArm.xRot = (float) Math.toRadians(-45.0);
                model.leftArm.zRot = (float) Math.toRadians(10.0);
            } else {
                setArms(model, SteeringTurn.arm(dirt.wheelAngle, 8.0F), -55.0, 0.0);
            }
            setLegs(model, -45.0, 30.0);
        } else if (player.getVehicle() instanceof MiniBusEntity bus) {
            if (bus.getControllingPassenger() == player) {
                setArms(model, SteeringTurn.arm(bus.wheelAngle, 6.0F), -65.0, -7.0);
            }
        }
    }

    /** Ortak: bacaklar (xRot derece, sag yRot; sol ters isaretli). */
    private static void setLegs(PlayerModel model, double xRot, double yRot) {
        model.rightLeg.xRot = (float) Math.toRadians(xRot);
        model.rightLeg.yRot = (float) Math.toRadians(yRot);
        model.leftLeg.xRot = (float) Math.toRadians(xRot);
        model.leftLeg.yRot = (float) Math.toRadians(-yRot);
    }

    /** Ortak: kollar direksiyonda (donus kurali x2); rightYRot sag kolun yRot (derece), sol ters isaretli. */
    private static void setArms(PlayerModel model, float turn, double xRot, double rightYRot) {
        model.rightArm.xRot = (float) Math.toRadians(xRot - turn);
        model.rightArm.yRot = (float) Math.toRadians(rightYRot);
        model.leftArm.xRot = (float) Math.toRadians(xRot + turn);
        model.leftArm.yRot = (float) Math.toRadians(-rightYRot);
    }

    /** Orijinal SpeedBoatRenderer#applyPlayerModel (tek koltuk, surucu). Kol donusu ortak kural (x2). */
    private static void applySpeedBoatPose(PlayerModel model, SpeedBoatEntity boat) {
        model.rightLeg.xRot = (float) Math.toRadians(-85.0);
        model.rightLeg.yRot = (float) Math.toRadians(20.0);
        model.leftLeg.xRot = (float) Math.toRadians(-85.0);
        model.leftLeg.yRot = (float) Math.toRadians(-20.0);
        float turn = SteeringTurn.arm(boat.wheelAngle, 6.0F);
        model.rightArm.xRot = (float) Math.toRadians(-65.0 - turn);
        model.rightArm.yRot = (float) Math.toRadians(-7.0);
        model.leftArm.xRot = (float) Math.toRadians(-65.0 + turn);
        model.leftArm.yRot = (float) Math.toRadians(7.0);
    }

    /** Orijinal JetSkiRenderer#applyPlayerModel: surucu gidonda, yolcu onundekinin belinde. Kol donusu ortak kural (x2). */
    private static void applyJetSkiPose(PlayerModel model, JetSkiEntity ski, boolean driver) {
        if (driver) {
            float turn = SteeringTurn.arm(ski.wheelAngle, 12.0F);
            model.rightArm.xRot = (float) Math.toRadians(-65.0 - turn);
            model.rightArm.yRot = (float) Math.toRadians(15.0);
            model.leftArm.xRot = (float) Math.toRadians(-65.0 + turn);
            model.leftArm.yRot = (float) Math.toRadians(-15.0);
        } else {
            model.rightArm.xRot = (float) Math.toRadians(-55.0);
            model.rightArm.yRot = 0.0F;
            model.leftArm.xRot = (float) Math.toRadians(-55.0);
            model.leftArm.yRot = 0.0F;
        }
        model.rightLeg.xRot = (float) Math.toRadians(-65.0);
        model.rightLeg.yRot = (float) Math.toRadians(30.0);
        model.leftLeg.xRot = (float) Math.toRadians(-65.0);
        model.leftLeg.yRot = (float) Math.toRadians(-30.0);
    }

    /**
     * Orijinal HeldVehicleHandler: iki kol -180 derece (basin ustunde), hafif disa acik; omuz yuksekligi comelince 3, ayakta -0.5.
     * Orijinal y'yi dogrudan (deger * ilerleme) yaziyordu; burada normal yukseklikten yumusak gecis yapilir (ani sicrama olmasin).
     */
    private static void applyHeldVehiclePose(PlayerModel model, float progress, boolean crouching) {
        float armY = crouching ? 3.0F : -0.5F;
        model.rightArm.xRot = (float) Math.toRadians(-180.0F * progress);
        model.rightArm.zRot = (float) Math.toRadians(-5.0F * progress);
        model.rightArm.y = model.rightArm.y + (armY - model.rightArm.y) * progress;
        model.leftArm.xRot = (float) Math.toRadians(-180.0F * progress);
        model.leftArm.zRot = (float) Math.toRadians(5.0F * progress);
        model.leftArm.y = model.leftArm.y + (armY - model.leftArm.y) * progress;
    }

    /** Orijinal DuneBuggyRenderer#applyPlayerModel (tek koltuk, gidon). Kol donusu ortak kural (x2). */
    private static void applyDuneBuggyPose(PlayerModel model, DuneBuggyEntity buggy) {
        float turn = SteeringTurn.arm(buggy.wheelAngle, 8.0F);
        model.rightArm.xRot = (float) Math.toRadians(-50.0 - turn);
        model.leftArm.xRot = (float) Math.toRadians(-50.0 + turn);
        model.rightLeg.xRot = (float) Math.toRadians(-65.0);
        model.rightLeg.yRot = (float) Math.toRadians(30.0);
        model.leftLeg.xRot = (float) Math.toRadians(-65.0);
        model.leftLeg.yRot = (float) Math.toRadians(-30.0);
    }

    /** Orijinal SmartCarRenderer#applyPlayerModel (tek koltuk, surucu). Kol donusu ortak kural (x2). */
    private static void applySmartCarPose(PlayerModel model, SmartCarEntity car) {
        model.rightLeg.xRot = (float) Math.toRadians(-85.0);
        model.rightLeg.yRot = (float) Math.toRadians(10.0);
        model.leftLeg.xRot = (float) Math.toRadians(-85.0);
        model.leftLeg.yRot = (float) Math.toRadians(-10.0);
        float turn = SteeringTurn.arm(car.wheelAngle, 6.0F);
        model.rightArm.xRot = (float) Math.toRadians(-80.0 - turn);
        model.leftArm.xRot = (float) Math.toRadians(-80.0 + turn);
    }

    /**
     * Orijinal OffRoaderRenderer#applyPlayerModel (BIREBIR). Koltuk 0-1 onde oturur (1 = yolcu, sol kol pencerede),
     * koltuk 2 arka kasada AYAKTA, koltuk 3 arkada oturur. Surucunun kollari direksiyonda.
     */
    private static void applyOffRoaderPose(PlayerModel model, OffRoaderEntity car, int index, boolean driver) {
        if (index < 2) {
            model.rightLeg.xRot = (float) Math.toRadians(-80.0);
            model.rightLeg.yRot = (float) Math.toRadians(15.0);
            model.leftLeg.xRot = (float) Math.toRadians(-80.0);
            model.leftLeg.yRot = (float) Math.toRadians(-15.0);
            if (index == 1) {
                model.leftArm.xRot = (float) Math.toRadians(-75.0);
                model.leftArm.yRot = (float) Math.toRadians(-25.0);
                model.leftArm.zRot = 0.0F;
            }
        } else if (index == 3) {
            model.rightLeg.xRot = (float) Math.toRadians(-90.0);
            model.rightLeg.yRot = (float) Math.toRadians(15.0);
            model.leftLeg.xRot = (float) Math.toRadians(-90.0);
            model.leftLeg.yRot = (float) Math.toRadians(-15.0);
            model.rightArm.xRot = (float) Math.toRadians(-75.0);
            model.rightArm.yRot = (float) Math.toRadians(110.0);
            model.rightArm.zRot = 0.0F;
            model.leftArm.xRot = (float) Math.toRadians(-105.0);
            model.leftArm.yRot = (float) Math.toRadians(-20.0);
            model.leftArm.zRot = 0.0F;
        } else {
            model.rightLeg.yRot = 0.0F;
            model.leftLeg.yRot = 0.0F;
            model.rightArm.xRot = (float) Math.toRadians(-10.0);
            model.rightArm.zRot = (float) Math.toRadians(25.0);
            model.leftArm.xRot = (float) Math.toRadians(-80.0);
            model.leftArm.zRot = 0.0F;
            model.leftLeg.xRot = (float) Math.toRadians(-20.0);
            model.rightLeg.xRot = (float) Math.toRadians(20.0);
        }
        if (driver) {
            float turn = SteeringTurn.arm(car.wheelAngle, 6.0F);
            model.rightArm.xRot = (float) Math.toRadians(-65.0 - turn);
            model.rightArm.yRot = (float) Math.toRadians(-7.0);
            model.leftArm.xRot = (float) Math.toRadians(-65.0 + turn);
            model.leftArm.yRot = (float) Math.toRadians(7.0);
        }
    }

    /** Orijinal GolfCartRenderer#applyPlayerModel: herkes oturur (bacaklar one), sadece surucunun kollari direksiyonda. */
    private static void applyGolfCartPose(PlayerModel model, GolfCartEntity cart, boolean driver) {
        model.rightLeg.xRot = (float) Math.toRadians(-80.0);
        model.rightLeg.yRot = (float) Math.toRadians(15.0);
        model.leftLeg.xRot = (float) Math.toRadians(-80.0);
        model.leftLeg.yRot = (float) Math.toRadians(-15.0);
        if (driver) {
            float turn = SteeringTurn.arm(cart.wheelAngle, 6.0F);
            model.rightArm.xRot = (float) Math.toRadians(-65.0 - turn);
            model.rightArm.yRot = (float) Math.toRadians(-7.0);
            model.leftArm.xRot = (float) Math.toRadians(-65.0 + turn);
            model.leftArm.yRot = (float) Math.toRadians(7.0);
        }
    }

    private static void applyGoKartPose(PlayerModel model, GoKartEntity kart) {
        model.rightLeg.xRot = (float) Math.toRadians(-85.0);
        model.rightLeg.yRot = (float) Math.toRadians(10.0);
        model.leftLeg.xRot = (float) Math.toRadians(-85.0);
        model.leftLeg.yRot = (float) Math.toRadians(-10.0);

        float turn = SteeringTurn.arm(kart.wheelAngle, 6.0F);
        model.rightArm.xRot = (float) Math.toRadians(-65.0 - turn);
        model.rightArm.yRot = (float) Math.toRadians(-7.0);
        model.leftArm.xRot = (float) Math.toRadians(-65.0 + turn);
        model.leftArm.yRot = (float) Math.toRadians(7.0);
    }

    /** Orijinal ATVRenderer#applyPlayerModel. */
    private static void applyAtvPose(PlayerModel model, AtvEntity atv, boolean driver) {
        if (!driver) {
            model.rightArm.xRot = (float) Math.toRadians(-20.0);
            model.rightArm.yRot = 0.0F;
            model.rightArm.zRot = (float) Math.toRadians(15.0);
            model.leftArm.xRot = (float) Math.toRadians(-20.0);
            model.leftArm.yRot = 0.0F;
            model.leftArm.zRot = (float) Math.toRadians(-15.0);
            model.rightLeg.xRot = (float) Math.toRadians(-85.0);
            model.rightLeg.yRot = (float) Math.toRadians(30.0);
            model.leftLeg.xRot = (float) Math.toRadians(-85.0);
            model.leftLeg.yRot = (float) Math.toRadians(-30.0);
            return;
        }
        // Orijinal 12; gidon donusu artirildigi icin kollar da daha fazla izler.
        float turn = SteeringTurn.arm(atv.wheelAngle, 12.0F); // orijinal 12, x2 = 24 (DEGISMEDI)
        model.rightArm.xRot = (float) Math.toRadians(-65.0 - turn);
        model.rightArm.yRot = (float) Math.toRadians(15.0);
        model.leftArm.xRot = (float) Math.toRadians(-65.0 + turn);
        model.leftArm.yRot = (float) Math.toRadians(-15.0);
        model.rightLeg.xRot = (float) Math.toRadians(-65.0);
        model.rightLeg.yRot = (float) Math.toRadians(30.0);
        model.leftLeg.xRot = (float) Math.toRadians(-65.0);
        model.leftLeg.yRot = (float) Math.toRadians(-30.0);
    }
}
