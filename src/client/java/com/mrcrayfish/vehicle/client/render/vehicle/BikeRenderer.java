package com.mrcrayfish.vehicle.client.render.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import com.mrcrayfish.vehicle.entity.WheelType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;

/**
 * ORTAK motosiklet cizici (ADIM 16): moped, mini bike, dirt bike. Orijinal MiniBike/DirtBike/MopedRenderer: govde + on takim
 * (gidon + on tekerlek, direksiyonla birlikte doner; donme ekseni pivotZ) + arka tekerlek (x = 0, tek tekerlek).
 * Direksiyon donusu ortak kural (SteeringTurn x3). Motor gorunumu, zincir/sandik (moped) ve yan yatma henuz yok.
 */
public class BikeRenderer<T extends PoweredVehicleEntity> extends EntityRenderer<T, BikeRenderer.BikeState> {
    public static class BikeState extends EntityRenderState {
        public final ItemStackRenderState body = new ItemStackRenderState();
        public final ItemStackRenderState[] parts = new ItemStackRenderState[3];
        public final ItemStackRenderState wheel = new ItemStackRenderState();
        public final ItemStackRenderState chest = new ItemStackRenderState();
        public boolean hasChest;
        public final EngineModels.State engine = new EngineModels.State();
        public final FuelPortModels.State fuelPort = new FuelPortModels.State();
        public int color = 16383998;
        public boolean hasWheels = true;
        public int wheelColor = -1;
        public int wheelType = -1;
        public float yaw;
        public float lean;
        public float wheelie; // Tur 2: sahlanma 0..1
        public float wheelAngle;
        public float frontWheelRotation;
        public float rearWheelRotation;

        public BikeState() {
            for (int i = 0; i < this.parts.length; i++) {
                this.parts[i] = new ItemStackRenderState();
            }
        }
    }

    /** On takimin bir parcasi (items/ altindaki model adi, govde cercevesinde konum, blok). */
    public record Part(String item, float x, float y, float z) {}

    private static final float PX = 0.0625F;

    /** Orijinal AbstractMotorcycleRenderer: yana yatma = (donus acisi / 45) * (hiz / en cok hiz) * -20 derece (surucu de ayni acida yatar). */
    public static float leanDegrees(PoweredVehicleEntity bike, float partialTick) {
        float speed = net.minecraft.util.Mth.lerp(partialTick, bike.prevCurrentSpeed, bike.currentSpeed) / bike.getMaxSpeed();
        float turn = net.minecraft.util.Mth.lerp(partialTick, bike.prevTurnAngle, bike.turnAngle) / 45.0F;
        return turn * speed * -20.0F;
    }
    /** Motosiklet gidon donus carpani (orijinal degerin kac kati). */
    private static final float BIKE_BOOST = 1.5F;

    private final String bodyItem;
    private final Part[] partDefs;
    private final float pivotZ;           // direksiyon donme ekseni (1/16 blok)
    private final boolean flipFrontWheel; // on tekerlek 180 derece donuk mu (mini bike, dirt bike)
    private final boolean frontWheelUsesOffsetY;
    private final RenderGeometry geo;
    private final VehicleProperties properties;
    private final boolean renderEngine;
    private final VehicleProperties.Wheel frontWheel;
    private final VehicleProperties.Wheel rearWheel;
    private final ItemModelResolver itemModelResolver;
    private ItemStack bodyStack;
    private ItemStack[] partStacks;
    private ItemStack[] wheelStacks;

    public BikeRenderer(EntityRendererProvider.Context context, String name, float pivotZ, boolean flipFrontWheel,
                        boolean frontWheelUsesOffsetY, boolean renderEngine, Part... parts) {
        super(context);
        this.renderEngine = renderEngine;
        this.itemModelResolver = context.getItemModelResolver();
        this.bodyItem = name + "_body";
        this.partDefs = parts;
        this.pivotZ = pivotZ;
        this.flipFrontWheel = flipFrontWheel;
        this.frontWheelUsesOffsetY = frontWheelUsesOffsetY;
        VehicleProperties properties = VehicleProperties.get(name);
        this.properties = properties;
        this.geo = new RenderGeometry(properties);
        this.frontWheel = properties.getAxleWheel(true);
        this.rearWheel = properties.getAxleWheel(false);
    }

