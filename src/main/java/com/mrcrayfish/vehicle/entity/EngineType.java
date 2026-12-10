package com.mrcrayfish.vehicle.entity;

import com.mrcrayfish.vehicle.VehicleMod;
import net.minecraft.resources.Identifier;

/** Author (original): MrCrayfish */
public enum EngineType implements IEngineType {
    NONE("none"),
    SMALL_MOTOR("small_motor"),
    LARGE_MOTOR("large_motor"),
    ELECTRIC_MOTOR("electric_motor");

    private final Identifier id;

    EngineType(String path) { this.id = VehicleMod.id(path); }

    @Override public Identifier getId() { return this.id; }
}
