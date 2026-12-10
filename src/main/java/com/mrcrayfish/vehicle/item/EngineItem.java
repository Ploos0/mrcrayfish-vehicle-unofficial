package com.mrcrayfish.vehicle.item;

import com.mrcrayfish.vehicle.entity.IEngineTier;
import com.mrcrayfish.vehicle.entity.IEngineType;
import net.minecraft.world.item.Item;

/**
 * Author (original): MrCrayfish.
 * TODO: tooltip (ivme / ek azami hiz) - 26.3 tooltip imzasi dogrulanip eklenecek.
 * TODO: orijinaldeki VehicleRegistry.registerEngine(...) cagrisi.
 */
public class EngineItem extends PartItem {
    private final IEngineType type;
    private final IEngineTier tier;

    public EngineItem(IEngineType type, IEngineTier tier, Item.Properties properties) {
        super(properties);
        this.type = type;
        this.tier = tier;
    }

    public IEngineType getEngineType() { return this.type; }

    public IEngineTier getEngineTier() { return this.tier; }
}
