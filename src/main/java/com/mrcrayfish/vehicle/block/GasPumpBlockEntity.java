package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Benzin pompasi deposu (Tur 3, orijinal GasPumpTankTileEntity; pompanin ALT blogunda). Kapasite 50000 mB. Boyanabilir (yeni ozellik). */
public class GasPumpBlockEntity extends FluidTankBlockEntity implements Paintable {
    private int paint = -1;

    public GasPumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.GAS_PUMP_BLOCK_ENTITY, pos, state);
    }

    @Override
    public int getCapacity() {
        return GasPumpBlock.CAPACITY;
    }

    @Override
    public int getPaint() {
        return this.paint;
    }

    @Override
    public void setPaint(int rgb) {
        this.paint = rgb;
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        int old = this.paint;
        this.paint = input.getIntOr("Paint", -1);
        if (old != this.paint && this.level != null && this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 8); // gorunumu yenile
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Paint", this.paint);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (this.paint >= 0) {
            builder.set(DataComponents.DYED_COLOR, new DyedItemColor(this.paint));
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        DyedItemColor dyed = components.get(DataComponents.DYED_COLOR);
        this.paint = dyed == null ? -1 : dyed.rgb() & 0xFFFFFF;
    }
}