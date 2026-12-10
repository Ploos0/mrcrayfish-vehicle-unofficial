package com.mrcrayfish.vehicle.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * Sivi makineleri icin kova islemleri (orijinal FluidUtil.interactWithFluidHandler): bos kova depodan 1000 mB alir,
 * dolu sivi kovasi depoya 1000 mB dokup bos kova birakir. Sunucuda calisir.
 */
public final class FluidBuckets {
    private FluidBuckets() {}

    /** Bos kovayla depodan 1000 mB al. Basariliysa true. */
    public static boolean drainToBucket(Player player, InteractionHand hand, ItemStack held, TankStore tank, Level level, BlockPos pos) {
        if (!held.is(Items.BUCKET) || tank.getAmount() < 1000) {
            return false;
        }
        ModFluids.Set set = ModFluids.byNameSet(tank.getFluid());
        if (set == null) {
            return false;
        }
        tank.drain(1000);
        ItemStack filled = new ItemStack(set.bucket);
        if (player.hasInfiniteMaterials()) {
            if (!player.getInventory().contains(filled)) {
                player.getInventory().add(filled);
            }
        } else {
            held.shrink(1);
            if (held.isEmpty()) {
                player.setItemInHand(hand, filled);
            } else if (!player.getInventory().add(filled)) {
                level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY(), player.getZ(), filled));
            }
        }
        level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
        return true;
    }

    /** Dolu sivi kovasini depoya bosalt (1000 mB sigmali ve sivi gecerli/ayni olmali). Basariliysa true. */
    public static boolean fillFromBucket(Player player, InteractionHand hand, ItemStack held, TankStore tank, Level level, BlockPos pos) {
        ModFluids.Set set = ModFluids.fromBucket(held.getItem());
        if (set == null || !tank.isValid(set.name) || tank.getCapacity() - tank.getAmount() < 1000
                || (!tank.isEmpty() && !tank.getFluid().equals(set.name))) {
            return false;
        }
        tank.fill(set.name, 1000);
        if (!player.hasInfiniteMaterials()) {
            player.setItemInHand(hand, new ItemStack(Items.BUCKET));
        }
        level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
        return true;
    }
}
