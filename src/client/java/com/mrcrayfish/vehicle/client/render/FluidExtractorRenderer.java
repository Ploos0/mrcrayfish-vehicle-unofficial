package com.mrcrayfish.vehicle.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.block.FluidExtractorBlock;
import com.mrcrayfish.vehicle.block.FluidExtractorBlockEntity;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Direction;

/**
 * Sivi cikarici cizicisi (orijinal FluidExtractorRenderer + FluidUtils#drawFluidInWorld, BIREBIR olculer): on cam bolmede sivi,
 * kendi dokusuyla; yukseklik = doluluk x 12 piksel; yuzler: bati, dogu, guney, ust; blogun yonune gore doner.
 */
public class FluidExtractorRenderer implements BlockEntityRenderer<FluidExtractorBlockEntity, FluidExtractorRenderer.State> {
    public static class State extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public float fill;
        public TextureAtlasSprite sprite;
    }

    private final SpriteGetter sprites;

    public FluidExtractorRenderer(BlockEntityRendererProvider.Context context) {
        this.sprites = context.sprites();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FluidExtractorBlockEntity be, State state, float partialTick, net.minecraft.world.phys.Vec3 cameraPos,
                                   ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumbling);
        state.facing = be.getBlockState().hasProperty(FluidExtractorBlock.FACING) ? be.getBlockState().getValue(FluidExtractorBlock.FACING) : Direction.NORTH;
        state.fill = be.getTank().getAmount() / (float) be.getTank().getCapacity();
        state.sprite = null;
        if (!be.getTank().isEmpty()) {
            state.sprite = this.sprites.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, VehicleMod.id("block/" + be.getTank().getFluid() + "_still")));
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
        float p = 0.0625F;
        float height = 12.0F * state.fill;
        TextureAtlasSprite sprite = state.sprite;
        int light = state.lightCoords;
        collector.submitCustomGeometry(pose, Sheets.translucentBlockItemSheet(), (last, consumer) ->
                draw(sprite, last, consumer, 9.0F * p, 2.0F * p, 0.01F * p, 6.99F * p, height * p, (16 - 0.02F) * p, light));
        pose.popPose();
    }

    /** Orijinal drawFluidInWorld; yuzler: BATI, DOGU, GUNEY, UST. */
    private static void draw(TextureAtlasSprite sprite, PoseStack.Pose last, com.mojang.blaze3d.vertex.VertexConsumer buffer,
                             float x, float y, float z, float width, float height, float depth, int light) {
        float dark = 0.75F;
        float side = 0.9F;
        float minU = sprite.getU0();
        float maxU = Math.min(minU + (sprite.getU1() - minU) * depth, sprite.getU1());
        float minV = sprite.getV0();
        float maxV = Math.min(minV + (sprite.getV1() - minV) * height, sprite.getV1());

        // BATI (z duzlemi)
        GasPumpTankRenderer.quad(buffer, last, light, dark, dark, dark,
                x + width, y, z, maxU, minV,
                x, y, z, minU, minV,
                x, y + height, z, minU, maxV,
                x + width, y + height, z, maxU, maxV);
        // DOGU (z + depth duzlemi)
        GasPumpTankRenderer.quad(buffer, last, light, dark, dark, dark,
                x, y, z + depth, maxU, minV,
                x + width, y, z + depth, minU, minV,
                x + width, y + height, z + depth, minU, maxV,
                x, y + height, z + depth, maxU, maxV);
        // GUNEY (x + width duzlemi)
        GasPumpTankRenderer.quad(buffer, last, light, side, side, side,
                x + width, y, z + depth, maxU, minV,
                x + width, y, z, minU, minV,
                x + width, y + height, z, minU, maxV,
                x + width, y + height, z + depth, maxU, maxV);
        // UST
        maxV = Math.min(minV + (sprite.getV1() - minV) * width, sprite.getV1());
        GasPumpTankRenderer.quad(buffer, last, light, 1.0F, 1.0F, 1.0F,
                x, y + height, z, maxU, minV,
                x, y + height, z + depth, minU, minV,
                x + width, y + height, z + depth, minU, maxV,
                x + width, y + height, z, maxU, maxV);
    }
}
