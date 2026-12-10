package com.mrcrayfish.vehicle;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Unofficial Fabric 26.3 port of MrCrayfish's Vehicle Mod (GPL-3.0).
 * Durum icin PORTING.md'ye bakin.
 */
public class VehicleMod implements ModInitializer {
    public static final String MOD_ID = "vehicle";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.init();
        ModItems.init();
        ModRecipes.init(); // sprey boya: renk verme + yeniden doldurma tarifleri
        com.mrcrayfish.vehicle.fluid.ModFluids.init(); // Tur 3: sivilar (bloklardan once)
        ModBlocks.init();
        ModMenus.init(); // Is tezgahi menusu
        ModEntities.init();
        ModCreativeTab.init();
        com.mrcrayfish.vehicle.common.HeldVehicle.init(); // ADIM 13: araci kucaga alma
        com.mrcrayfish.vehicle.common.VehiclePackets.init(); // Tur 1: korna, koltuk degistirme
        com.mrcrayfish.vehicle.book.GuideBooks.init(); // ADIM 49: /vehiclebook komutu
        // Pompa tabancasi: mesafe/olum kontrolu (orijinal GasPumpTileEntity#tick)
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(
                com.mrcrayfish.vehicle.block.GasPumpBlock::tickNozzles);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(
                com.mrcrayfish.vehicle.common.FluidNetworkHandler::onServerTickEnd);
        // Orijinal CommonEvents: tabanca eldeyken pompa disinda hicbir sag tik (esya, blok, arac) calismaz
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) ->
                com.mrcrayfish.vehicle.block.GasPumpBlock.isHoldingNozzle(player)
                        ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) ->
                com.mrcrayfish.vehicle.block.GasPumpBlock.isHoldingNozzle(player)
                        && !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof com.mrcrayfish.vehicle.block.GasPumpBlock)
                        ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
        net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                com.mrcrayfish.vehicle.block.GasPumpBlock.isHoldingNozzle(player)
                        ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
        LOGGER.info("Vehicle Mod (Fabric 26.3 port): sesler, basit esyalar, go-kart varligi ve yaratici sekme yuklendi.");
    }
}
