package com.mrcrayfish.vehicle.entity;

import com.mrcrayfish.vehicle.item.WheelItem;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;

/** Author (original): MrCrayfish. Not: orijinaldeki applyPhysics(PoweredVehicleEntity) arac sinifi tasininca eklenecek. */
public interface IWheelType {
    default float getRoadMultiplier() { return 1.0F; }

    default float getDirtMultiplier() { return 1.0F; }

    default float getSnowMultiplier() { return 1.0F; }

    static Optional<IWheelType> fromStack(ItemStack stack) {
        if (stack.getItem() instanceof WheelItem wheel) {
            return Optional.of(wheel.getWheelType());
        }
        return Optional.empty();
    }
}
