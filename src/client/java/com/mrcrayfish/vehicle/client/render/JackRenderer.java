package com.mrcrayfish.vehicle.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.block.JackBlock;
import com.mrcrayfish.vehicle.block.JackBlockEntity;
import com.mrcrayfish.vehicle.entity.VehicleEntity;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Kriko basi (orijinal tileentity/JackRenderer): "block/jack_head" modeli 0.5 * ilerleme kadar yukari kaydirilarak cizilir.
 * Govde normal blok modeliyle cizilir. Ilerleme, krikodaki aracin senkron degerinden okunur (VehicleEntity#getJackHeight).
 * Model, arac cizicilerindeki gibi sahte esya (items/jack_head.json) ile cizilir.
 */
public class JackRenderer implements BlockEntityRenderer<JackBlockEntity, JackRenderer.State> {
    public static class State extends BlockEntityRenderState {
        public final ItemStackRenderState head = new ItemStackRenderState();
        public float height;
        public float yaw;
    }

    private final ItemModelResolver itemModelResolver;
    private ItemStack headStack; // tembel: yapici asamasinda esya bilesenleri bagli degil

    public JackRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(JackBlockEntity jack, State state, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(jack, state, partialTick, cameraPos, crumbling);
        if (this.headStack == null) {
            this.headStack = new ItemStack(Items.STICK);
            this.headStack.set(DataComponents.ITEM_MODEL, VehicleMod.id("jack_head"));
        }
        Level level = jack.getLevel();
        BlockPos pos = jack.getBlockPos();
        state.height = 0.0F;
        if (level != null) {
            AABB area = new AABB(pos).expandTowards(0.0, 2.0, 0.0).inflate(1.0, 0.0, 1.0);
            List<VehicleEntity> list = level.getEntitiesOfClass(VehicleEntity.class, area,
                    v -> v.getJackPos().map(pos::equals).orElse(false));
            if (!list.isEmpty()) {
                state.height = list.get(0).getJackHeight(partialTick);
            }
        }
        Direction facing = jack.getBlockState().hasProperty(JackBlock.FACING)
                ? jack.getBlockState().getValue(JackBlock.FACING) : Direction.NORTH;
        state.yaw = facing.toYRot();
        this.itemModelResolver.updateForTopItem(state.head, this.headStack, ItemDisplayContext.NONE, level, null, 0);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        // Model 0..16 birimi -> -0.5..0.5 blok (esya cizimi); blok koordinatina oturtmak icin +0.5
        pose.translate(0.5F, 0.5F + state.height, 0.5F);
        // Govde blockstate'te north=0, east=90, south=180, west=270 doner; bas da ayni yone baksin
        pose.rotateDegrees(Axis.YP, -(state.yaw - 180.0F));
        state.head.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
