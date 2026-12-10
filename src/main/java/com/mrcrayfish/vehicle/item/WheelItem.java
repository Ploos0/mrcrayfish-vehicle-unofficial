package com.mrcrayfish.vehicle.item;

import com.mrcrayfish.vehicle.entity.IWheelType;
import net.minecraft.world.item.Item;

/** Author (original): MrCrayfish. TODO: IDyeable (boyama) davranisi data component ile eklenecek. */
public class WheelItem extends PartItem {
    private final IWheelType wheelType;

    public WheelItem(IWheelType wheelType, Item.Properties properties) {
        super(properties);
        this.wheelType = wheelType;
    }

    public IWheelType getWheelType() { return this.wheelType; }
}
