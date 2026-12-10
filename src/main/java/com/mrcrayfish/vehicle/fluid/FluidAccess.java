package com.mrcrayfish.vehicle.fluid;

import net.minecraft.core.Direction;

/**
 * Sivi deposu olan blok varligi (orijinalde FLUID_HANDLER_CAPABILITY). Boru ve pompa bununla baglanir.
 * side = bu bloktaki ERISILEN yuz (komsunun bakis yonunun tersi).
 */
public interface FluidAccess {
    /** Bu yuzden sivi deposu var mi; yoksa null (orijinal: getCapability bos). */
    FluidHandler getFluidHandler(Direction side);

    /** Pompa sivi tasiyinca: kaydet + istemciye bildir. */
    void fluidChanged();
}
