package mods.eln.storagebattery;

/**
 * Physical and thermal specifications for stationary {@link StorageBatteryBlock} tiers.
 */
public enum StorageBatteryTier {
    /**
     * 50 V Lead-Acid stationary battery bank (1.5 MJ capacity, 1 kW nominal).
     */
    LV_50V(
            "storage_battery_lv",
            "LV 50V",
            50.0,
            1_000.0,
            1_500_000.0,
            0.96,
            100_000.0,
            7_200.0,
            30.0,
            60.0,
            -100.0,
            0.5
    ),
    /**
     * 200 V Medium-Voltage stationary battery bank (6.0 MJ capacity, 4 kW nominal).
     */
    MV_200V(
            "storage_battery_mv",
            "MV 200V",
            200.0,
            4_000.0,
            6_000_000.0,
            0.96,
            400_000.0,
            7_200.0,
            30.0,
            60.0,
            -100.0,
            0.5
    );

    /**
     * Normalized open-circuit voltage curve {@code U(charge) / U_nom} for {@code charge} in {@code [0.0, 1.0]}
     * sampled at {@code 0.0, 0.2, 0.4, 0.6, 0.8, 1.0}, matching ElectricalAge 1.7.10 {@code BatteryDescriptor}.
     */
    private static final double[] VOLTAGE_CURVE_POINTS = {0.0, 0.9, 1.0, 1.025, 1.04, 1.05};
    private static final double VOLTAGE_CURVE_STEP = 0.2;
    private static final double CURVE_INTEGRAL_NORMALIZED = 0.898;

    private final String registryName;
    private final String displayLabel;
    private final double nominalVoltage;
    private final double nominalPower;
    private final double nominalCurrent;
    private final double maxCurrent;
    private final double energyCapacityJ;
    private final double efficiency;
    private final double internalResistanceOhm;
    private final double selfDischargeResistanceOhm;
    private final double qNominalCoulomb;
    private final double halfLifeSeconds;
    private final double lifeNominalLostPerSecond;
    private final double thermalCapacityJPerK;
    private final double thermalRpKPerW;
    private final double thermalRsKPerW;
    private final double thermalWarmLimitRelC;
    private final double thermalCoolLimitRelC;
    private final double defaultCharge;

    StorageBatteryTier(
            String registryName,
            String displayLabel,
            double nominalVoltage,
            double nominalPower,
            double energyCapacityJ,
            double efficiency,
            double selfDischargeResistanceOhm,
            double halfLifeSeconds,
            double thermalHeatTimeSeconds,
            double thermalWarmLimitRelC,
            double thermalCoolLimitRelC,
            double defaultCharge
    ) {
        this.registryName = registryName;
        this.displayLabel = displayLabel;
        this.nominalVoltage = nominalVoltage;
        this.nominalPower = nominalPower;
        this.nominalCurrent = nominalPower / nominalVoltage;
        this.maxCurrent = this.nominalCurrent * 3.0;
        this.energyCapacityJ = energyCapacityJ;
        this.efficiency = efficiency;
        this.internalResistanceOhm = nominalPower * (1.0 - efficiency) / (this.nominalCurrent * this.nominalCurrent);
        this.selfDischargeResistanceOhm = selfDischargeResistanceOhm;
        this.qNominalCoulomb = energyCapacityJ / (CURVE_INTEGRAL_NORMALIZED * nominalVoltage);
        this.halfLifeSeconds = halfLifeSeconds;
        this.lifeNominalLostPerSecond = 0.5 / halfLifeSeconds;

        double maxRatedCurrent = this.nominalCurrent * 1.2;
        double thermalPMax = maxRatedCurrent * maxRatedCurrent * this.internalResistanceOhm;
        this.thermalCapacityJPerK = thermalPMax * thermalHeatTimeSeconds / thermalWarmLimitRelC;
        this.thermalRpKPerW = thermalWarmLimitRelC / thermalPMax;
        this.thermalRsKPerW = 0.05;
        this.thermalWarmLimitRelC = thermalWarmLimitRelC;
        this.thermalCoolLimitRelC = thermalCoolLimitRelC;
        this.defaultCharge = defaultCharge;
    }

