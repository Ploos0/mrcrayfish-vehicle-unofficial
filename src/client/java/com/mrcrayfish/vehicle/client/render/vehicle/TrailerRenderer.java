package com.mrcrayfish.vehicle.client.render.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.InventoryTrailerEntity;
import com.mrcrayfish.vehicle.entity.TrailerEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import com.mrcrayfish.vehicle.entity.trailer.FluidTrailerEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;

/**
 * Romork cizici (Tur 4). Orijinal AbstractVehicleRenderer#setupTransformsAndRender + AbstractTrailerRenderer + her romorkun kendi
 * renderer'i (Vehicle/Storage/Fluid/Seeder/FertilizerTrailerRenderer): govde, iki tekerlek (romorkun donusuyle doner),
 * depo romorkunda sandik, ekici/gubreleyicide icindeki esyalar + doner sivri parcalar, sivi romorkunda siviyi gosteren dokulu yuzey.
 */
public class TrailerRenderer<T extends TrailerEntity> extends EntityRenderer<T, TrailerRenderer.State> {
    public enum Kind { VEHICLE, STORAGE, FLUID, SEEDER, FERTILIZER }

    public static class State extends EntityRenderState {
        public final ItemStackRenderState body = new ItemStackRenderState();
        public final ItemStackRenderState wheel = new ItemStackRenderState();
        public final ItemStackRenderState spiker = new ItemStackRenderState();
        public final ItemStackRenderState chest = new ItemStackRenderState();
        public final List<ItemStackRenderState> stacks = new ArrayList<>();
        public final List<Integer> counts = new ArrayList<>();
        public float yaw;
        public float wheelRotation;
        public int color = 16383998;
        public float fill;
        public TextureAtlasSprite fluidSprite;
        public int fluidColor = 0xFFFFFF;
    }

    private static final float PX = 0.0625F;

    private final Kind kind;
    private final VehicleProperties properties;
    private final ItemModelResolver itemModelResolver;
    private final SpriteGetter sprites;
    private ItemStack bodyStack;
    private ItemStack wheelStack;
    private ItemStack spikerStack;
    private ItemStack chestStack;

    public TrailerRenderer(EntityRendererProvider.Context context, Kind kind, String vehicleName) {
        super(context);
        this.kind = kind;
        this.properties = VehicleProperties.get(vehicleName);
        this.itemModelResolver = context.getItemModelResolver();
        this.sprites = context.getSprites();
    }

