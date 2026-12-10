package com.mrcrayfish.vehicle.client;

import com.mrcrayfish.vehicle.ModSounds;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.block.GasPumpBlockEntity;
import com.mrcrayfish.vehicle.block.GasPumpTopBlockEntity;
import com.mrcrayfish.vehicle.common.VehiclePackets;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Istemci tarafi pompa tabancasi yardimcilari (orijinal client/handler/FuelingHandler + RayTraceFunction#FUNCTION_FUELING):
 * tabanca modeli, basili tutarak dolum (sayac, ses, paket) ve el sallanmasi.
 */
public final class NozzleClient {
    private static ItemStack nozzleStack; // tembel: esya bilesenleri yapici asamasinda bagli degil
    private static int fuelTickCounter;
    private static boolean fueling;

    private NozzleClient() {}

    /** Tabanca modelini (orijinal SpecialModels.NOZZLE) cizime hazirlar. */
    public static void resolve(ItemStackRenderState target, Level level) {
        resolve(target, level, -1);
    }

    /** Tabanca sapi pompanin boya rengini alir (paint = 0xRRGGBB ya da -1: orijinal turuncu). */
    public static void resolve(ItemStackRenderState target, Level level, int paint) {
        if (nozzleStack == null) {
            nozzleStack = new ItemStack(Items.STICK);
            nozzleStack.set(DataComponents.ITEM_MODEL, VehicleMod.id("nozzle"));
        }
        if (paint >= 0) {
            nozzleStack.set(DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(paint));
        } else {
            nozzleStack.remove(DataComponents.DYED_COLOR);
        }
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(target, nozzleStack, ItemDisplayContext.NONE, level, null, 0);
    }

    /** Bu oyuncunun tuttugu tabancanin pompasinin boya rengi (-1: boyanmamis / tutmuyor). */
    public static int holderPaint(Level level, int playerId) {
        BlockPos pos = level == null ? null : GasPumpTopBlockEntity.findHolderPos(level, playerId);
        return pos != null && level.getBlockEntity(pos) instanceof GasPumpTopBlockEntity top ? top.getPaint() : -1;
    }

    /** Bu oyuncu (herhangi bir oyuncu) su an pompa tabancasi tutuyor mu. */
    public static boolean holds(int playerId) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && GasPumpTopBlockEntity.findHolderPos(mc.level, playerId) != null;
    }

    public static boolean isFueling() {
        return FuelPortClient.isFueling();
    }

    /** Orijinal: Math.sin((fuelTickCounter + partialTick) / 3.0) * 0.1 */
    public static double fuelingBob(float partialTick) {
        return FuelPortClient.fuelingBob(partialTick);
    }
}