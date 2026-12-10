package com.mrcrayfish.vehicle.client.render.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.ModItems;
import com.mrcrayfish.vehicle.client.FuelPortClient;
import com.mrcrayfish.vehicle.client.FuelPortGeometry;
import com.mrcrayfish.vehicle.entity.FuelPortType;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;

import java.util.HashMap;
import java.util.Map;

/**
 * Depo kapagi GORUNUMU (orijinal AbstractPoweredRenderer#renderFuelPort): aracin rengine boyali kapali kapak modeli; oyuncu bu araci
 * doldururken (kapaga nisan alip sag tik basili) acik kapak modeli. Acilma/kapanma sesi orijinal gibi durum degisince bir kez calinir
 * (orijinal VehicleHelper.playSound = arayuz sesi: konumsuz). Konum: ayar dosyasi position.fuelPort, govdeyle ayni donusum zinciri
 * (EngineModels ile ayni sira: konum, -0.5/olcek/+0.5, donus X-Y-Z).
 */
public final class FuelPortModels {
    private FuelPortModels() {}

    private static final Map<String, ItemStack> STACKS = new HashMap<>();

    public static final class State {
        public final ItemStackRenderState model = new ItemStackRenderState();
        public final ItemStackRenderState hole = new ItemStackRenderState();
        public final ItemStackRenderState can = new ItemStackRenderState();
        public final ItemStackRenderState keyHole = new ItemStackRenderState();
        public boolean keyVisible;
        public final ItemStackRenderState key = new ItemStackRenderState();
        public boolean keyInside;
        public boolean visible;
        public boolean open;
        /** 3c: takili bidon: -1 yok, 0 bidon, 1 endustriyel; doluluk yuzdesi (bar). */
        public int canType = -1;
        public int canPercent;
        public String closedItem = "";
        public VehicleProperties properties;
    }

    /** Takili bidonun yukari egimi (derece). */
    private static final float CAN_TILT = 40.0F;
    private static final ItemStack[] CAN_STACKS = new ItemStack[2];

    private static ItemStack canStack(int type) {
        if (CAN_STACKS[type] == null) {
            CAN_STACKS[type] = new ItemStack(type == 1 ? ModItems.INDUSTRIAL_JERRY_CAN : ModItems.JERRY_CAN);
        }
        return CAN_STACKS[type];
    }

    private static ItemStack stack(String item, int color) {
        ItemStack s = STACKS.computeIfAbsent(item, k -> {
            ItemStack st = new ItemStack(Items.STICK);
            st.set(DataComponents.ITEM_MODEL, VehicleMod.id(k));
            return st;
        });
        s.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
        return s;
    }

