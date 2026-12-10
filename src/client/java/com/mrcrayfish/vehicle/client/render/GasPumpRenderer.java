package com.mrcrayfish.vehicle.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.block.GasPumpBlock;
import com.mrcrayfish.vehicle.block.GasPumpBlockEntity;
import com.mrcrayfish.vehicle.block.GasPumpTopBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import com.mrcrayfish.vehicle.client.NozzleClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Benzin pompasi ust blogu cizici (orijinal client/render/tileentity/GasPumpRenderer, BIREBIR olculer):
 *  - kimse tutmuyorsa: tabanca pompanin yaninda asili, hortum pompadan tabancaya sarkar;
 *  - biri tutuyorsa: hortum pompadan oyuncunun eline uzanir (oyuncu uzaklastikca kirmiziya doner), tabanca pompada gorunmez.
 * Hortum: 1/16 kalinlikta dortgen boru, Hermite egrisi (10 parca, orijinal Config hoseSegments varsayilani).
 * FARK (26.3): orijinalin kullandigi "leash" cizim turu 26.3'te seritli (triangle strip); dortgen boru icin bunun yerine
 * duz renkli dortgen cizim turu kullanildi; isik, rengin parlakligina carpan olarak uygulanir.
 */
public class GasPumpRenderer implements BlockEntityRenderer<GasPumpTopBlockEntity, GasPumpRenderer.State> {
    private static final int HOSE_SEGMENTS = com.mrcrayfish.vehicle.VehicleConfig.HOSE_SEGMENTS;      // orijinal Config.CLIENT.hoseSegments varsayilan
    private static final double MAX_HOSE_DISTANCE = GasPumpBlock.MAX_HOSE_DISTANCE;
    /** Tabanca yukseklik kaymasi (model birimi; 0.30 biraz alcak, 0.40 cok yuksek kaldi). */
    private static final float NOZZLE_LIFT = 0.28F;
    /** Tabanca merkezinin kapak yuzeyinden disa uzakligi (blok). */
    private static final float NOZZLE_OUT = 0.22F;
    private static final net.minecraft.resources.Identifier HOSE_TEXTURE = com.mrcrayfish.vehicle.VehicleMod.id("textures/misc/white.png");
    private static final float HOSE_DIAMETER = 0.0625F;

