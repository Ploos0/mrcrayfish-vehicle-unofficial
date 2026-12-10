package com.mrcrayfish.vehicle.client.render.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import com.mrcrayfish.vehicle.entity.WheelType;
import com.mrcrayfish.vehicle.entity.vehicle.GoKartEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Go-kart cizici. Orijinal: GoKartRenderer + AbstractLandVehicleRenderer (donusum zinciri BIREBIR).
 *
 * Teknik: modeller Blockbench JSON ("models/vehicle/*.json"). Bunlari bir ESYA modeli gibi cizeriz:
 * sahte bir ItemStack (ITEM_MODEL bileseni -> items/go_kart_body.json) ItemModelResolver ile
 * ItemStackRenderState'e cevrilir, submit ile cizilir. Boyut: model 0..16 -> -0.5..0.5 blok (eski rehber ile ayni).
 *
 * Adim 4c: govde rengi aracin boyasindan; tekerlekler yalniz takiliyken cizilir. Adim 4d: tekerlek GORUNUMU takili tekerlek turune gore (items/<tur>_wheel.json).
 */
public class GoKartRenderer extends EntityRenderer<GoKartEntity, GoKartRenderState> {
    private static final float WHEEL_WIDTH = 4.0F; // orijinal varsayilan Wheel genisligi
    // Asagidakiler go_kart.json'dan (VehicleProperties), RenderGeometry ile hesaplanir:
    // axleOffset -2.5, wheelOffset = 8*0.8/2 = 3.2 -> govde 0.5 + (axle + wheel)/16; tekerlek merkezi yerden 0.2 blok.
    private final RenderGeometry geo = new RenderGeometry(VehicleProperties.get("go_kart"));

    private final ItemModelResolver itemModelResolver;
    // NOT: ItemStack burada (yapici asamasinda) OLUSTURULAMAZ: esya bilesenleri o an bagli degil ("Components not bound yet").
    // Bu yuzden ilk cizimde tembel olusturulur.
    private ItemStack bodyStack;
    private ItemStack steeringWheelStack;
    private final com.mrcrayfish.vehicle.entity.VehicleProperties engineProperties = com.mrcrayfish.vehicle.entity.VehicleProperties.get("go_kart");
    private ItemStack[] wheelStacks; // takili tekerlek turune gore model (WheelType sirasiyla)

