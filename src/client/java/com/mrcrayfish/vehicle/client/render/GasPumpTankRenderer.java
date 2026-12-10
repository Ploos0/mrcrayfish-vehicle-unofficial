package com.mrcrayfish.vehicle.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.block.GasPumpBlock;
import com.mrcrayfish.vehicle.block.GasPumpBlockEntity;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Benzin pompasi ALT blogu cizici (orijinal client/render/tileentity/GasPumpTankRenderer + FluidUtils#drawFluidInWorld, BIREBIR olculer):
 * camdaki sivi, kendi dokusuyla; yukseklik = doluluk x 11 piksel; on, arka ve ust yuzler gorunur; pompanin yonune gore doner.
 */
public class GasPumpTankRenderer implements BlockEntityRenderer<GasPumpBlockEntity, GasPumpTankRenderer.State> {
    public static class State extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public String fluid = "";
        public float fill;
        public TextureAtlasSprite sprite;
    }

    private final SpriteGetter sprites;

    public GasPumpTankRenderer(BlockEntityRendererProvider.Context context) {
        this.sprites = context.sprites();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GasPumpBlockEntity tank, State state, float partialTick, net.minecraft.world.phys.Vec3 cameraPos,
                                   ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(tank, state, partialTick, cameraPos, crumbling);
        state.facing = tank.getBlockState().hasProperty(GasPumpBlock.FACING) ? tank.getBlockState().getValue(GasPumpBlock.FACING) : Direction.NORTH;
        state.fluid = tank.getFluidName();
        state.fill = tank.getCapacity() > 0 ? tank.getAmount() / (float) tank.getCapacity() : 0.0F;
        state.sprite = null;
        if (!state.fluid.isEmpty() && tank.getAmount() > 0) {
            // Sivinin "still" dokusu (orijinal ForgeHooksClient.getFluidSprites()[0]); blok atlasinda zaten kayitli
            state.sprite = this.sprites.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, VehicleMod.id("block/" + state.fluid + "_still")));
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.sprite == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotateDegrees(Axis.YP, state.facing.get2DDataValue() * -90.0F - 90.0F);
        pose.translate(-0.5F, -0.5F, -0.5F);
        float height = 11.0F * state.fill;
        float p = 0.0625F;
        TextureAtlasSprite sprite = state.sprite;
        int light = state.lightCoords;
        collector.submitCustomGeometry(pose, Sheets.translucentBlockItemSheet(), (last, consumer) ->
                drawFluid(sprite, last, consumer, 2.01F * p, 4.0F * p, 5.0F * p, (12 - 0.02F) * p, height * p, 6.0F * p, light));
        pose.popPose();
    }

    /** Orijinal FluidUtils#drawFluidInWorld; yuzler: KUZEY, GUNEY, UST (orijinal GasPumpTankRenderer.FLUID_SIDES). Sivi rengi beyaz (doku kendi rengini tasir). */
    private static void drawFluid(TextureAtlasSprite sprite, com.mojang.blaze3d.vertex.PoseStack.Pose last, VertexConsumer buffer,
                                  float x, float y, float z, float width, float height, float depth, int light) {
        float red = 1.0F, green = 1.0F, blue = 1.0F;
        float side = 0.9F;
        float minU = sprite.getU0();
        float maxU = Math.min(minU + (sprite.getU1() - minU) * depth, sprite.getU1());
        float minV = sprite.getV0();
        float maxV = Math.min(minV + (sprite.getV1() - minV) * height, sprite.getV1());

        // GUNEY (x + width duzlemi)
        quad(buffer, last, light, red * side, green * side, blue * side,
                x + width, y, z + depth, maxU, minV,
                x + width, y, z, minU, minV,
                x + width, y + height, z, minU, maxV,
                x + width, y + height, z + depth, maxU, maxV);
        // KUZEY (x duzlemi)
        quad(buffer, last, light, red * side, green * side, blue * side,
                x, y, z, minU, minV,
                x, y, z + depth, maxU, minV,
                x, y + height, z + depth, maxU, maxV,
                x, y + height, z, minU, maxV);
        // UST
        maxV = Math.min(minV + (sprite.getV1() - minV) * width, sprite.getV1());
        quad(buffer, last, light, red, green, blue,
                x, y + height, z, maxU, minV,
                x, y + height, z + depth, minU, minV,
                x + width, y + height, z + depth, minU, maxV,
                x + width, y + height, z, maxU, maxV);
    }

    static void quad(VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose last, int light, float r, float g, float b,
                             float x1, float y1, float z1, float u1, float v1,
                             float x2, float y2, float z2, float u2, float v2,
                             float x3, float y3, float z3, float u3, float v3,
                             float x4, float y4, float z4, float u4, float v4) {
        vertex(buffer, last, light, r, g, b, x1, y1, z1, u1, v1);
        vertex(buffer, last, light, r, g, b, x2, y2, z2, u2, v2);
        vertex(buffer, last, light, r, g, b, x3, y3, z3, u3, v3);
        vertex(buffer, last, light, r, g, b, x4, y4, z4, u4, v4);
    }

    private static void vertex(VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose last, int light, float r, float g, float b,
                               float x, float y, float z, float u, float v) {
        buffer.addVertex(last, x, y, z).setColor(r, g, b, 1.0F).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(last, 0.0F, 1.0F, 0.0F);
    }
}
