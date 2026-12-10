package com.mrcrayfish.vehicle.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.block.VehicleCrateBlock;
import com.mrcrayfish.vehicle.block.VehicleCrateBlockEntity;
import com.mrcrayfish.vehicle.client.CrateGeometry;
import com.mrcrayfish.vehicle.entity.VehicleEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Arac sandigi cizici (orijinal client/render/tileentity/VehicleCrateRenderer, BIREBIR donusumler ve sayilar):
 * 4 yan duvar + ust kapak + taban; acilinca ust kapak kaybolur, yan duvarlar 20'ser sayac arayla (yavas baslayip hizlanan egriyle)
 * disa 90 derece yere duser, 150'den sonra taban hafif asagi iner; icindeki arac kucukten buyur, havaya sicrar ve 720 derece doner.
 * Sayac (VehicleCrateBlockEntity#timer) tick basina 5 artar; cizimde + 5 * kismi tick eklenir. Isik: sandigin ustundeki blok (orijinal).
 * Duvar modelleri: "vehicle_crate_panel_side" (yan + taban) ve "vehicle_crate_panel_top" (ust kapak).
 */
public class VehicleCrateRenderer implements BlockEntityRenderer<VehicleCrateBlockEntity, VehicleCrateRenderer.State> {
    public static class State extends BlockEntityRenderState {
        public final ItemStackRenderState side = new ItemStackRenderState();
        public final ItemStackRenderState top = new ItemStackRenderState();
        public Direction facing = Direction.NORTH;
        public boolean opened;
        public int timer;
        public float partialTick;
        public int light;
        public EntityRenderer<VehicleEntity, EntityRenderState> vehicleRenderer;
        public EntityRenderState vehicle;
        public float scaleStart;
        public float offset;
    }

    private final ItemModelResolver itemModelResolver;
    private ItemStack sideStack; // tembel: yapici asamasinda esya bilesenleri bagli degil
    private ItemStack topStack;

    public VehicleCrateRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    /** Orijinal getRenderBoundingBox = sonsuz: arac 5 blok yukari sicradigi icin ekran disi diye atlanmasin. */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    private static ItemStack panelStack(String name) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, VehicleMod.id(name));
        return stack;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void extractRenderState(VehicleCrateBlockEntity crate, State state, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(crate, state, partialTick, cameraPos, crumbling);
        if (this.sideStack == null) {
            this.sideStack = panelStack("vehicle_crate_panel_side");
            this.topStack = panelStack("vehicle_crate_panel_top");
        }
        Level level = crate.getLevel();
        BlockPos pos = crate.getBlockPos();
        state.facing = crate.getBlockState().hasProperty(VehicleCrateBlock.FACING)
                ? crate.getBlockState().getValue(VehicleCrateBlock.FACING) : Direction.NORTH;
        state.opened = crate.getBlockState().hasProperty(VehicleCrateBlock.OPENED) && crate.getBlockState().getValue(VehicleCrateBlock.OPENED);
        state.timer = crate.getTimer();
        state.partialTick = partialTick;
        // Orijinal: isik = sandigin USTUNDEKI blogun isigi
        state.light = level != null ? LightCoordsUtil.getLightCoords(level, pos.above()) : state.lightCoords;
        this.itemModelResolver.updateForTopItem(state.side, this.sideStack, ItemDisplayContext.NONE, level, null, 0);
        this.itemModelResolver.updateForTopItem(state.top, this.topStack, ItemDisplayContext.NONE, level, null, 0);

        state.vehicle = null;
        state.vehicleRenderer = null;
        if (state.opened) {
            Entity entity = crate.getClientEntity();
            if (entity instanceof VehicleEntity vehicle) {
                EntityRenderer<VehicleEntity, EntityRenderState> renderer = (EntityRenderer<VehicleEntity, EntityRenderState>)
                        (EntityRenderer<?, ?>) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(vehicle);
                EntityRenderState vehicleState = renderer.createRenderState(vehicle, partialTick);
                vehicleState.lightCoords = state.light;
                vehicleState.nameTag = null;
                CrateGeometry.ScaleOffset so = CrateGeometry.get(crate.getVehicleId());
                state.scaleStart = so.scale();
                state.offset = so.offset();
                state.vehicleRenderer = renderer;
                state.vehicle = vehicleState;
            }
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        final float p = 0.0625F;
        final float step = 5.0F * state.partialTick;
        final int light = state.light;

        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotateDegrees(Axis.YP, state.facing.get2DDataValue() * -90.0F + 180.0F);
        pose.translate(-0.5F, -0.5F, -0.5F);

        pose.pushPose();
        if (state.opened && state.timer > 150) {
            double progress = Math.min(1.0F, Math.max(0, (state.timer - 150 + step)) / 50.0);
            pose.translate(0.0F, (float) ((-4 * 0.0625) * progress), 0.0F);
        }

        // Yan duvarlar
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.translate(0.5F, 0.0F, 0.5F);
            pose.rotateDegrees(Axis.YP, 90.0F * i);
            pose.translate(0.0F, 0.0F, 8 * p);
            if (state.opened) {
                double progress = Math.min(1.0, Math.max(0, state.timer - (i * 20) + step) / 90.0);
                double angle = (progress * progress) * 90.0F;
                double rotation = 1.0 - Math.cos(Math.toRadians(angle));
                pose.rotateDegrees(Axis.XP, (float) rotation * 90.0F);
            }
            pose.translate(0.0F, 0.5F, 0.0F);
            pose.translate(0.0F, 0.0F, (float) (-1.999 * 0.0625));
            state.side.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }

        // Ust kapak (acilinca yok)
        if (!state.opened) {
            pose.pushPose();
            pose.translate(0.5F, 0.5F, 0.5F);
            pose.rotateDegrees(Axis.XP, -90.0F);
            pose.translate(0.0F, 0.0F, (float) (6.001 * 0.0625));
            state.top.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }

        // Taban
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotateDegrees(Axis.XP, 90.0F);
        pose.translate(0.0F, 0.0F, (float) ((6 * 0.0625) * 0.998));
        state.side.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();

        pose.popPose();

        // Icindeki arac
        if (state.vehicle != null && state.opened) {
            pose.translate(0.5F, 0.0F, 0.5F);
            double progress = Math.min(1.0F, Math.max(0, (state.timer - 150 + step)) / 100.0);
            float scaleStart = state.scaleStart;
            float scale = scaleStart + (1 - scaleStart) * (float) progress;
            pose.translate(0.0F, 0.0F, (float) (state.offset * (1 - progress) * scale));
            if (state.timer >= 150) {
                pose.translate(0.0F, (float) (Math.sin(Math.PI * progress) * 5), 0.0F);
                pose.rotateDegrees(Axis.YP, (float) (720.0F * progress));
            }
            pose.translate(0.0F, (float) ((2 * 0.0625F) * (1.0F - progress)), 0.0F);
            pose.scale(scale, scale, scale);
            state.vehicleRenderer.submit(state.vehicle, pose, collector, camera);
        }
        pose.popPose();
    }
}
