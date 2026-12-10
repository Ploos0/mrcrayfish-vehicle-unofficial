package com.mrcrayfish.vehicle.client.render.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import com.mrcrayfish.vehicle.entity.vehicle.AluminumBoatEntity;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;

/**
 * Aluminyum tekne cizici (ADIM 14). Orijinal: AbstractBoatRenderer#setupTransformsAndRender + AluminumBoatRenderer
 * (donusum zinciri BIREBIR): donerken yana yatar (-15 derece), hizlandikca bas yukari kalkar (-8 derece).
 * Govde: sahte ItemStack + items/aluminum_boat_body.json (boya rengi dye tonu). Tekerlek/direksiyon yok.
 * NOT: orijinaldeki "su maskesi" (teknenin icine su girmesin diye) henuz YOK.
 */
public class AluminumBoatRenderer extends EntityRenderer<AluminumBoatEntity, AluminumBoatRenderer.BoatState> {
    public static class BoatState extends EntityRenderState {
        public final ItemStackRenderState body = new ItemStackRenderState();
        public final FuelPortModels.State fuelPort = new FuelPortModels.State();
        public int color = 16383998;
        public float yaw;
        public float speedNormal;
        public float turnNormal;
    }

    private final VehicleProperties properties = VehicleProperties.get("aluminum_boat");
    private final ItemModelResolver itemModelResolver;
    private ItemStack bodyStack; // yapicida olusturulamaz ("Components not bound yet")

    public AluminumBoatRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
    }

    @Override
    public BoatState createRenderState() {
        return new BoatState();
    }

    @Override
    public void extractRenderState(AluminumBoatEntity entity, BoatState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yaw = entity.getRenderYaw(partialTick);
        state.color = entity.getColor();
        float speed = Mth.lerp(partialTick, entity.prevCurrentSpeed, entity.currentSpeed);
        float turn = Mth.lerp(partialTick, entity.prevTurnAngle, entity.turnAngle);
        state.speedNormal = speed / entity.getMaxSpeed();
        state.turnNormal = turn / 20.0F; // orijinal: donus acisi / en cok donus (aluminyum tekne 20)

        if (this.bodyStack == null) {
            this.bodyStack = new ItemStack(Items.STICK);
            this.bodyStack.set(DataComponents.ITEM_MODEL, VehicleMod.id("aluminum_boat_body"));
        }
        this.bodyStack.set(DataComponents.DYED_COLOR, new DyedItemColor(state.color));
        this.itemModelResolver.updateForNonLiving(state.body, this.bodyStack, ItemDisplayContext.NONE, entity);
        FuelPortModels.extract(entity, this.itemModelResolver, state.fuelPort);
    }

    @Override
    public void submit(BoatState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, -state.yaw);
        // Yana yatma + bas kalkma (orijinal AbstractBoatRenderer)
        pose.rotateDegrees(Axis.ZP, state.turnNormal * state.speedNormal * -15.0F);
        pose.rotateDegrees(Axis.XP, -8.0F * Math.min(1.0F, state.speedNormal));
        // Govde konumu: aluminum_boat.json position.body.translate (0, 0, 0.2), sonra olcek, sonra modelin ortasi (0.5)
        pose.translate(0.0F, 0.0F, 0.2F);
        float scale = (float) this.properties.getBodyScale();
        pose.scale(scale, scale, scale);
        pose.translate(0.0F, 0.5F, 0.0F);
        state.body.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        FuelPortModels.submit(state.fuelPort, pose, collector, state.lightCoords);
        // Su maskesi: orijinal addBox(-15, -6, -21, 30, 8, 35) (1/16 blok, govde uzayinda). Sadece derinlik yazar, renk cizmez:
        // teknenin icindeki su gorunmez olur.
        final int light = state.lightCoords;
        collector.submitCustomGeometry(pose, RenderTypes.waterMask(), (p, consumer) -> addMaskBox(p, consumer, light));
        pose.popPose();
    }

    private static void addMaskBox(PoseStack.Pose pose, VertexConsumer c, int light) {
        final float k = 0.0625F;
        float x0 = -15 * k, x1 = 15 * k, y0 = -6 * k, y1 = 2 * k, z0 = -21 * k, z1 = 14 * k;
        // 8 kose
        float[][] v = {
                {x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0},
                {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
        // 6 yuz (kose sirasi); her yuz iki yonlu cizilir (yuz secme yonunden bagimsiz)
        int[][] faces = {{0, 1, 2, 3}, {5, 4, 7, 6}, {4, 0, 3, 7}, {1, 5, 6, 2}, {4, 5, 1, 0}, {3, 2, 6, 7}};
        for (int[] f : faces) {
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < 4; i++) {
                    int idx = f[pass == 0 ? i : 3 - i];
                    c.addVertex(pose, v[idx][0], v[idx][1], v[idx][2])
                            .setColor(-1).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
                }
            }
        }
    }
}
