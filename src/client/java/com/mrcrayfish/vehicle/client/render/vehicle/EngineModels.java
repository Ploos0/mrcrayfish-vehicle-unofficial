package com.mrcrayfish.vehicle.client.render.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.ModItems;
import com.mrcrayfish.vehicle.entity.EngineTier;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * Takili motorun GORUNUMU (ADIM 16). Orijinal AbstractPoweredRenderer#renderEngine + AbstractVehicleRenderer#renderPart:
 * sadece orijinalde shouldRenderEngine() true olan araclar (go-kart, mini bike, dirt bike, traktor) ve ayar dosyasinda
 * "position.engine" olanlar. Motor calisirken (surucu varken) hafif titrer (orijinal: tick % 2 ile 0.5 derece).
 */
public final class EngineModels {
    private EngineModels() {}

    private static final Map<Integer, ItemStack> STACKS = new HashMap<>();

    /** Kare basina cikarilan motor verisi. */
    public static final class State {
        public final ItemStackRenderState model = new ItemStackRenderState();
        public boolean visible;
        public float shake; // 0 veya 0.5 (derece)
    }

    /** Aracin motoru takiliysa ve konumu varsa state'i doldurur. */
    public static void extract(PoweredVehicleEntity entity, VehicleProperties properties, ItemModelResolver resolver, State state) {
        state.visible = false;
        EngineTier tier = entity.getEngineTier();
        if (tier == null || !properties.hasEnginePosition()) {
            return;
        }
        int key = properties.getEngineType().ordinal() * 16 + tier.ordinal();
        ItemStack stack = STACKS.computeIfAbsent(key, k -> new ItemStack(ModItems.engineItem(properties.getEngineType(), tier)));
        resolver.updateForNonLiving(state.model, stack, ItemDisplayContext.NONE, entity);
        state.visible = true;
        boolean running = entity.isEnginePowered() && entity.getControllingPassenger() != null;
        state.shake = running ? 0.5F * (entity.tickCount % 2) : 0.0F;
    }

    /** Govde cercevesinde (govdeyle ayni donusum zinciri) motoru cizer. */
    public static void submit(State state, VehicleProperties properties, PoseStack pose, SubmitNodeCollector collector, int light) {
        if (!state.visible) {
            return;
        }
        double[] t = properties.getEngineTranslate();
        double[] r = properties.getEngineRotation();
        float s = (float) properties.getEngineScale();
        pose.pushPose();
        if (state.shake != 0.0F) {
            pose.rotateDegrees(Axis.XP, state.shake);
            pose.rotateDegrees(Axis.ZP, state.shake);
            pose.rotateDegrees(Axis.YP, -state.shake);
        }
        pose.translate((float) t[0] * 0.0625F, (float) t[1] * 0.0625F, (float) t[2] * 0.0625F);
        pose.translate(0.0F, -0.5F, 0.0F);
        pose.scale(s, s, s);
        pose.translate(0.0F, 0.5F, 0.0F);
        pose.rotateDegrees(Axis.XP, (float) r[0]);
        pose.rotateDegrees(Axis.YP, (float) r[1]);
        pose.rotateDegrees(Axis.ZP, (float) r[2]);
        state.model.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}