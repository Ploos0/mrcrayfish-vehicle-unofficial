package com.mrcrayfish.vehicle.fluid;

import java.util.function.Predicate;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Tek siviyi tutan kucuk depo (orijinalde Forge FluidTank). Sivi adi: "fuelium" / "blaze_juice" / "ender_sap" / bos.
 * Sivi makineleri (extractor, mixer) bunu kullanir.
 */
public final class TankStore implements FluidHandler {
    private String fluid = "";
    private int amount;
    private final int capacity;
    private final Predicate<String> filter;

    public TankStore(int capacity, Predicate<String> filter) {
        this.capacity = capacity;
        this.filter = filter;
    }

    @Override
    public String getFluid() {
        return this.fluid;
    }

    @Override
    public int getAmount() {
        return this.amount;
    }

    @Override
    public int getCapacity() {
        return this.capacity;
    }

    public boolean isEmpty() {
        return this.fluid.isEmpty() || this.amount <= 0;
    }

    @Override
    public boolean isValid(String fluidName) {
        return this.filter.test(fluidName);
    }

    /** En cok max mB doldur; doldurulan miktari doner (sivi gecerli ve ayni olmali). */
    @Override
    public int fill(String fluidName, int max) {
        if (!this.isValid(fluidName) || (!this.isEmpty() && !this.fluid.equals(fluidName))) {
            return 0;
        }
        int added = Math.min(max, this.capacity - this.amount);
        if (added <= 0) {
            return 0;
        }
        this.fluid = fluidName;
        this.amount += added;
        return added;
    }

    /** En cok max mB cek; cekilen miktari doner. */
    @Override
    public int drain(int max) {
        if (this.isEmpty()) {
            return 0;
        }
        int taken = Math.min(max, this.amount);
        this.amount -= taken;
        if (this.amount <= 0) {
            this.amount = 0;
            this.fluid = "";
        }
        return taken;
    }

    /** Sunucudan gelen veriyle istemcide ayarlamak icin. */
    public void set(String fluidName, int amt) {
        this.fluid = amt > 0 ? fluidName : "";
        this.amount = Math.max(0, Math.min(amt, this.capacity));
    }

    public void save(ValueOutput out, String key) {
        out.putString(key + "Fluid", this.fluid);
        out.putInt(key + "Amount", this.amount);
    }

    public void load(ValueInput in, String key) {
        this.set(in.getStringOr(key + "Fluid", ""), in.getIntOr(key + "Amount", 0));
    }
}