    public GoKartRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
    }

    /** ITEM_MODEL bileseniyle "assets/vehicle/items/<ad>.json" tanimini gosteren sahte esya. */
    private static ItemStack modelStack(String itemDefinitionName) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, VehicleMod.id(itemDefinitionName));
        return stack;
    }

    @Override
    public GoKartRenderState createRenderState() {
        return new GoKartRenderState();
    }

    @Override
    public void extractRenderState(GoKartEntity entity, GoKartRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yaw = entity.getRenderYaw(partialTick);
        state.wheelAngle = entity.getRenderWheelAngle(partialTick);
        state.frontWheelRotation = entity.getRenderFrontWheelRotation(partialTick);
        state.rearWheelRotation = entity.getRenderRearWheelRotation(partialTick);
        state.color = entity.getColor();
        state.hasWheels = entity.hasWheels();
        state.wheelColor = entity.getWheelColor();
        WheelType wheelType = entity.getWheelType();
        state.wheelType = wheelType != null ? wheelType.ordinal() : -1;

        if (this.bodyStack == null) {
            this.bodyStack = modelStack("go_kart_body");
            this.steeringWheelStack = modelStack("go_kart_steering_wheel");
            WheelType[] types = WheelType.values();
            this.wheelStacks = new ItemStack[types.length];
            for (int i = 0; i < types.length; i++) {
                this.wheelStacks[i] = modelStack(types[i].name().toLowerCase(java.util.Locale.ROOT) + "_wheel"); // items/standard_wheel.json ...
            }
        }
        // Boya: dyed_color bileseni -> items/go_kart_body.json icindeki "minecraft:dye" renk tonu
        this.bodyStack.set(DataComponents.DYED_COLOR, new DyedItemColor(state.color));
        this.itemModelResolver.updateForNonLiving(state.body, this.bodyStack, ItemDisplayContext.NONE, entity);
        this.itemModelResolver.updateForNonLiving(state.steeringWheel, this.steeringWheelStack, ItemDisplayContext.NONE, entity);
        EngineModels.extract(entity, this.engineProperties, this.itemModelResolver, state.engine);
        FuelPortModels.extract(entity, this.itemModelResolver, state.fuelPort);
        int wheelIndex = state.wheelType >= 0 && state.wheelType < this.wheelStacks.length ? state.wheelType : 0;
        // Tekerlek boyasi: -1 = boyasiz (renk bileseni kaldirilir), aksi halde dyed_color -> items/<tur>_wheel.json "minecraft:dye" tonu
        ItemStack wheelStack = this.wheelStacks[wheelIndex];
        if (state.wheelColor >= 0) {
            wheelStack.set(DataComponents.DYED_COLOR, new DyedItemColor(state.wheelColor));
        } else {
            wheelStack.remove(DataComponents.DYED_COLOR);
        }
        this.itemModelResolver.updateForNonLiving(state.wheel, wheelStack, ItemDisplayContext.NONE, entity);
    }

    @Override
    public void submit(GoKartRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        int light = state.lightCoords;

        pose.pushPose();
        // Arac yonu: yaw 0 = guney (+z); model onu +z'de. Orijinal: -yaw
        pose.rotateDegrees(Axis.YP, -state.yaw);

        // ---- Govde + direksiyon simidi
        pose.pushPose();
        pose.translate(0.0F, this.geo.bodyY, 0.0F);
        state.body.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        EngineModels.submit(state.engine, this.engineProperties, pose, collector, light);
        FuelPortModels.submit(state.fuelPort, pose, collector, light);

        pose.pushPose();
        pose.translate(0.0F, 0.09F, 0.49F);
        pose.rotateDegrees(Axis.XP, -45.0F);
        pose.translate(0.0F, -0.02F, 0.0F);
        pose.scale(0.9F, 0.9F, 0.9F);
        float turnRotation = SteeringTurn.degrees(state.wheelAngle, 25.0F); // orijinal 25, ortak kural x3
        pose.rotateDegrees(Axis.YP, turnRotation);
        state.steeringWheel.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
        pose.popPose();

        // ---- Tekerlekler (4 adet; on tekerlekler donus acisini da uygular). Takili degilse cizilmez.
        if (state.hasWheels) {
            this.submitWheel(state, pose, collector, light, -1, true);
            this.submitWheel(state, pose, collector, light, 1, true);
            this.submitWheel(state, pose, collector, light, -1, false);
            this.submitWheel(state, pose, collector, light, 1, false);
        }

        pose.popPose();
    }

    /** Orijinal AbstractLandVehicleRenderer#renderWheel. side: -1 sol, +1 sag. */
    private void submitWheel(GoKartRenderState state, PoseStack pose, SubmitNodeCollector collector, int light, int side, boolean front) {
        pose.pushPose();
        pose.translate(this.geo.wheelX * side, this.geo.wheelY, front ? this.geo.frontZ : this.geo.rearZ);
        if (front) {
            pose.rotateDegrees(Axis.YP, state.wheelAngle);
        }
        pose.rotateDegrees(Axis.XP, -(front ? state.frontWheelRotation : state.rearWheelRotation));
        pose.translate(((WHEEL_WIDTH * this.geo.wheelScale) / 2.0F) * 0.0625F * side, 0.0F, 0.0F);
        // Tekerlek boyu: tum turler standart tekerlek boyunda (WheelSize, ortak/otomatik) x go-kart'in kendi tekerlek olcegi.
        float s = this.geo.wheelScale * WheelSize.factor(state.wheelType);
        pose.scale(s, s, s);
        if (side > 0) {
            pose.rotateDegrees(Axis.YP, 180.0F);
        }
        state.wheel.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
