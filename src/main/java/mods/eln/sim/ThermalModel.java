package mods.eln.sim;

/**
 * Simple lumped thermal model for electrical components (heating from Joule/load power
 * and Newtonian cooling to ambient temperature).
 */
public final class ThermalModel {
    public static final double AMBIENT_TEMP_C = 20.0;
    public static final double MIN_TEMP_C = -80.0;
    public static final double MAX_TEMP_C = 1200.0;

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
        return Math.max(MIN_TEMP_C, Math.min(next, MAX_TEMP_C));
    }

    /**
     * Advances component temperature including conductive heat transfer with adjacent thermal nodes
     * (ported from 1.7.10 {@code ThermalLoad} + {@code ElectricalLoadHeatThermalLoad} spike limiter).
     *
     * @param currentTempC            current node temperature in Celsius
     * @param selfHeatingWatts        Joule or load heating power in Watts
     * @param coolingFactor           ambient heat transfer coefficient (1 / Rp, W / °C)
     * @param thermalMass             thermal capacitance (J / °C)
     * @param neighborConductanceSum  sum of thermal conductances (1 / Rs_pair, W / °C) to adjacent thermal nodes
     * @param neighborWeightedTempSum sum of (conductance * neighborTempC) across adjacent thermal nodes
     * @param maxSelfHeatingRateCPerS optional cap on self-heating dT/dt (°C / s, {@code Double.POSITIVE_INFINITY} for uncapped)
     * @param dtSeconds               simulation time step in seconds
     * @return updated temperature in Celsius
     */
    public static double stepWithConduction(
            double currentTempC,
            double selfHeatingWatts,
            double coolingFactor,
            double thermalMass,
            double neighborConductanceSum,
            double neighborWeightedTempSum,
            double maxSelfHeatingRateCPerS,
            double dtSeconds
    ) {
        double safeMass = Math.max(thermalMass, 1e-3);
        double cappedHeatingWatts = Math.max(0.0, selfHeatingWatts);
        if (Double.isFinite(maxSelfHeatingRateCPerS) && maxSelfHeatingRateCPerS > 0.0) {
            double maxPower = maxSelfHeatingRateCPerS * safeMass;
            cappedHeatingWatts = Math.min(cappedHeatingWatts, maxPower);
        }

        double coolingWatts = coolingFactor * (currentTempC - AMBIENT_TEMP_C);
        double conductionWatts = neighborWeightedTempSum - neighborConductanceSum * currentTempC;

        // Implicit damping guard for explicit Euler stability when conduction is stiff
        double totalDamping = coolingFactor + neighborConductanceSum;
        double maxStableDt = totalDamping > 1e-9 ? 0.5 * safeMass / totalDamping : dtSeconds;
        double effectiveDt = Math.min(dtSeconds, maxStableDt);
        int substeps = effectiveDt < dtSeconds ? (int) Math.ceil(dtSeconds / Math.max(effectiveDt, 1e-4)) : 1;
        substeps = Math.min(substeps, 10);
        double subDt = dtSeconds / substeps;

        double temp = currentTempC;
        for (int i = 0; i < substeps; i++) {
            double cool = coolingFactor * (temp - AMBIENT_TEMP_C);
            double cond = neighborWeightedTempSum - neighborConductanceSum * temp;
            temp += (cappedHeatingWatts + cond - cool) * subDt / safeMass;
        }
        return Math.max(MIN_TEMP_C, Math.min(temp, MAX_TEMP_C));
    }
}
