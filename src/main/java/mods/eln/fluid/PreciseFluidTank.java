package mods.eln.fluid;

import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Pure-Java 17 port of {@code PreciseElementFluidHandler} + {@code TankData} from ElectricalAge 1.7.10.
 * <p>
 * Tracks integer mB capacity/amount alongside a fractional mB {@link #fixupMb} accumulator
 * so sub-millibucket tick demands are conserved without rounding loss.
 */
public class PreciseFluidTank {
    private final int capacityMb;
    private final Set<String> whitelist = new LinkedHashSet<>();

    @Nullable
    private String fluidId;
    private int amountMb = 0;
    private double fixupMb = 0.0;

    public PreciseFluidTank(int capacityMb) {
        this.capacityMb = Math.max(1, capacityMb);
    }

    public PreciseFluidTank(int capacityMb, Set<String> allowedFluids) {
        this(capacityMb);
        if (allowedFluids != null) {
            for (String f : allowedFluids) {
                if (f != null && !f.isBlank()) {
                    whitelist.add(FuelRegistry.normalizeName(f));
                }
            }
        }
    }

    public int getCapacityMb() {
        return capacityMb;
    }

    @Nullable
    public String getFluidId() {
        return amountMb > 0 ? fluidId : null;
    }

    public int getAmountMb() {
        return amountMb;
    }

    public double getFixupMb() {
        return fixupMb;
    }

    public Set<String> getWhitelist() {
        return Collections.unmodifiableSet(whitelist);
    }

    public boolean isFluidValid(@Nullable String candidateFluidId) {
        if (candidateFluidId == null || candidateFluidId.isBlank()) {
            return false;
        }
        if (whitelist.isEmpty()) {
            return true;
        }
        return whitelist.contains(FuelRegistry.normalizeName(candidateFluidId));
    }

    public int fill(@Nullable String candidateFluidId, int maxFillMb, boolean simulate) {
        if (maxFillMb <= 0 || !isFluidValid(candidateFluidId)) {
            return 0;
        }
        String normalized = FuelRegistry.normalizeName(candidateFluidId);
        if (amountMb > 0 && fluidId != null && !FuelRegistry.normalizeName(fluidId).equals(normalized)) {
            return 0;
        }
        int space = Math.max(0, capacityMb - amountMb);
        int accepted = Math.min(space, maxFillMb);
        if (!simulate && accepted > 0) {
            if (amountMb == 0) {
                fluidId = candidateFluidId;
            }
            amountMb += accepted;
        }
        return accepted;
    }

    public int drain(int maxDrainMb, boolean simulate) {
        if (maxDrainMb <= 0 || amountMb <= 0 || fluidId == null) {
            return 0;
        }
        int drained = Math.min(amountMb, maxDrainMb);
        if (!simulate && drained > 0) {
            amountMb -= drained;
            if (amountMb == 0) {
                fluidId = null;
            }
        }
        return drained;
    }

    /**
     * Drains a fractional mB {@code demandMb}, using {@link #fixupMb} to preserve sub-mB remainders.
     *
     * @return actual mB drained (between {@code 0} and {@code demandMb})
     */
    public double drainPrecise(double demandMb) {
        if (!Double.isFinite(demandMb) || demandMb <= 0.0) {
            return 0.0;
        }
        int wholeToDrain = (int) Math.ceil(Math.max(0.0, demandMb - fixupMb));
        int drained = drain(wholeToDrain, false);
        double available = fixupMb + drained;
        double actual = Math.min(demandMb, available);
        fixupMb = Math.max(0.0, available - demandMb);
        return actual;
    }

    /**
     * Drains up to {@code demandEnergyJ} Joules of thermal energy based on {@link FuelRegistry#heatEnergyPerMilliBucket(String)}.
     *
     * @return actual energy drained in Joules
     */
    public double drainEnergy(double demandEnergyJ) {
        if (!Double.isFinite(demandEnergyJ) || demandEnergyJ <= 0.0 || fluidId == null) {
            return 0.0;
        }
        double heatPerMb = FuelRegistry.heatEnergyPerMilliBucket(fluidId);
        if (heatPerMb <= 0.0) {
            return 0.0;
        }
        return heatPerMb * drainPrecise(demandEnergyJ / heatPerMb);
    }

    public void setState(@Nullable String fluidId, int amountMb, double fixupMb) {
        if (fluidId == null || fluidId.isBlank() || amountMb <= 0) {
            this.fluidId = null;
            this.amountMb = 0;
        } else {
            this.fluidId = fluidId;
            this.amountMb = Math.min(capacityMb, amountMb);
        }
        this.fixupMb = (Double.isFinite(fixupMb) && fixupMb > 0.0) ? fixupMb : 0.0;
    }
}
