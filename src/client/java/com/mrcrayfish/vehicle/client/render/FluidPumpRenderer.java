package com.mrcrayfish.vehicle.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mrcrayfish.vehicle.ModItems;
import com.mrcrayfish.vehicle.block.FluidPumpBlock;
import com.mrcrayfish.vehicle.block.PumpBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Pompa cizici (orijinal FluidPumpRenderer): Wrench elindeyken pompa govdesinin cercevesi (turuncu) gorunur; govdeye bakilinca
 * cerceve kaybolur ve guc modu yazisi cikar.
 */
public class FluidPumpRenderer implements BlockEntityRenderer<PumpBlockEntity, FluidPumpRenderer.State> {
    public static class State extends BlockEntityRenderState {
        public boolean box;
        public boolean text;
        public AABB bounds = new AABB(0, 0, 0, 1, 1, 1);
        public String label = "";
        public int labelWidth;
        public Direction facing = Direction.NORTH;
    }

    private final Font font;

    public FluidPumpRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PumpBlockEntity pump, State state, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(pump, state, partialTick, cameraPos, crumbling);
        state.box = false;
        state.text = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.getMainHandItem().is(ModItems.WRENCH)) {
            return;
        }
        var blockState = pump.getBlockState();
        if (!(blockState.getBlock() instanceof FluidPumpBlock block)) {
            return;
        }
        state.facing = blockState.getValue(FluidPumpBlock.FACING);
        state.bounds = FluidPumpBlock.PUMP_BOX[state.facing.getOpposite().get3DDataValue()].bounds();

        boolean lookingAtHousing = false;
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && hit.getBlockPos().equals(pump.getBlockPos())) {
            lookingAtHousing = block.isLookingAtHousing(blockState,
                    hit.getLocation().subtract(pump.getBlockPos().getX(), pump.getBlockPos().getY(), pump.getBlockPos().getZ()));
        }
        if (!lookingAtHousing) {
            state.box = true;
            return;
        }
        state.label = Component.translatable(pump.getPowerMode().getKey()).getString();
        state.labelWidth = this.font.width(state.label);
        state.text = true;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.box) {
            AABB b = state.bounds;
            collector.submitCustomGeometry(pose, RenderTypes.lines(), (last, consumer) -> {
                float x0 = (float) b.minX, y0 = (float) b.minY, z0 = (float) b.minZ;
                float x1 = (float) b.maxX, y1 = (float) b.maxY, z1 = (float) b.maxZ;
                // 12 kenar
                line(consumer, last, x0, y0, z0, x1, y0, z0);
                line(consumer, last, x0, y1, z0, x1, y1, z0);
                line(consumer, last, x0, y0, z1, x1, y0, z1);
                line(consumer, last, x0, y1, z1, x1, y1, z1);
                line(consumer, last, x0, y0, z0, x0, y1, z0);
                line(consumer, last, x1, y0, z0, x1, y1, z0);
                line(consumer, last, x0, y0, z1, x0, y1, z1);
                line(consumer, last, x1, y0, z1, x1, y1, z1);
                line(consumer, last, x0, y0, z0, x0, y0, z1);
                line(consumer, last, x1, y0, z0, x1, y0, z1);
                line(consumer, last, x0, y1, z0, x0, y1, z1);
                line(consumer, last, x1, y1, z0, x1, y1, z1);
            });
        }
        if (state.text) {
            pose.pushPose();
            pose.translate(0.5F, 0.5F, 0.5F);
            pose.translate(-state.facing.getStepX() * 0.35F, -state.facing.getStepY() * 0.35F, -state.facing.getStepZ() * 0.35F);
            pose.rotate(camera.orientation);
            pose.scale(0.015F, -0.015F, 0.015F);
            collector.submitText(pose, -(state.labelWidth / 2.0F), 0.0F, Component.literal(state.label).getVisualOrderText(),
                    true, Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, -1, 0, 0);
            pose.popPose();
        }
    }

    private static void line(VertexConsumer consumer, PoseStack.Pose last, float x0, float y0, float z0, float x1, float y1, float z1) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        dx /= len;
        dy /= len;
        dz /= len;
        // Orijinal renk (1.0, 0.77, 0.29)
        consumer.addVertex(last, x0, y0, z0).setColor(1.0F, 0.77F, 0.29F, 1.0F).setNormal(last, dx, dy, dz).setLineWidth(2.0F);
        consumer.addVertex(last, x1, y1, z1).setColor(1.0F, 0.77F, 0.29F, 1.0F).setNormal(last, dx, dy, dz).setLineWidth(2.0F);
    }
}