    private static ItemStack modelStack(String itemDefinitionName) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, VehicleMod.id(itemDefinitionName));
        return stack;
    }

    private String bodyName() {
        return switch (this.kind) {
            case VEHICLE -> "trailer_body";
            case STORAGE -> "trailer_chest_body";
            case FLUID -> "trailer_fluid_body";
            case SEEDER -> "trailer_seeder_body";
            case FERTILIZER -> "trailer_fertilizer_body";
        };
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        if (this.bodyStack == null) {
            this.bodyStack = modelStack(this.bodyName());
            this.wheelStack = modelStack("standard_wheel");
            this.spikerStack = modelStack("seed_spiker");
            this.chestStack = new ItemStack(Items.CHEST);
        }
        state.yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        // ADIM 50e: romork cizimi aracin cekme noktasina yapisik (hizli giderken ayrik durmasin)
        if (entity.getPullingEntity() instanceof com.mrcrayfish.vehicle.entity.VehicleEntity puller) {
            net.minecraft.world.phys.Vec3 bar = puller.getTowBarRenderPos(partialTick);
            net.minecraft.world.phys.Vec3 at = new net.minecraft.world.phys.Vec3(0, 0, entity.getHitchOffset() * 0.0625)
                    .yRot((float) Math.toRadians(-state.yaw)).add(bar);
            state.x = at.x;
            state.z = at.z;
        }
        state.wheelRotation = entity.prevWheelRotation + (entity.wheelRotation - entity.prevWheelRotation) * partialTick;
        state.color = entity.getColor();
        this.bodyStack.set(DataComponents.DYED_COLOR, new DyedItemColor(state.color));
        this.itemModelResolver.updateForNonLiving(state.body, this.bodyStack, ItemDisplayContext.NONE, entity);
        this.itemModelResolver.updateForNonLiving(state.wheel, this.wheelStack, ItemDisplayContext.NONE, entity);
        if (this.kind == Kind.SEEDER || this.kind == Kind.FERTILIZER) {
            this.itemModelResolver.updateForNonLiving(state.spiker, this.spikerStack, ItemDisplayContext.NONE, entity);
        }
        if (this.kind == Kind.STORAGE) {
            this.itemModelResolver.updateForNonLiving(state.chest, this.chestStack, ItemDisplayContext.NONE, entity);
        }
        state.stacks.clear();
        state.counts.clear();
        if ((this.kind == Kind.SEEDER || this.kind == Kind.FERTILIZER) && entity instanceof InventoryTrailerEntity inv) {
            int divisor = this.kind == Kind.SEEDER ? 16 : 32;
            for (int i = 0; i < inv.getInventory().getContainerSize(); i++) {
                ItemStack stack = inv.getInventory().getItem(i);
                if (!stack.isEmpty()) {
                    ItemStackRenderState s = new ItemStackRenderState();
                    this.itemModelResolver.updateForNonLiving(s, stack, ItemDisplayContext.NONE, entity);
                    state.stacks.add(s);
                    state.counts.add(Math.max(1, stack.getCount() / divisor));
                }
            }
        }
        state.fluidSprite = null;
        if (entity instanceof FluidTrailerEntity fluid && !fluid.getFluidName().isEmpty() && fluid.getAmount() > 0) {
            String name = fluid.getFluidName();
            state.fill = fluid.getAmount() / (float) FluidTrailerEntity.CAPACITY;
            state.fluidColor = 0xFFFFFF;
            Identifier id;
            if ("water".equals(name)) {
                id = Identifier.withDefaultNamespace("block/water_still");
                state.fluidColor = 0x3F76E4; // orijinal: su rengi (biyom rengi yerine sabit mavi)
            } else if ("lava".equals(name)) {
                id = Identifier.withDefaultNamespace("block/lava_still");
            } else {
                id = VehicleMod.id("block/" + name + "_still");
            }
            state.fluidSprite = this.sprites.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, id));
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        int light = state.lightCoords;
        double[] bt = this.properties.getBodyTranslate();
        float scale = (float) this.properties.getBodyScale();

        pose.pushPose();
        pose.rotateDegrees(Axis.YP, -state.yaw);
        // Orijinal setupTransformsAndRender: govde konumu, olcek, +0.5 yukari, aks/tekerlek yuksekligi
        pose.translate((float) bt[0], (float) bt[1], (float) bt[2]);
        pose.scale(scale, scale, scale);
        pose.translate(0.0F, 0.5F + (float) ((this.properties.getAxleOffset() + this.properties.getWheelOffset()) * PX), 0.0F);

        state.body.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);

        switch (this.kind) {
            case VEHICLE -> {
                this.wheel(state, pose, collector, light, false, -14.5F * PX, -0.5F, -2.5F * PX);
                this.wheel(state, pose, collector, light, true, 14.5F * PX, -0.5F, -2.5F * PX);
            }
            case STORAGE -> {
                this.wheel(state, pose, collector, light, false, -11.5F * PX, -0.5F, 0.0F);
                this.wheel(state, pose, collector, light, true, 11.5F * PX, -0.5F, 0.0F);
                pose.pushPose();
                pose.translate(0.0F, PX, 0.0F);
                pose.rotateDegrees(Axis.YP, 180.0F);
                pose.scale(0.9F, 0.9F, 0.9F);
                state.chest.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
            case FLUID -> {
                this.wheel(state, pose, collector, light, false, -11.5F * PX, -0.5F, -2.5F * PX);
                this.wheel(state, pose, collector, light, true, 11.5F * PX, -0.5F, -2.5F * PX);
                if (state.fluidSprite != null) {
                    float height = 9.9F * state.fill * PX;
                    this.fluid(state, pose, collector, light, -0.3875F, -0.1875F, -0.99F, 0.7625F, height, 1.67F);
                }
            }
            case SEEDER -> {
                this.wheel(state, pose, collector, light, true, -17.5F * PX, -0.5F, 0.0F);
                this.wheel(state, pose, collector, light, false, 17.5F * PX, -0.5F, 0.0F);
                this.seederItems(state, pose, collector, light);
                for (int i = -3; i <= 3; i++) {
                    pose.pushPose();
                    pose.translate(i * 4.0F * PX, -0.65F, 0.0F);
                    pose.rotateDegrees(Axis.XP, -state.wheelRotation);
                    pose.scale(0.75F, 0.75F, 0.75F);
                    state.spiker.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
                    pose.popPose();
                }
            }
            case FERTILIZER -> {
                this.wheel(state, pose, collector, light, false, -11.5F * PX, -0.5F, 0.0F);
                this.wheel(state, pose, collector, light, true, 11.5F * PX, -0.5F, 0.0F);
                this.fertilizerItems(state, pose, collector, light);
                pose.pushPose();
                pose.translate(0.0F, -0.5F, -0.4375F);
                pose.rotateDegrees(Axis.ZP, 90.0F);
                pose.rotateDegrees(Axis.XP, -state.wheelRotation);
                pose.scale(1.25F, 1.25F, 1.25F);
                state.spiker.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        }
        pose.popPose();
    }

    /** Orijinal AbstractTrailerRenderer#renderWheel. */
    private void wheel(State state, PoseStack pose, SubmitNodeCollector collector, int light, boolean right, float x, float y, float z) {
        pose.pushPose();
        pose.translate(x, y, z);
        if (right) {
            pose.rotateDegrees(Axis.YP, 180.0F);
        }
        pose.rotateDegrees(Axis.XP, right ? state.wheelRotation : -state.wheelRotation);
        pose.scale(1.25F, 1.25F, 1.25F);
        state.wheel.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** Orijinal SeederTrailerRenderer: icindeki tohumlar romorkun arkasinda yigin. */
    private void seederItems(State state, PoseStack pose, SubmitNodeCollector collector, int light) {
        int layer = 0;
        int index = 0;
        for (int s = 0; s < state.stacks.size(); s++) {
            pose.pushPose();
            pose.translate(-10.5F * PX, -3.0F * PX, -2.0F * PX);
            pose.scale(0.45F, 0.45F, 0.45F);
            int count = state.counts.get(s);
            int width = 4;
            int maxLayerCount = 8;
            for (int j = 0; j < count; j++) {
                pose.pushPose();
                int layerIndex = index % maxLayerCount;
                pose.translate(0.0F, layer * 0.05F, 0.0F);
                pose.translate((layerIndex % width) * 0.75F, 0.0F, (float) (layerIndex / width) * 0.5F);
                pose.translate(0.7F * (layer % 2), 0.0F, 0.0F);
                pose.rotateDegrees(Axis.XP, 90.0F);
                pose.rotateDegrees(Axis.ZP, 47.0F * index);
                pose.rotateDegrees(Axis.XP, 2.0F * layerIndex);
                pose.translate(layer * 0.001F, layer * 0.001F, layer * 0.001F); // Z cakismasini onler
                state.stacks.get(s).submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
                index++;
                if (index % maxLayerCount == 0) {
                    layer++;
                }
            }
            pose.popPose();
        }
    }

    /** Orijinal FertilizerTrailerRenderer: icindeki kemik tozlari. */
    private void fertilizerItems(State state, PoseStack pose, SubmitNodeCollector collector, int light) {
        int layer = 0;
        int index = 0;
        for (int s = 0; s < state.stacks.size(); s++) {
            pose.pushPose();
            pose.translate(-5.5F * PX, -3.0F * PX, -3.0F * PX);
            pose.scale(0.45F, 0.45F, 0.45F);
            int count = state.counts.get(s);
            int width = 3;
            int maxLayerCount = 6;
            for (int j = 0; j < count; j++) {
                pose.pushPose();
                int layerIndex = index % maxLayerCount;
                pose.translate(0.0F, layer * 0.1F + j * 0.0625F, 0.0F);
                pose.translate((layerIndex % width) * 0.5F, 0.0F, (float) (layerIndex / width) * 0.75F);
                pose.translate(0.5F * (layer % 2), 0.0F, 0.0F);
                pose.rotateDegrees(Axis.XP, 90.0F);
                pose.rotateDegrees(Axis.ZP, 47.0F * index);
                pose.rotateDegrees(Axis.XP, 2.0F * layerIndex);
                pose.translate(layer * 0.001F, layer * 0.001F, layer * 0.001F);
                state.stacks.get(s).submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
                index++;
                if (index % maxLayerCount == 0) {
                    layer++;
                }
            }
            pose.popPose();
        }
    }

    /** Orijinal FluidTrailerRenderer#drawFluid: iki yan duvar (koyu) + ust yuzey, siviyi kendi dokusuyla gosterir. */
    private void fluid(State state, PoseStack pose, SubmitNodeCollector collector, int light,
                       float x, float y, float z, float width, float height, float depth) {
        TextureAtlasSprite sprite = state.fluidSprite;
        float red = ((state.fluidColor >> 16) & 255) / 255.0F;
        float green = ((state.fluidColor >> 8) & 255) / 255.0F;
        float blue = (state.fluidColor & 255) / 255.0F;
        collector.submitCustomGeometry(pose, Sheets.translucentBlockItemSheet(), (last, buffer) -> {
            float minU = sprite.getU0();
            float maxU = Math.min(minU + (sprite.getU1() - minU) * width, sprite.getU1());
            float minV = sprite.getV0();
            float maxV = Math.min(minV + (sprite.getV1() - minV) * height, sprite.getV1());
            float dr = Math.max(0.0F, red - 0.25F), dg = Math.max(0.0F, green - 0.25F), db = Math.max(0.0F, blue - 0.25F);

            quad(buffer, last, light, dr, dg, db,
                    x + width, y, z, maxU, minV,
                    x, y, z, minU, minV,
                    x, y + height, z, minU, maxV,
                    x + width, y + height, z, maxU, maxV);
            quad(buffer, last, light, dr, dg, db,
                    x, y, z + depth, maxU, minV,
                    x + width, y, z + depth, minU, minV,
                    x + width, y + height, z + depth, minU, maxV,
                    x, y + height, z + depth, maxU, maxV);

            maxU = Math.min(minU + (sprite.getU1() - minU) * depth, sprite.getU1());
            maxV = Math.min(minV + (sprite.getV1() - minV) * width, sprite.getV1());
            quad(buffer, last, light, red, green, blue,
                    x, y + height, z, maxU, minV,
                    x, y + height, z + depth, minU, minV,
                    x + width, y + height, z + depth, minU, maxV,
                    x + width, y + height, z, maxU, maxV);
        });
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose last, int light, float r, float g, float b,
                             float x1, float y1, float z1, float u1, float v1,
                             float x2, float y2, float z2, float u2, float v2,
                             float x3, float y3, float z3, float u3, float v3,
                             float x4, float y4, float z4, float u4, float v4) {
        vertex(buffer, last, light, r, g, b, x1, y1, z1, u1, v1);
        vertex(buffer, last, light, r, g, b, x2, y2, z2, u2, v2);
        vertex(buffer, last, light, r, g, b, x3, y3, z3, u3, v3);
        vertex(buffer, last, light, r, g, b, x4, y4, z4, u4, v4);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose last, int light, float r, float g, float b,
                               float x, float y, float z, float u, float v) {
        buffer.addVertex(last, x, y, z).setColor(r, g, b, 1.0F).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(last, 0.0F, 1.0F, 0.0F);
    }
}
