package com.mrcrayfish.vehicle.client;

import com.mrcrayfish.vehicle.ModBlocks;
import com.mrcrayfish.vehicle.ModEntities;
import com.mrcrayfish.vehicle.client.render.JackRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import com.mrcrayfish.vehicle.ModSounds;
import com.mrcrayfish.vehicle.client.input.VehicleInputHandler;
import com.mrcrayfish.vehicle.client.render.vehicle.AtvRenderer;
import com.mrcrayfish.vehicle.client.render.vehicle.AluminumBoatRenderer;
import com.mrcrayfish.vehicle.client.render.vehicle.BikeRenderer;
import com.mrcrayfish.vehicle.client.render.vehicle.JetSkiRenderer;
import com.mrcrayfish.vehicle.client.render.vehicle.LandCarRenderer;
import com.mrcrayfish.vehicle.client.render.vehicle.SpeedBoatRenderer;
import com.mrcrayfish.vehicle.client.render.vehicle.GoKartRenderer;
import com.mrcrayfish.vehicle.client.render.vehicle.GolfCartRenderer;
import com.mrcrayfish.vehicle.client.render.vehicle.OffRoaderRenderer;
import com.mrcrayfish.vehicle.client.render.vehicle.SmartCarRenderer;
import com.mrcrayfish.vehicle.client.render.vehicle.DuneBuggyRenderer;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.sounds.SoundEvent;
import com.mrcrayfish.vehicle.client.render.HeldVehicleLayer;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

