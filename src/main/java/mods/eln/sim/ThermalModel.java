package mods.eln.sim;

/**
 * Simple lumped thermal model for electrical components (heating from Joule/load power
 * and Newtonian cooling to ambient temperature).
 */
public final class ThermalModel {
    public static final double AMBIENT_TEMP_C = 20.0;

    private ThermalModel() {
    }

    /**
     * Advances component temperature by one simulation step.
     *
     * @param currentTempC   current temperature in Celsius
     * @param powerWatts     dissipated heating power in Watts
     * @param coolingFactor  heat transfer coefficient (W / °C)
     * @param thermalMass    thermal capacitance (J / °C)
     * @param dtSeconds      time step in seconds (0.05s = 1 Minecraft tick)
     * @return updated temperature in Celsius
     */
    public static double step(
            double currentTempC,
            double powerWatts,
            double coolingFactor,
            double thermalMass,
            double dtSeconds
    ) {
        double coolingWatts = coolingFactor * (currentTempC - AMBIENT_TEMP_C);
        double deltaT = (powerWatts - coolingWatts) * dtSeconds / Math.max(thermalMass, 1e-3);
        double next = currentTempC + deltaT;
        return Math.max(AMBIENT_TEMP_C, Math.min(next, 1200.0));
    }
}