    /** Kapak varsa state'i doldurur ve (durum degistiyse) acma/kapama sesini calar. */
    public static void extract(PoweredVehicleEntity entity, ItemModelResolver resolver, State state) {
        state.visible = false;
        // ADIM 50c: anahtar deligi (orijinal renderKeyPort: arac anahtar istiyorsa govdede boyali anahtar deligi modeli; anahtar modeli orijinalde de cizilmez)
        state.keyVisible = entity.getProperties() != null && entity.getProperties().hasKeyPort();
        if (state.keyVisible) {
            resolver.updateForNonLiving(state.keyHole, stack("key_hole", entity.getColor()), ItemDisplayContext.NONE, entity);
            state.properties = entity.getProperties();
            state.keyInside = entity.hasKeyInside();
            if (state.keyInside) {
                ItemStack keyStack = new ItemStack(Items.STICK);
                keyStack.set(DataComponents.ITEM_MODEL, VehicleMod.id("key"));
                resolver.updateForNonLiving(state.key, keyStack, ItemDisplayContext.NONE, entity);
            }
        }
        if (!entity.hasFuelPort()) {
            return;
        }
        FuelPortType type = entity.getFuelPortType();
        boolean open = FuelPortClient.isFuelingVehicle(entity) || !entity.isFuelCapOn(); // kapak cikikken kapak acik gorunur
        Minecraft mc = Minecraft.getInstance();
        if (open && !entity.fuelPortOpenClient) {
            // Orijinal: VehicleHelper.playSound(sound, openVolume, openPitch) -> SimpleSound.forUI(sound, ilk sayi, ikinci sayi)
            mc.getSoundManager().play(SimpleSoundInstance.forUI(type.openSound, type.openVolume, type.openPitch));
            entity.fuelPortOpenClient = true;
        } else if (!open && entity.fuelPortOpenClient) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(type.closeSound, type.closeVolume, type.closePitch));
            entity.fuelPortOpenClient = false;
        }
        resolver.updateForNonLiving(state.model, stack(open ? type.openItem : type.closedItem, entity.getColor()),
                ItemDisplayContext.NONE, entity);
        state.open = open;
        if (open) {
            resolver.updateForNonLiving(state.hole, stack(type.holeItem, -1), ItemDisplayContext.NONE, entity);
        }
        state.canType = entity.getCanType();
        state.canPercent = entity.getCanPercent();
        if (state.canType >= 0) {
            resolver.updateForNonLiving(state.can, canStack(state.canType), ItemDisplayContext.NONE, entity);
        }
        state.closedItem = "" + type.closedItem;
        state.properties = entity.getProperties();
        state.visible = true;
    }

    /** Govde cercevesinde (govdeyle ayni donusum zinciri) kapagi cizer. */
    public static void submit(State state, PoseStack pose, SubmitNodeCollector collector, int light) {
        if (state.keyVisible && state.properties != null) {
            VehicleProperties kp = state.properties;
            double[] kt = kp.getKeyPortTranslate();
            double[] kr = kp.getKeyPortRotation();
            float ks = (float) kp.getKeyPortScale();
            pose.pushPose();
            pose.translate((float) kt[0] * 0.0625F, (float) kt[1] * 0.0625F, (float) kt[2] * 0.0625F);
            pose.translate(0.0F, -0.5F, 0.0F);
            pose.scale(ks, ks, ks);
            pose.translate(0.0F, 0.5F, 0.0F);
            pose.rotateDegrees(Axis.XP, (float) kr[0]);
            pose.rotateDegrees(Axis.YP, (float) kr[1]);
            pose.rotateDegrees(Axis.ZP, (float) kr[2]);
            state.keyHole.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            if (state.keyInside) {
                // ADIM 50d (kullanici istedi, orijinalde YOK): takili anahtar deligin icinde/onunde, kucuk ve duz
                // ADIM 50h (kullanici: "siyah tutacak kontaga giriyor, metal kisim disarida"): anahtar deligin ustunde DIK durur
                // (deligin yuzu +Y). Metal uc deligin icine, siyah tutacak disarida. Gorunsun diye iki capraz levha.
                final float ks2 = 0.4F;
                pose.translate(0.0F, 0.62F * ks2 - 0.11F, 0.0F); // 50i: kullanici "daha iceri"
                pose.rotateDegrees(Axis.ZP, -135.0F);
                pose.scale(ks2, ks2, ks2);
                state.key.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            }
            pose.popPose();
        }
        if (!state.visible) {
            return;
        }
        VehicleProperties properties = state.properties;
        double[] t = properties.getFuelPortTranslate();
        double[] r = properties.getFuelPortRotation();
        float s = (float) properties.getFuelPortScale();
        pose.pushPose();
        pose.translate((float) t[0] * 0.0625F, (float) t[1] * 0.0625F, (float) t[2] * 0.0625F);
        pose.translate(0.0F, -0.5F, 0.0F);
        pose.scale(s, s, s);
        pose.translate(0.0F, 0.5F, 0.0F);
        pose.rotateDegrees(Axis.XP, (float) r[0]);
        pose.rotateDegrees(Axis.YP, (float) r[1]);
        pose.rotateDegrees(Axis.ZP, (float) r[2]);
        state.model.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        if (state.open) {
            state.hole.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        }
        if (state.canType >= 0) {
            // 3c: takili bidon: agzi girise, govdesi disa; ustunde akis bari. k: bidonun dunya boyutu ~0.6 (kapak olcegi + govde olcegi telafisi)
            float[] c = FuelPortGeometry.outerCenter(state.closedItem);
            float k = 0.6F / (s * (float) properties.getBodyScale());
            // Kullanici: ucu girise oturmus (sabit kalsin), govde YUKARI egimli olsun (gercekte dokerken oldugu gibi). Bar istenmedi.
            pose.pushPose();
            pose.translate(c[0], c[1], c[2] - 0.15F * k);   // bidon agzinin ucu (pivot)
            pose.rotateDegrees(Axis.XP, -CAN_TILT);          // disa uzanan govde yukari kalkar
            pose.translate(0.0F, -0.125F * k, 0.5F * k);     // ucu pivota getir
            pose.scale(k, k, k);
            pose.rotateDegrees(Axis.YP, 180.0F);
            state.can.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
    }
}
