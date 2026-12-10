package com.mrcrayfish.vehicle.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.block.FuelDrumBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Yakit varili etiketi. Orijinal FuelDrumRenderer'in yerlesimi (Shift ile egilip varile bakinca ustunde kameraya donuk etiket,
 * cubugun ustunde sivi adi); KULLANICI ISTEGIYLE degisiklikler (orijinalden sapma): cubuk cercevesi BEYAZ, doluluk YESIL,
 * bos kisim koyu gri, hepsi OPAK (seffaf degil), cubugun yaninda "% doluluk" yazisi. Orijinalde yuzde yazisi yoktu.
 * Opak "entity solid" cizim turu kullanilir (onceki seffaf tur arkadaki varliklarin gorunmesine yol aciyordu); katmanlar
 * kameraya gore onde/arkada sirali (26.3 kamera ekseni 1.16'dan farkli).
 */
public class FuelDrumRenderer implements BlockEntityRenderer<FuelDrumBlockEntity, FuelDrumRenderer.State> {
    private static final RenderType SOLID = RenderTypes.entitySolid(VehicleMod.id("textures/misc/white.png"));

    public static class State extends BlockEntityRenderState {
        public boolean show;
        public float level;
        public String name = "";
        public int nameWidth;
        public String percent = "";
        public int percentWidth;
    }

    private final Font font;

    public FuelDrumRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FuelDrumBlockEntity drum, State state, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(drum, state, partialTick, cameraPos, crumbling);
        state.show = false;
        Minecraft mc = Minecraft.getInstance();
        HitResult hit = mc.hitResult;
        // Orijinal: oyuncu egilmis + varil bos degil + bakilan blok bu varil
        if (mc.player == null || !mc.player.isCrouching() || drum.getAmount() <= 0 || drum.getFluidName().isEmpty()
                || !(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK
                || !blockHit.getBlockPos().equals(drum.getBlockPos())) {
            return;
        }
        state.level = drum.getCapacity() > 0 ? Math.min(1.0F, drum.getAmount() / (float) drum.getCapacity()) : 0.0F;
        state.name = Component.translatable("fluid.vehicle." + drum.getFluidName()).getString();
        state.nameWidth = this.font.width(state.name);
        state.percent = Math.round(state.level * 100.0F) + "%";
        state.percentWidth = this.font.width(state.percent);
        state.show = true;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.show) {
            return;
        }
        float width = 30.0F;
        float fillWidth = width * state.level;
        float offsetWidth = width / 2.0F;

        pose.pushPose();
        pose.translate(0.5F, 1.25F, 0.5F);
        pose.rotate(camera.orientation);
        pose.scale(0.025F, -0.025F, 0.025F); // vanilla isim etiketi ile ayni yon (26.3)

        // Kameraya yakin taraf: etiket duzleminin hangi yaninda kamera var (katmanlar o yone dogru dizilir)
        Vector3f localZ = camera.orientation.transform(new Vector3f(0.0F, 0.0F, 1.0F));
        double dx = camera.pos.x - (state.blockPos.getX() + 0.5);
        double dy = camera.pos.y - (state.blockPos.getY() + 1.25);
        double dz = camera.pos.z - (state.blockPos.getZ() + 0.5);
        float toward = (dx * localZ.x + dy * localZ.y + dz * localZ.z) >= 0.0 ? 1.0F : -1.0F;
        float layer = 0.2F * toward; // her katman bir oncekinden bu kadar kameraya yakin (yerel birim)

        // Beyaz cerceve (orijinal zemin olculeri) -> koyu gri bos kisim -> yesil doluluk. Hepsi opak.
        collector.submitCustomGeometry(pose, SOLID, (last, consumer) -> {
            quad(consumer, last, -offsetWidth - 1.0F, -2.0F, offsetWidth + 1.0F, 5.0F, 0.0F, 1.0F, 1.0F, 1.0F);
            quad(consumer, last, -offsetWidth, -1.0F, offsetWidth, 4.0F, layer, 0.25F, 0.25F, 0.25F);
            if (fillWidth > 0.0F) {
                quad(consumer, last, -offsetWidth, -1.0F, -offsetWidth + fillWidth, 4.0F, layer * 2.0F, 0.15F, 0.85F, 0.2F);
            }
        });

        // Yazilar: yari olcekte, beyaz, golgesiz (orijinal sivi adi: x = -genislik/2, y = -14)
        pose.translate(0.0F, 0.0F, layer * 3.0F);
        pose.scale(0.5F, 0.5F, 0.5F);
        collector.submitText(pose, -(state.nameWidth / 2.0F), -14.0F, Component.literal(state.name).getVisualOrderText(),
                false, Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, -1, 0, 0);
        // Yuzde: cubugun sag yaninda, dikey ortada (yeni)
        collector.submitText(pose, (offsetWidth + 3.0F) * 2.0F, -1.0F, Component.literal(state.percent).getVisualOrderText(),
                false, Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, -1, 0, 0);
        pose.popPose();
    }

    /** Duz renkli dikdortgen (iki yuzlu); isiktan etkilenmez (tam parlak, normal yukari). */
    private static void quad(VertexConsumer consumer, PoseStack.Pose last, float x0, float y0, float x1, float y1, float z,
                             float r, float g, float b) {
        vertex(consumer, last, x0, y0, z, r, g, b, 0.0F, 0.0F);
        vertex(consumer, last, x0, y1, z, r, g, b, 0.0F, 1.0F);
        vertex(consumer, last, x1, y1, z, r, g, b, 1.0F, 1.0F);
        vertex(consumer, last, x1, y0, z, r, g, b, 1.0F, 0.0F);
        vertex(consumer, last, x1, y0, z, r, g, b, 1.0F, 0.0F);
        vertex(consumer, last, x1, y1, z, r, g, b, 1.0F, 1.0F);
        vertex(consumer, last, x0, y1, z, r, g, b, 0.0F, 1.0F);
        vertex(consumer, last, x0, y0, z, r, g, b, 0.0F, 0.0F);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose last, float x, float y, float z, float r, float g, float b,
                               float u, float v) {
        consumer.addVertex(last, x, y, z).setColor(r, g, b, 1.0F).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F); // DUNYA yonunde sabit "yukari": pose donusu uygulanmaz -> isik her bakis acisinda ayni (tam parlak)
    }
}
