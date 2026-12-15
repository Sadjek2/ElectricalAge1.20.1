package mods.eln.railroad;

import mods.eln.sim.mna.misc.MnaConst;

/**
 * Pure-Java 17 core logic for {@link ElectricMinecartEntity} ({@code EntityElectricMinecart.kt} in 1.7.10).
 * <p>
 * Manages the onboard 10 kJ energy buffer, dynamic charging resistance, and rail propulsion energy consumption.
 */
public class ElectricMinecartCore {
    public static final double ENERGY_BUFFER_TARGET_J = 10_000.0;
    public static final double MAX_LOCOMOTIVE_RESISTANCE_OHM = 200.0;
    public static final double MAX_PROPULSION_ENERGY_PER_TICK_J = 40.0;
    public static final double MIN_CHARGE_VOLTAGE_V = 1.0;

    private double energyBufferJ = 0.0;

    public double getEnergyBufferJ() {
        return energyBufferJ;
    }

    public void setEnergyBufferJ(double energyBufferJ) {
        if (!Double.isFinite(energyBufferJ) || energyBufferJ <= 0.0) {
            this.energyBufferJ = 0.0;
        } else {
            this.energyBufferJ = Math.min(ENERGY_BUFFER_TARGET_J, energyBufferJ);
        }
    }

    /**
     * Computes equivalent charging resistance in Ohms based on remaining buffer headroom.
     */
    public double computeChargeResistanceOhm() {
        double remaining = ENERGY_BUFFER_TARGET_J - energyBufferJ;
        if (remaining <= 1e-6) {
            return MnaConst.highImpedance;
        }
        double chargeRateInv = ENERGY_BUFFER_TARGET_J / (2.0 * remaining);
        return Math.max(1.0, chargeRateInv * MAX_LOCOMOTIVE_RESISTANCE_OHM);
    }

    /**
     * Charges the onboard buffer from an external rail/catenary voltage over {@code dtSeconds}.
     *
     * @return actual energy absorbed in Joules
     */
    public double chargeFromVoltage(double voltageV, double dtSeconds) {
        if (!Double.isFinite(voltageV) || !Double.isFinite(dtSeconds)
                || dtSeconds <= 0.0 || Math.abs(voltageV) < MIN_CHARGE_VOLTAGE_V) {
            return 0.0;
        }
        double headroom = ENERGY_BUFFER_TARGET_J - energyBufferJ;
        if (headroom <= 0.0) {
            return 0.0;
        }
        double r = computeChargeResistanceOhm();
        if (r >= MnaConst.highImpedance * 0.5) {
            return 0.0;
        }
        double powerW = (voltageV * voltageV) / r;
        double absorbed = Math.min(headroom, powerW * dtSeconds);
        energyBufferJ += absorbed;
        return absorbed;
    }

    /**
     * Consumes up to {@value #MAX_PROPULSION_ENERGY_PER_TICK_J} J for rail propulsion.
     *
     * @return normalized propulsion factor in {@code [0, 1]}
     */
    public double consumePropulsionEnergy() {
        if (energyBufferJ <= 0.0) {
            return 0.0;
        }
        double used = Math.min(MAX_PROPULSION_ENERGY_PER_TICK_J, energyBufferJ);
        energyBufferJ -= used;
        return used / MAX_PROPULSION_ENERGY_PER_TICK_J;
    }
}