public class VehicleModClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRenderers.register(ModEntities.GO_KART, GoKartRenderer::new);
        EntityRenderers.register(ModEntities.ATV, AtvRenderer::new);
        EntityRenderers.register(ModEntities.GOLF_CART, GolfCartRenderer::new);
        EntityRenderers.register(ModEntities.OFF_ROADER, OffRoaderRenderer::new);
        EntityRenderers.register(ModEntities.SMART_CAR, SmartCarRenderer::new);
        EntityRenderers.register(ModEntities.DUNE_BUGGY, DuneBuggyRenderer::new);
        EntityRenderers.register(ModEntities.ALUMINUM_BOAT, AluminumBoatRenderer::new);
        EntityRenderers.register(ModEntities.SPEED_BOAT, SpeedBoatRenderer::new);
        EntityRenderers.register(ModEntities.JET_SKI, JetSkiRenderer::new);
        EntityRenderers.register(ModEntities.SPORTS_PLANE, com.mrcrayfish.vehicle.client.render.vehicle.SportsPlaneRenderer::new);
        // ADIM 16: ortak dort tekerlekli arac cizicisi (direksiyon konumu orijinal renderer dosyalarindan)
        EntityRenderers.register(ModEntities.BUMPER_CAR, c -> new LandCarRenderer<>(c, "bumper_car",
                new LandCarRenderer.Steering("go_kart_steering_wheel", 0.0F, 0.2F, 0.0F, -45.0F, -0.02F, 0.9F, 25.0F)));
        EntityRenderers.register(ModEntities.LAWN_MOWER, c -> new LandCarRenderer<>(c, "lawn_mower",
                new LandCarRenderer.Steering("go_kart_steering_wheel", 0.0F, 0.4F, -0.15F, -45.0F, 0.0F, 0.9F, 25.0F)));
        EntityRenderers.register(ModEntities.TRACTOR, c -> new LandCarRenderer<>(c, "tractor",
                new LandCarRenderer.Steering("go_kart_steering_wheel", 0.0F, 0.66F, -0.475F, -67.5F, -0.02F, 0.9F, 25.0F), true));
        EntityRenderers.register(ModEntities.SHOPPING_CART, c -> new LandCarRenderer<>(c, "shopping_cart", null));
        EntityRenderers.register(ModEntities.MOPED, c -> new BikeRenderer<>(c, "moped", 11.5F, false, true, false,
                new BikeRenderer.Part("moped_handles", 0.0F, (12.2739F - 8.0F) * 0.0625F, (16.4071F - 8.0F) * 0.0625F),
                new BikeRenderer.Part("moped_mud_guard", 0.0F, (4.1044F - 8.0F) * 0.0625F, (19.8181F - 8.0F) * 0.0625F)));
        EntityRenderers.register(ModEntities.MINI_BIKE, c -> new BikeRenderer<>(c, "mini_bike", 10.5F, true, false, true,
                new BikeRenderer.Part("mini_bike_handles", 0.0F, 0.0F, 0.0F)));
        EntityRenderers.register(ModEntities.DIRT_BIKE, c -> new BikeRenderer<>(c, "dirt_bike", 10.5F, true, true, true,
                new BikeRenderer.Part("dirt_bike_handles", 0.0F, 0.0F, 0.0F)));
        EntityRenderers.register(ModEntities.MINI_BUS, c -> new LandCarRenderer<>(c, "mini_bus",
                new LandCarRenderer.Steering("go_kart_steering_wheel", -0.2825F, 0.225F, 1.0625F, -67.5F, -0.02F, 0.75F, 25.0F)));
        BlockEntityRendererRegistry.register(ModBlocks.JACK_BLOCK_ENTITY, JackRenderer::new);
        // Arac sandigi: duvarlar disa duser, arac buyuyup doner (orijinal VehicleCrateRenderer)
        BlockEntityRendererRegistry.register(ModBlocks.VEHICLE_CRATE_BLOCK_ENTITY, com.mrcrayfish.vehicle.client.render.VehicleCrateRenderer::new);
        // Benzin pompasi: ust blok = tabanca + hortum, alt blok = camdaki sivi (orijinal GasPumpRenderer / GasPumpTankRenderer)
        BlockEntityRendererRegistry.register(ModBlocks.GAS_PUMP_TOP_BLOCK_ENTITY, com.mrcrayfish.vehicle.client.render.GasPumpRenderer::new);
        BlockEntityRendererRegistry.register(ModBlocks.GAS_PUMP_BLOCK_ENTITY, com.mrcrayfish.vehicle.client.render.GasPumpTankRenderer::new);
        // Yakit varili: egilip bakinca doluluk cubugu + sivi adi etiketi (orijinal FuelDrumRenderer)
        BlockEntityRendererRegistry.register(ModBlocks.FUEL_DRUM_BLOCK_ENTITY, com.mrcrayfish.vehicle.client.render.FuelDrumRenderer::new);
        ClientTickEvents.END_CLIENT_TICK.register(FuelPortClient::onClientTick); // depo kapagi + pompa/bidon dolumu
        ClientTickEvents.END_CLIENT_TICK.register(TrailerClient::onClientTick); // Tur 4: romork tiklamasi
        // Tur 4: romorklar (orijinal ClientHandler#registerVehicleRenderer) + envanter esleme
        EntityRenderers.register(ModEntities.VEHICLE_TRAILER, c -> new com.mrcrayfish.vehicle.client.render.vehicle.TrailerRenderer<>(c, com.mrcrayfish.vehicle.client.render.vehicle.TrailerRenderer.Kind.VEHICLE, "vehicle_trailer"));
        EntityRenderers.register(ModEntities.STORAGE_TRAILER, c -> new com.mrcrayfish.vehicle.client.render.vehicle.TrailerRenderer<>(c, com.mrcrayfish.vehicle.client.render.vehicle.TrailerRenderer.Kind.STORAGE, "storage_trailer"));
        EntityRenderers.register(ModEntities.FLUID_TRAILER, c -> new com.mrcrayfish.vehicle.client.render.vehicle.TrailerRenderer<>(c, com.mrcrayfish.vehicle.client.render.vehicle.TrailerRenderer.Kind.FLUID, "fluid_trailer"));
        EntityRenderers.register(ModEntities.SEEDER, c -> new com.mrcrayfish.vehicle.client.render.vehicle.TrailerRenderer<>(c, com.mrcrayfish.vehicle.client.render.vehicle.TrailerRenderer.Kind.SEEDER, "seeder"));
        EntityRenderers.register(ModEntities.FERTILIZER, c -> new com.mrcrayfish.vehicle.client.render.vehicle.TrailerRenderer<>(c, com.mrcrayfish.vehicle.client.render.vehicle.TrailerRenderer.Kind.FERTILIZER, "fertilizer"));
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
                com.mrcrayfish.vehicle.common.VehiclePackets.TrailerInventoryPayload.TYPE, (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null && context.client().level.getEntity(payload.entityId()) instanceof com.mrcrayfish.vehicle.entity.InventoryTrailerEntity inv) {
                        inv.setClientItems(payload.items());
                    }
                }));
        // Boyanabilir bloklar (is tezgahi, pompa): sari/turuncu kisimlar blok varligindaki renkle boyanir
        net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry.register(java.util.List.of(new PaintTint()),
                com.mrcrayfish.vehicle.ModBlocks.WORKSTATION, com.mrcrayfish.vehicle.ModBlocks.GAS_PUMP);
        SprayCanClient.init(); // sprey boya: renk kodu ipucu
        ClientTickEvents.END_CLIENT_TICK.register(SprayCanClient::onClientTick); // sprey boya: salla sesi
        ClientTickEvents.END_CLIENT_TICK.register(com.mrcrayfish.vehicle.client.FuelLeakClient::onClientTick); // acik kapak: yakit damlasi
        com.mrcrayfish.vehicle.client.FuelGaugeHud.register(); // surerken sag altta yakit gostergesi
        com.mrcrayfish.vehicle.client.DriveHud.register(); // orijinal hiz gostergesi (BPS) sol ustte
        com.mrcrayfish.vehicle.client.ItemTooltips.init(); // esya ipuclari (SHIFT aciklama, motor, bidon, varil)
        // Tur 3: sivi gorunumleri (durgun / akan / kenar dokulari, renk carpani beyaz)
        for (com.mrcrayfish.vehicle.fluid.ModFluids.Set set : new com.mrcrayfish.vehicle.fluid.ModFluids.Set[]{
                com.mrcrayfish.vehicle.fluid.ModFluids.FUELIUM, com.mrcrayfish.vehicle.fluid.ModFluids.BLAZE_JUICE,
                com.mrcrayfish.vehicle.fluid.ModFluids.ENDER_SAP}) {
            net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry.register(set.still, set.flowing,
                    new net.minecraft.client.renderer.block.FluidModel.Unbaked(
                            new net.minecraft.client.resources.model.sprite.Material(com.mrcrayfish.vehicle.VehicleMod.id("block/" + set.name + "_still")),
                            new net.minecraft.client.resources.model.sprite.Material(com.mrcrayfish.vehicle.VehicleMod.id("block/" + set.name + "_flowing")),
                            new net.minecraft.client.resources.model.sprite.Material(com.mrcrayfish.vehicle.VehicleMod.id("block/" + set.name + "_overlay")),
                            state -> 0xFFFFFFFF));
        }
        // Is tezgahi: envanterli menu ekrani (orijinal WorkstationScreen)
        net.minecraft.client.gui.screens.MenuScreens.register(com.mrcrayfish.vehicle.ModMenus.WORKSTATION,
                com.mrcrayfish.vehicle.client.screen.WorkstationScreen::new);
        net.minecraft.client.gui.screens.MenuScreens.register(com.mrcrayfish.vehicle.ModMenus.EDIT_VEHICLE,
                com.mrcrayfish.vehicle.client.screen.EditVehicleScreen::new);
        // Sivi makineleri: ekranlar (orijinal FluidExtractorScreen / FluidMixerScreen) + cikarici cam bolmesindeki sivi
        net.minecraft.client.gui.screens.MenuScreens.register(com.mrcrayfish.vehicle.ModMenus.FLUID_EXTRACTOR,
                com.mrcrayfish.vehicle.client.screen.FluidExtractorScreen::new);
        net.minecraft.client.gui.screens.MenuScreens.register(com.mrcrayfish.vehicle.ModMenus.FLUID_MIXER,
                com.mrcrayfish.vehicle.client.screen.FluidMixerScreen::new);
        BlockEntityRendererRegistry.register(ModBlocks.FLUID_EXTRACTOR_BLOCK_ENTITY, com.mrcrayfish.vehicle.client.render.FluidExtractorRenderer::new);
        BlockEntityRendererRegistry.register(ModBlocks.FLUID_PUMP_BLOCK_ENTITY, com.mrcrayfish.vehicle.client.render.FluidPumpRenderer::new);
        com.mrcrayfish.vehicle.client.input.ModKeys.init(); // Tur 1: H korna, C koltuk degistir
        ClientTickEvents.END_CLIENT_TICK.register(VehicleInputHandler::onClientTick);
        // ADIM 13: araci kucaga alma (kol animasyonu, firlatma) + kucaktaki araci oyuncunun ustunde ciz
        ClientTickEvents.END_CLIENT_TICK.register(HeldVehicleClient::onClientTick);
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
            if (entityRenderer instanceof AvatarRenderer<?> avatarRenderer) {
                @SuppressWarnings("unchecked")
                RenderLayerParent<AvatarRenderState, PlayerModel> parent = (RenderLayerParent<AvatarRenderState, PlayerModel>) (Object) avatarRenderer;
                helper.register(new HeldVehicleLayer(parent));
                helper.register(new com.mrcrayfish.vehicle.client.render.NozzleHandLayer(parent));
            }
        });

        // Motor sesi: arac istemciye yuklenince bir donguli ses ornegi baslat (arac kalkinca kendini durdurur).
        // ADIM 14: ses bazen hic baslamiyordu (tekne ilk testte sessizdi); bu yuzden her tick'te "yakindaki arac icin ses calisiyor mu"
        // kontrol edilir, calismiyorsa yeniden baslatilir (asagida).
        ClientTickEvents.END_CLIENT_TICK.register(VehicleModClient::ensureEngineSounds);
        ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof PoweredVehicleEntity vehicle) {
                startEngineSound(vehicle);
            }
        });
    }

    private static final java.util.Map<Integer, EngineSoundInstance> ENGINE_SOUNDS = new java.util.HashMap<>();

    private static void ensureEngineSounds(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            ENGINE_SOUNDS.clear();
            HORN_SOUNDS.clear();
            return;
        }
        for (net.minecraft.world.entity.Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof PoweredVehicleEntity vehicle && !vehicle.isRemoved() && vehicle.distanceToSqr(mc.player) < 24.0 * 24.0) {
                EngineSoundInstance current = ENGINE_SOUNDS.get(vehicle.getId());
                if (current == null || !mc.getSoundManager().isActive(current)) {
                    startEngineSound(vehicle);
                }
            }
            // Tur 1: korna sesi (orijinal VehicleHelper: aracta biri varken korna sesi ornegi calisir)
            if (entity instanceof PoweredVehicleEntity vehicle && !vehicle.isRemoved() && vehicle.getHorn()
                    && vehicle.distanceToSqr(mc.player) < 64.0 * 64.0) {
                HornSoundInstance horn = HORN_SOUNDS.get(vehicle.getId());
                if (horn == null || !mc.getSoundManager().isActive(horn)) {
                    horn = new HornSoundInstance(vehicle);
                    HORN_SOUNDS.put(vehicle.getId(), horn);
                    mc.getSoundManager().play(horn);
                }
            }
        }
        ENGINE_SOUNDS.keySet().removeIf(id -> !(mc.level.getEntity(id) instanceof PoweredVehicleEntity));
        HORN_SOUNDS.keySet().removeIf(id -> !(mc.level.getEntity(id) instanceof PoweredVehicleEntity));
    }

    private static final java.util.Map<Integer, HornSoundInstance> HORN_SOUNDS = new java.util.HashMap<>();

    private static void startEngineSound(PoweredVehicleEntity vehicle) {
        net.minecraft.world.entity.Entity entity = vehicle;
        {
            SoundEvent sound = null;
            if (entity.getType() == ModEntities.GO_KART) {
                sound = ModSounds.ENTITY_GO_KART_ENGINE;
            } else if (entity.getType() == ModEntities.ATV) {
                sound = ModSounds.ENTITY_ATV_ENGINE;
            } else if (entity.getType() == ModEntities.GOLF_CART) {
                sound = ModSounds.ENTITY_BUMPER_CAR_ENGINE; // orijinal GolfCartEntity#getEngineSound
            } else if (entity.getType() == ModEntities.OFF_ROADER) {
                sound = ModSounds.ENTITY_SPEED_BOAT_ENGINE; // orijinal OffRoaderEntity#getEngineSound
            } else if (entity.getType() == ModEntities.SMART_CAR) {
                sound = ModSounds.ENTITY_BUMPER_CAR_ENGINE; // orijinal SmartCarEntity#getEngineSound
            } else if (entity.getType() == ModEntities.DUNE_BUGGY) {
                sound = ModSounds.ENTITY_BUMPER_CAR_ENGINE; // orijinal DuneBuggyEntity#getEngineSound
            } else if (entity.getType() == ModEntities.ALUMINUM_BOAT) {
                sound = ModSounds.ENTITY_SPEED_BOAT_ENGINE; // orijinal AluminumBoatEntity#getEngineSound
            } else if (entity.getType() == ModEntities.SPEED_BOAT) {
                sound = ModSounds.ENTITY_SPEED_BOAT_ENGINE; // orijinal SpeedBoatEntity#getEngineSound
            } else if (entity.getType() == ModEntities.JET_SKI) {
                sound = ModSounds.ENTITY_SPEED_BOAT_ENGINE; // orijinal JetSkiEntity#getEngineSound
            } else if (entity.getType() == ModEntities.SPORTS_PLANE) {
                sound = ModSounds.ENTITY_SPORTS_PLANE_ENGINE; // orijinal SportsPlaneEntity#getEngineSound
            } else if (entity.getType() == ModEntities.BUMPER_CAR) {
                sound = ModSounds.ENTITY_BUMPER_CAR_ENGINE; // orijinal BumperCarEntity#getEngineSound
            } else if (entity.getType() == ModEntities.LAWN_MOWER) {
                sound = ModSounds.ENTITY_ATV_ENGINE; // orijinal LawnMowerEntity#getEngineSound
            } else if (entity.getType() == ModEntities.TRACTOR) {
                sound = ModSounds.ENTITY_TRACTOR_ENGINE;
            } else if (entity.getType() == ModEntities.MINI_BUS) {
                sound = ModSounds.ENTITY_MINI_BUS_ENGINE;
            } else if (entity.getType() == ModEntities.MOPED) {
                sound = ModSounds.ENTITY_MOPED_ENGINE;
            } else if (entity.getType() == ModEntities.MINI_BIKE) {
                sound = ModSounds.ENTITY_GO_KART_ENGINE;
            } else if (entity.getType() == ModEntities.DIRT_BIKE) {
                sound = ModSounds.ENTITY_DIRT_BIKE_ENGINE;
            }
            if (sound != null) {
                EngineSoundInstance instance = new EngineSoundInstance(vehicle, sound);
                ENGINE_SOUNDS.put(vehicle.getId(), instance);
                Minecraft.getInstance().getSoundManager().play(instance);
            }
        }
    }
}
