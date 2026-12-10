package com.mrcrayfish.vehicle.fluid;

/**
 * Bir sivi deposuna erisim (orijinalde Forge IFluidHandler). Pompalar sivi tasirken bunu kullanir.
 * Sivi adi: "fuelium" / "blaze_juice" / "ender_sap" / bos.
 */
public interface FluidHandler {
    String getFluid();

    int getAmount();

    int getCapacity();

    /** Bu sivi depoya konabilir mi (sivi turu filtresi; doluluk/ayni sivi kontrolu fill'de). */
    boolean isValid(String fluid);

    /** En cok max mB doldur; doldurulani doner. */
    int fill(String fluid, int max);

    /** En cok max mB cek; cekileni doner. */
    int drain(int max);

    /**
     * Orijinal FluidUtils#transferFluid: kaynaktan hedefe en cok maxAmount mB tasi; tasinan miktari doner.
     */
    static int transfer(FluidHandler source, FluidHandler target, int maxAmount) {
        String fluid = source.getFluid();
        int available = Math.min(maxAmount, source.getAmount());
        if (fluid.isEmpty() || available <= 0 || !target.isValid(fluid)) {
            return 0;
        }
        if (target.getAmount() > 0 && !target.getFluid().equals(fluid)) {
            return 0;
        }
        int room = Math.min(available, target.getCapacity() - target.getAmount());
        if (room <= 0) {
            return 0;
        }
        int drained = source.drain(room);
        return target.fill(fluid, drained);
    }
}