    private static ItemStack modelStack(String itemDefinitionName) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, VehicleMod.id(itemDefinitionName));
        return stack;
    }

    @Override
    public BikeState createRenderState() {
        return new BikeState();
    }

    @Override
    public void extractRenderState(T entity, BikeState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yaw = entity.getRenderYaw(partialTick);
        state.lean = leanDegrees(entity, partialTick);
        state.wheelie = entity.canWheelie() ? entity.getWheelieProgress(partialTick) : 0.0F;
        state.wheelAngle = entity.getRenderWheelAngle(partialTick);
        state.frontWheelRotation = entity.getRenderFrontWheelRotation(partialTick);
        state.rearWheelRotation = entity.getRenderRearWheelRotation(partialTick);
        state.color = entity.getColor();
        state.hasWheels = entity.hasWheels();
        state.wheelColor = entity.getWheelColor();
        WheelType wheelType = entity.getWheelType();
        state.wheelType = wheelType != null ? wheelType.ordinal() : -1;

        if (this.bodyStack == null) {
            this.bodyStack = modelStack(this.bodyItem);
            this.partStacks = new ItemStack[this.partDefs.length];
            for (int i = 0; i < this.partDefs.length; i++) {
                this.partStacks[i] = modelStack(this.partDefs[i].item());
            }
            WheelType[] types = WheelType.values();
            this.wheelStacks = new ItemStack[types.length];
            for (int i = 0; i < types.length; i++) {
                this.wheelStacks[i] = modelStack(types[i].name().toLowerCase(java.util.Locale.ROOT) + "_wheel");
            }
        }
        this.bodyStack.set(DataComponents.DYED_COLOR, new DyedItemColor(state.color));
        this.itemModelResolver.updateForNonLiving(state.body, this.bodyStack, ItemDisplayContext.NONE, entity);
        FuelPortModels.extract(entity, this.itemModelResolver, state.fuelPort);
        if (this.renderEngine) {
            EngineModels.extract(entity, this.properties, this.itemModelResolver, state.engine);
        } else {
            state.engine.visible = false;
        }
        for (int i = 0; i < this.partStacks.length; i++) {
            // Orijinal renderDamagedPart: gidon / on camurluk da govdeyle ayni renge boyanir
            this.partStacks[i].set(DataComponents.DYED_COLOR, new DyedItemColor(state.color));
            this.itemModelResolver.updateForNonLiving(state.parts[i], this.partStacks[i], ItemDisplayContext.NONE, entity);
        }
        int wheelIndex = state.wheelType >= 0 && state.wheelType < this.wheelStacks.length ? state.wheelType : 0;
        ItemStack wheelStack = this.wheelStacks[wheelIndex];
        if (state.wheelColor >= 0) {
            wheelStack.set(DataComponents.DYED_COLOR, new DyedItemColor(state.wheelColor));
        } else {
            wheelStack.remove(DataComponents.DYED_COLOR);
        }
        this.itemModelResolver.updateForNonLiving(state.wheel, wheelStack, ItemDisplayContext.NONE, entity);
        // ADIM 49: moped arka sandigi (orijinal MopedRenderer: govdenin arkasinda yarim boy sandik)
        state.hasChest = entity instanceof com.mrcrayfish.vehicle.entity.vehicle.MopedEntity moped && moped.hasChest();
        if (state.hasChest) {
            this.itemModelResolver.updateForNonLiving(state.chest, new ItemStack(Items.CHEST), ItemDisplayContext.NONE, entity);
        }
    }

    @Override
    public void submit(BikeState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        int light = state.lightCoords;

        pose.pushPose();
        pose.rotateDegrees(Axis.YP, -state.yaw);
        pose.rotateDegrees(Axis.ZP, state.lean);
        pose.scale(this.geo.bodyScale, this.geo.bodyScale, this.geo.bodyScale);
        if (state.wheelie > 0.0F) {
            // Tur 2, orijinal AbstractMotorcycleRenderer: arka aksin yere bastigi nokta etrafinda -30 derece (on tekerlek kalkar)
            float rearZ = (float) this.properties.getRearAxle() * PX;
            pose.translate(0.0F, 0.0F, rearZ);
            pose.rotateDegrees(Axis.XP, -30.0F * state.wheelie);
            pose.translate(0.0F, 0.0F, -rearZ);
        }

        if (state.hasChest) {
            pose.pushPose();
            pose.translate(0.0F, 0.875F, -0.55F);
            pose.rotateDegrees(Axis.YP, 180.0F);
            pose.scale(0.5F, 0.5F, 0.5F);
            state.chest.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }

        pose.pushPose();
        pose.translate(0.0F, this.geo.bodyY, 0.0F);
        state.body.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        FuelPortModels.submit(state.fuelPort, pose, collector, state.lightCoords);
        EngineModels.submit(state.engine, this.properties, pose, collector, light);

        // On takim: direksiyon ekseni etrafinda doner (gidon + on tekerlek)
        pose.pushPose();
        pose.translate(0.0F, 0.0F, this.pivotZ * PX);
        pose.rotateDegrees(Axis.XP, -22.5F);
        // Kullanici testi (ADIM 16): motosiklet gidonu x3 ile cok genis donuyordu -> bisikletlerde sadece x1.5 (orijinalin 1.5 kati)
        pose.rotateDegrees(Axis.YP, SteeringTurn.degrees(state.wheelAngle, 25.0F) / SteeringTurn.BOOST * BIKE_BOOST);
        pose.rotateDegrees(Axis.XP, 22.5F);
        pose.translate(0.0F, 0.0F, -this.pivotZ * PX);
        for (int i = 0; i < this.partDefs.length; i++) {
            Part part = this.partDefs[i];
            pose.pushPose();
            pose.translate(part.x(), part.y(), part.z());
            state.parts[i].submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        if (state.hasWheels && this.frontWheel != null) {
            float fy = this.geo.wheelY - this.geo.bodyY + (this.frontWheelUsesOffsetY ? (float) this.frontWheel.offsetY() * PX : 0.0F);
            pose.pushPose();
            pose.translate((float) this.frontWheel.offsetX() * PX, fy, (float) this.frontWheel.offsetZ() * PX);
            pose.rotateDegrees(Axis.XP, -state.frontWheelRotation);
            float f = WheelSize.factor(state.wheelType);
            pose.scale(this.frontWheel.scaleX() * f, this.frontWheel.scaleY() * f, this.frontWheel.scaleZ() * f);
            if (this.flipFrontWheel) {
                pose.rotateDegrees(Axis.YP, 180.0F);
            }
            state.wheel.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
        pose.popPose();

        // Arka tekerlek (x = 0)
        if (state.hasWheels && this.rearWheel != null) {
            pose.pushPose();
            pose.translate((float) this.rearWheel.offsetX() * PX, this.geo.wheelY + (float) this.rearWheel.offsetY() * PX,
                    (float) this.rearWheel.offsetZ() * PX);
            pose.rotateDegrees(Axis.XP, -state.rearWheelRotation);
            float f = WheelSize.factor(state.wheelType);
            pose.scale(this.rearWheel.scaleX() * f, this.rearWheel.scaleY() * f, this.rearWheel.scaleZ() * f);
            state.wheel.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
    }
}