    private static double computeCurveIntegral() {
        double sum = 0.0;
        for (int i = 0; i < VOLTAGE_CURVE_POINTS.length - 1; i++) {
            sum += 0.5 * (VOLTAGE_CURVE_POINTS[i] + VOLTAGE_CURVE_POINTS[i + 1]) * VOLTAGE_CURVE_STEP;
        }
        return sum;
    }

    /**
     * Evaluates the piecewise-linear normalized open-circuit voltage {@code U_ocv / U_nom}
     * for {@code charge} clamped to {@code [0, 1]}.
     */
    public static double evaluateNormalizedVoltage(double charge) {
        if (charge <= 0.0) {
            return VOLTAGE_CURVE_POINTS[0];
        }
        if (charge >= 1.0) {
            return VOLTAGE_CURVE_POINTS[VOLTAGE_CURVE_POINTS.length - 1];
        }
        double scaled = charge / VOLTAGE_CURVE_STEP;
        int idx = (int) Math.floor(scaled);
        if (idx >= VOLTAGE_CURVE_POINTS.length - 1) {
            return VOLTAGE_CURVE_POINTS[VOLTAGE_CURVE_POINTS.length - 1];
        }
        double frac = scaled - idx;
        return VOLTAGE_CURVE_POINTS[idx] + frac * (VOLTAGE_CURVE_POINTS[idx + 1] - VOLTAGE_CURVE_POINTS[idx]);
    }

    /**
     * Integrates {@code U_ocv(q) / U_nom} from {@code 0} to {@code charge} in {@code [0, 1]}.
     */
    public static double evaluateNormalizedEnergy(double charge) {
        if (charge <= 0.0) {
            return 0.0;
        }
        double clamped = Math.min(1.0, charge);
        double energy = 0.0;
        for (int i = 0; i < VOLTAGE_CURVE_POINTS.length - 1; i++) {
            double x0 = i * VOLTAGE_CURVE_STEP;
            double x1 = (i + 1) * VOLTAGE_CURVE_STEP;
            if (clamped <= x0) {
                break;
            }
            double endX = Math.min(clamped, x1);
            double dx = endX - x0;
            double y0 = VOLTAGE_CURVE_POINTS[i];
            double y1 = evaluateNormalizedVoltage(endX);
            energy += 0.5 * (y0 + y1) * dx;
        }
        return energy;
    }

    public String getRegistryName() {
        return registryName;
    }

    public String getDisplayLabel() {
        return displayLabel;
    }

    public double getNominalVoltage() {
        return nominalVoltage;
    }

    public double getNominalPower() {
        return nominalPower;
    }

    public double getNominalCurrent() {
        return nominalCurrent;
    }

    public double getMaxCurrent() {
        return maxCurrent;
    }

    public double getEnergyCapacityJ() {
        return energyCapacityJ;
    }

    public double getEfficiency() {
        return efficiency;
    }

    public double getInternalResistanceOhm() {
        return internalResistanceOhm;
    }

    public double getSelfDischargeResistanceOhm() {
        return selfDischargeResistanceOhm;
    }

    public double getQNominalCoulomb() {
        return qNominalCoulomb;
    }

    public double getHalfLifeSeconds() {
        return halfLifeSeconds;
    }

    public double getLifeNominalLostPerSecond() {
        return lifeNominalLostPerSecond;
    }

    public double getThermalCapacityJPerK() {
        return thermalCapacityJPerK;
    }

    public double getThermalRpKPerW() {
        return thermalRpKPerW;
    }

    public double getThermalRsKPerW() {
        return thermalRsKPerW;
    }

    public double getThermalWarmLimitRelC() {
        return thermalWarmLimitRelC;
    }

    public double getThermalCoolLimitRelC() {
        return thermalCoolLimitRelC;
    }

    public double getDefaultCharge() {
        return defaultCharge;
    }
}