    public static class State extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public HermiteInterpolator spline;
        public float red = 0.05F;
        public boolean nozzleOnPump;
        /** 3b: tabanca araca takili: tabanca modeli depo girisinde cizilir. */
        public boolean nozzleAtPort;
        public Vec3 portPos = Vec3.ZERO;
        // (sabit asagida: NOZZLE_LIFT)
        public Vec3 portNormal = new Vec3(0.0, 0.0, 1.0);
        public final ItemStackRenderState nozzle = new ItemStackRenderState();
        /** Ekran yazisi (YENI OZELLIK, orijinalde yok): 3 satir + genislikleri; null = ekran yazisi yok. */
        public String[] screen;
        public int[] screenWidth;
        /** Tus etiketleri (doldur / durdur / miktar) + genislikleri. */
        public String[] labels;
        public int[] labelWidth;
        /** Tuslar: en son basilan (turuncu), basma animasyonu (hangi tus, kac tik once). */
        public int lastButton = -1;
        public int pressButton = -1;
        public float pressAge = 100.0F;
    }

    private final Font font;

    public GasPumpRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
    }

    /** mB -> litre yazisi (1 L = 100 mB), tek ondalik; Turkce dilde ondalik virgul. */
    public static String formatLiters(int milliBuckets) {
        String text = String.format(java.util.Locale.ROOT, "%.1f", milliBuckets / 100.0);
        String lang = Minecraft.getInstance().getLanguageManager().getSelected();
        return lang != null && lang.startsWith("tr") ? text.replace('.', ',') : text;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true; // orijinal: INFINITE_EXTENT_AABB (hortum oyuncuya kadar uzanir)
    }

    @Override
    public void extractRenderState(GasPumpTopBlockEntity pump, State state, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(pump, state, partialTick, cameraPos, crumbling);
        state.facing = pump.getBlockState().hasProperty(GasPumpBlock.FACING) ? pump.getBlockState().getValue(GasPumpBlock.FACING) : Direction.NORTH;
        double[] hoseStart = fixRotation(state.facing, 0.620625, 1.05, 0.620625, 1.05);
        HermiteInterpolator.Point start = new HermiteInterpolator.Point(new Vec3(hoseStart[0], 0.6425, hoseStart[1]), new Vec3(0, -5, 0));

        Entity holder = pump.getLevel() != null && pump.getFuelingEntityId() >= 0 ? pump.getLevel().getEntity(pump.getFuelingEntityId()) : null;
        state.red = 0.05F;
        state.nozzleAtPort = false;
        state.lastButton = pump.getLastButton();
        state.pressButton = pump.getPressButton();
        state.pressAge = pump.getLevel() != null && pump.getPressTime() >= 0
                ? (pump.getLevel().getGameTime() - pump.getPressTime()) + partialTick : 100.0F;
        // Ekran yazisi: alt blogun deposundan (sivi adi, litre, yuzde)
        state.screen = null;
        if (pump.getLevel() != null && pump.getLevel().getBlockEntity(pump.getBlockPos().below()) instanceof GasPumpBlockEntity tank) {
            int amount = tank.getAmount();
            boolean empty = tank.getFluidName().isEmpty() || amount <= 0;
            String name = empty ? Component.translatable("vehicle.pump.empty").getString()
                    : Component.translatable("fluid.vehicle." + tank.getFluidName()).getString();
            String liters = Component.translatable("vehicle.pump.liters", formatLiters(empty ? 0 : amount)).getString();
            String percent = Component.translatable("vehicle.pump.percent",
                    Math.round(tank.getCapacity() > 0 ? 100.0F * (empty ? 0 : amount) / tank.getCapacity() : 0.0F)).getString();
            String amountLine = pump.isFilling() || pump.getDeliveredMb() > 0
                    ? Component.translatable("vehicle.pump.progress", formatLiters(pump.getDeliveredMb()), formatLiters(pump.getTargetMb())).getString()
                    : Component.translatable("vehicle.pump.amount", pump.getAmountL()).getString();
            state.screen = new String[]{name, liters, percent, amountLine};
            state.screenWidth = new int[]{this.font.width(name), this.font.width(liters), this.font.width(percent), this.font.width(amountLine)};
            state.labels = new String[]{Component.translatable("vehicle.pump.btn_fill").getString(),
                    Component.translatable("vehicle.pump.btn_stop").getString(),
                    Component.translatable("vehicle.pump.btn_amount").getString()};
            state.labelWidth = new int[]{this.font.width(state.labels[0]), this.font.width(state.labels[1]), this.font.width(state.labels[2])};
        }
        Entity attachedEntity = pump.getLevel() != null && pump.getAttachedEntityId() >= 0 ? pump.getLevel().getEntity(pump.getAttachedEntityId()) : null;
        if (attachedEntity instanceof com.mrcrayfish.vehicle.entity.PoweredVehicleEntity vehicle && holder == null) {
            // 3b: tabanca araca takili: hortum pompadan aracin depo girisine uzanir
            com.mrcrayfish.vehicle.client.FuelPortGeometry.Frame frame = com.mrcrayfish.vehicle.client.FuelPortGeometry.portFrame(vehicle, partialTick);
            Vec3 port = frame.position()
                    .subtract(pump.getBlockPos().getX(), pump.getBlockPos().getY(), pump.getBlockPos().getZ());
            Vec3 normal = frame.normal();
            // Hortum, tabancanin arka ucuna (kapak yuzeyinden disa dogru) baglanir; tabanca ucu girisin icine bakar
            // Tabanca ayni donusle cizilir (asagidaki submit); sapin arka ucu ayni yukari kaymayi da alir
            // Hortum = tabanca modelinin UST borusunun arka ucu (model px 8, 6.8, 16): esya merkezi -0.5, olcek 0.8, NOZZLE_LIFT
            float scale = 0.8F;
            float backY = (6.8F / 16.0F - 0.5F + NOZZLE_LIFT) * scale;
            float backZ = (16.0F / 16.0F - 0.5F) * scale;
            org.joml.Vector3f back = new org.joml.Vector3f(0.0F, backY, backZ)
                    .rotate(new org.joml.Quaternionf().rotationTo(0.0F, 0.0F, -1.0F, (float) -normal.x, (float) -normal.y, (float) -normal.z));
            Vec3 hoseEnd = port.add(normal.scale(NOZZLE_OUT)).add(back.x, back.y, back.z); // sapin arka ucu
            state.spline = new HermiteInterpolator(start, new HermiteInterpolator.Point(hoseEnd, normal.scale(-3.0)));
            state.nozzleOnPump = false;
            state.nozzleAtPort = true;
            state.portPos = port;
            state.portNormal = normal;
            NozzleClient.resolve(state.nozzle, pump.getLevel(), pump.getPaint());
            float red = (float) (port.length() / MAX_HOSE_DISTANCE);
            red = red * red * red * red * red * red;
            state.red = Math.max(red, 0.05F);
        } else if (holder instanceof Player player) {
            Vec3 nozzleVec = nozzlePosition(player, pump.getBlockPos(), partialTick);
            Vec3 look = lookVector(player, partialTick);
            state.spline = new HermiteInterpolator(start, new HermiteInterpolator.Point(nozzleVec, new Vec3(look.x * 3, look.y * 3, look.z * 3)));
            state.nozzleOnPump = false;
            // Orijinal: oyuncu uzaklastikca (mesafe / maks)^6 kadar kirmizi
            double dist = Math.sqrt(player.distanceToSqr(pump.getBlockPos().getX() + 0.5, pump.getBlockPos().getY() + 0.5, pump.getBlockPos().getZ() + 0.5));
            float red = (float) (dist / MAX_HOSE_DISTANCE);
            red = red * red * red * red * red * red;
            state.red = Math.max(red, 0.05F);
        } else {
            double[] nozzlePos = fixRotation(state.facing, 0.345, 1.06, 0.345, 1.06);
            state.spline = new HermiteInterpolator(start, new HermiteInterpolator.Point(new Vec3(nozzlePos[0], 0.1, nozzlePos[1]), new Vec3(0, 3, 0)));
            state.nozzleOnPump = true;
            NozzleClient.resolve(state.nozzle, pump.getLevel(), pump.getPaint());
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.spline == null) {
            return;
        }
        // Hortum: isik parlakligi rengi carpar (cizim turunde isik katmani yok)
        float light = 0.3F + 0.7F * Math.max(LightCoordsUtil.block(state.lightCoords), LightCoordsUtil.sky(state.lightCoords)) / 15.0F;
        float r = state.red * light;
        float g = 0.05F * light;
        float b = 0.05F * light;
        // Hortum: opak + derinlik yazan tur (debugQuads yari saydamdi: arka yuzler/bulutlar hortumun ustunden gorunuyordu)
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(HOSE_TEXTURE), (p, consumer) -> drawHose(state.spline, p, consumer, r, g, b));

        float finalLight = light;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(HOSE_TEXTURE), (p, consumer) -> drawButtons(state, p, consumer, finalLight));

        if (state.screen != null) {
            submitScreen(state, pose, collector);
        }

        if (state.nozzleAtPort) {
            pose.pushPose();
            // Tabanca modeli: ucu +Z (uzunluk 0.8 olcekle 0.4). Ucu girisin icine, govdesi disa bakacak sekilde yuzey normaline gore oturur.
            Vec3 n = state.portNormal;
            pose.translate((float) (state.portPos.x + n.x * NOZZLE_OUT), (float) (state.portPos.y + n.y * NOZZLE_OUT), (float) (state.portPos.z + n.z * NOZZLE_OUT));
            // DUZELTME: modelin AGZI -Z yonunde (elde: ucu oyuncudan uzaga), sapi +Z. Agiz girisin icine, sap disa.
            pose.rotate(new org.joml.Quaternionf().rotationTo(0.0F, 0.0F, -1.0F, (float) -n.x, (float) -n.y, (float) -n.z));
            pose.scale(0.8F, 0.8F, 0.8F);
            pose.translate(0.0F, NOZZLE_LIFT, 0.0F); // agiz modelin altinda (egik uc y ~3.5/16 -> -0.28): giris merkezine hizala (0.14 yetmedi)
            state.nozzle.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }

        if (state.nozzleOnPump) {
            pose.pushPose();
            double[] nozzlePos = fixRotation(state.facing, 0.29, 1.06, 0.29, 1.06);
            pose.translate((float) nozzlePos[0], 0.5F, (float) nozzlePos[1]);
            pose.rotateDegrees(Axis.YP, state.facing.get2DDataValue() * -90.0F);
            pose.rotateDegrees(Axis.YP, 180.0F);
            pose.rotateDegrees(Axis.XP, 90.0F);
            pose.scale(0.8F, 0.8F, 0.8F);
            state.nozzle.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    /**
     * Pompanin ekrani (modelin GUNEY yuzu, z = 14; dokudaki siyah dikdortgen x 4..12, y 4..11 piksel): 3 satir yesil yazi
     * (sivi adi, litre, yuzde), ekrana sigacak sekilde otomatik kuculur. Yon: blok durumunun y donusu (kuzey 0, dogu 90, ...).
     */
    private void submitScreen(State state, PoseStack pose, SubmitNodeCollector collector) {
        int maxWidth = 1;
        for (int w : state.screenWidth) {
            maxWidth = Math.max(maxWidth, w);
        }
        float lineHeight = 9.0F;
        // 3 satir: ekranin ust kismi (model y 6.4..11); en alttaki satir tuslarin etiketleri (model y 4.3..5.8)
        float scale = Math.min(1.25F / 16.0F / lineHeight, (6.2F / 16.0F) / maxWidth); // blok / yazi birimi
        float total = lineHeight * state.screen.length - 1.0F;
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotateDegrees(Axis.YP, -((state.facing.get2DDataValue() + 2) % 4) * 90.0F);
        pose.translate(-0.5F, -0.5F, -0.5F);
        pose.pushPose();
        pose.translate(8.0F / 16.0F, 8.7F / 16.0F, 14.15F / 16.0F);
        pose.scale(scale, -scale, scale);
        for (int i = 0; i < state.screen.length; i++) {
            collector.submitText(pose, -(state.screenWidth[i] / 2.0F), -total / 2.0F + i * lineHeight,
                    Component.literal(state.screen[i]).getVisualOrderText(), false, Font.DisplayMode.NORMAL,
                    LightCoordsUtil.FULL_BRIGHT, 0xFF55FF55, 0, 0);
        }
        pose.popPose();
        // Tus etiketleri: tuslarin (model x 5, 8, 11) hemen ustunde, ortak kucuk olcek
        int labelMax = 1;
        for (int w : state.labelWidth) {
            labelMax = Math.max(labelMax, w);
        }
        float labelScale = Math.min(0.8F / 16.0F / lineHeight, (2.4F / 16.0F) / labelMax);
        float[] labelX = {5.6F, 8.5F, 11.0F};
        for (int i = 0; i < state.labels.length; i++) {
            pose.pushPose();
            pose.translate(labelX[i] / 16.0F, 5.05F / 16.0F, 14.15F / 16.0F);
            pose.scale(labelScale, -labelScale, labelScale);
            collector.submitText(pose, -(state.labelWidth[i] / 2.0F), -lineHeight / 2.0F,
                    Component.literal(state.labels[i]).getVisualOrderText(), false, Font.DisplayMode.NORMAL,
                    LightCoordsUtil.FULL_BRIGHT, 0xFFFFC54C, 0, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    /**
     * Ekranin altindaki 3 CIKINTILI tus (YENI OZELLIK): model x 5 / 8 / 11 merkezli, y 1..3, ekran duzleminden (z 14)
     * 0.8 piksel disari. Basilinca 0.6 piksel iceri gidip geri gelir (~6 tik). En son basilan tus turuncu, digerleri koyu gri.
     * Ekran modelinin on yuzu dondurulmus (blok yonune gore) pose icinde cizilir.
     */
    private static void drawButtons(State state, PoseStack.Pose pose, VertexConsumer consumer, float light) {
        org.joml.Matrix4fc matrix = pose.pose();
        float[] centers = {5.0F, 8.0F, 11.0F};
        float[] halfWidth = {1.5F, 1.4F, 1.4F};
        org.joml.Matrix4f m = new org.joml.Matrix4f(matrix);
        m.translate(0.5F, 0.5F, 0.5F).rotateY((float) Math.toRadians(-((state.facing.get2DDataValue() + 2) % 4) * 90.0F)).translate(-0.5F, -0.5F, -0.5F);
        for (int i = 0; i < 3; i++) {
            float depth = 0.0F;
            if (state.pressButton == i && state.pressAge >= 0.0F && state.pressAge < 6.0F) {
                depth = state.pressAge < 2.0F ? state.pressAge / 2.0F : 1.0F - (state.pressAge - 2.0F) / 4.0F;
            }
            float zFront = (14.0F + 0.8F - 0.6F * depth) / 16.0F;
            float zBack = 14.0F / 16.0F;
            float x0 = (centers[i] - halfWidth[i]) / 16.0F;
            float x1 = (centers[i] + halfWidth[i]) / 16.0F;
            float y0 = 1.0F / 16.0F;
            float y1 = 3.0F / 16.0F;
            boolean active = state.lastButton == i;
            float r = (active ? 0.70F : 0.24F) * light;
            float g = (active ? 0.10F : 0.24F) * light;
            float b = (active ? 0.10F : 0.26F) * light;
            quad(consumer, pose, m, x0, y0, zFront, x1, y0, zFront, x1, y1, zFront, x0, y1, zFront, r, g, b);
            quad(consumer, pose, m, x0, y1, zBack, x1, y1, zBack, x1, y1, zFront, x0, y1, zFront, r * 0.9F, g * 0.9F, b * 0.9F);
            quad(consumer, pose, m, x0, y0, zBack, x1, y0, zBack, x1, y0, zFront, x0, y0, zFront, r * 0.6F, g * 0.6F, b * 0.6F);
            quad(consumer, pose, m, x0, y0, zBack, x0, y1, zBack, x0, y1, zFront, x0, y0, zFront, r * 0.75F, g * 0.75F, b * 0.75F);
            quad(consumer, pose, m, x1, y0, zBack, x1, y1, zBack, x1, y1, zFront, x1, y0, zFront, r * 0.75F, g * 0.75F, b * 0.75F);
        }
    }

    /** Dortgen: iki yone de (ters sirayla) cizilir, boylece yuz yok sayma ayari fark etmez. */
    private static void quad(VertexConsumer c, PoseStack.Pose pose, org.joml.Matrix4fc m, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, float r, float g, float b) {
        c.addVertex(m, ax, ay, az).setColor(r, g, b, 1.0F).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0.0F, 1.0F, 0.0F);
        c.addVertex(m, bx, by, bz).setColor(r, g, b, 1.0F).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0.0F, 1.0F, 0.0F);
        c.addVertex(m, cx, cy, cz).setColor(r, g, b, 1.0F).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0.0F, 1.0F, 0.0F);
        c.addVertex(m, dx, dy, dz).setColor(r, g, b, 1.0F).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0.0F, 1.0F, 0.0F);
        c.addVertex(m, dx, dy, dz).setColor(r, g, b, 1.0F).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0.0F, 1.0F, 0.0F);
        c.addVertex(m, cx, cy, cz).setColor(r, g, b, 1.0F).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0.0F, 1.0F, 0.0F);
        c.addVertex(m, bx, by, bz).setColor(r, g, b, 1.0F).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0.0F, 1.0F, 0.0F);
        c.addVertex(m, ax, ay, az).setColor(r, g, b, 1.0F).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    /** Orijinal drawHose: egri boyunca 4 yuzlu boru. Her ornekte dogrultu (yaw/pitch) egrinin tegetinden; ilk/son uc orijinaldeki gibi komsu dogrultuyu kullanir. */
    private static void drawHose(HermiteInterpolator spline, PoseStack.Pose matrix, VertexConsumer consumer, float red, float green, float blue) {
        float h = HOSE_DIAMETER / 2.0F;
        for (int i = 0; i < spline.getSize() - 1; i++) {
            for (int j = 0; j < HOSE_SEGMENTS; j++) {
                HermiteInterpolator.Result start = spline.get(i, j / (float) HOSE_SEGMENTS);
                HermiteInterpolator.Result end = spline.get(i, (j + 1) / (float) HOSE_SEGMENTS);
                Vec3 startDir = (i == 0 && j == 0) ? end.getDir() : start.getDir();
                Vec3 endDir = (i == spline.getSize() - 2 && j == HOSE_SEGMENTS - 1) ? start.getDir() : end.getDir();
                Matrix4f a = ringMatrix(start.getPoint(), startDir);
                Matrix4f b = ringMatrix(end.getPoint(), endDir);
                float[][] corner = {{h, -h}, {h, h}, {-h, h}, {-h, -h}};
                for (int k = 0; k < 4; k++) {
                    float[] c1 = corner[k];
                    float[] c2 = corner[(k + 1) % 4];
                    vertex(consumer, matrix, a, c1, red, green, blue);
                    vertex(consumer, matrix, a, c2, red, green, blue);
                    vertex(consumer, matrix, b, c2, red, green, blue);
                    vertex(consumer, matrix, b, c1, red, green, blue);
                }
            }
        }
    }

    private static Matrix4f ringMatrix(Vec3 point, Vec3 dir) {
        float yaw = (float) Math.atan2(dir.x, dir.z);
        float pitch = (float) Math.asin(-dir.normalize().y);
        return new Matrix4f().translate((float) point.x, (float) point.y, (float) point.z).rotateY(yaw).rotateX(pitch);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose parent, Matrix4f ring, float[] corner, float r, float g, float b) {
        org.joml.Vector4f v = new org.joml.Vector4f(corner[0], corner[1], 0.0F, 1.0F);
        ring.transform(v);
        // renk zaten isikla carpilmis: tam parlak isik + yukari normal (golgelendirme yok, eski gorunumle ayni ton)
        consumer.addVertex(parent, v.x(), v.y(), v.z()).setColor(r, g, b, 1.0F).setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(parent, 0.0F, 1.0F, 0.0F);
    }

    /** Orijinal CollisionHelper#fixRotation: [x1, z1, x2, z2] bloga gore dondurulur. */
    public static double[] fixRotation(Direction facing, double x1, double z1, double x2, double z2) {
        switch (facing) {
            case WEST -> {
                double origX1 = x1;
                x1 = 1.0 - x2;
                double origZ1 = z1;
                z1 = 1.0 - z2;
                x2 = 1.0 - origX1;
                z2 = 1.0 - origZ1;
            }
            case NORTH -> {
                double origX1 = x1;
                x1 = z1;
                z1 = 1.0 - x2;
                x2 = z2;
                z2 = 1.0 - origX1;
            }
            case SOUTH -> {
                double origX1 = x1;
                x1 = 1.0 - z2;
                double origZ1 = z1;
                z1 = origX1;
                double origX2 = x2;
                x2 = 1.0 - origZ1;
                z2 = origX2;
            }
            default -> {
            }
        }
        return new double[]{x1, z1, x2, z2};
    }

    private static float bodyRotation(Player player, float partialTick) {
        return player.yBodyRotO + (player.yBodyRot - player.yBodyRotO) * partialTick;
    }

    /** Orijinal getNozzlePosition: hortumun oyuncu tarafindaki ucu (pompa blogu gorgul). */
    public static Vec3 nozzlePosition(Player player, BlockPos pos, float partialTick) {
        Vec3 at = player.getPosition(partialTick);
        Vec3 playerVec = new Vec3(at.x - pos.getX(), at.y - pos.getY() + 0.8, at.z - pos.getZ());
        Minecraft mc = Minecraft.getInstance();
        if (player == mc.player && mc.options.getCameraType().isFirstPerson()) {
            return playerVec.add(new Vec3(-0.25, 0.5, -0.25).yRot(-player.getYRot() * 0.017453292F));
        }
        double handSide = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        Vec3 nozzlePos = new Vec3(-0.35 * handSide, -0.025, -0.025);
        if (player instanceof AbstractClientPlayer acp && acp.getSkin().model() == PlayerModelType.SLIM) {
            nozzlePos = nozzlePos.add(0.03 * handSide, -0.03, 0.0);
        }
        nozzlePos = nozzlePos.yRot(-bodyRotation(player, partialTick) * 0.017453292F);
        return playerVec.add(nozzlePos);
    }

    private static Vec3 lookVector(Player player, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (player == mc.player && mc.options.getCameraType().isFirstPerson()) {
            return Vec3.directionFromRotation(0.0F, player.getYRot());
        }
        return Vec3.directionFromRotation(-20.0F, bodyRotation(player, partialTick));
    }
}
