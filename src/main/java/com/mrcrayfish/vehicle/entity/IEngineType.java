package com.mrcrayfish.vehicle.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Author (original): MrCrayfish */
public interface IEngineType {
    Identifier getId();

    default Component getEngineName() {
        return Component.translatable(this.getId().getNamespace() + ".engine_type." + this.getId().getPath() + ".name");
    }
}
