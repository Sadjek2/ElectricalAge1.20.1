package mods.eln.thermal;

import mods.eln.furnace.FunctionTable;

/**
 * Tier specifications for Heat Turbines ({@code transparentnode/turbine} in 1.7.10).
 */
public enum HeatTurbineTier {
    LV_50V(
            "heat_turbine_50v",
            50.0,
            1000.0,
            250.0,
            0.00125,
            60.0,
            0.004
    ),
    MV_200V(
            "heat_turbine_200v",
            200.0,
            2000.0,
            350.0,
            0.005,
            80.0,
            0.004
    );

    private static final double CURVE_X_SCALE = 8.0 / 5.0;

    private static double[] tToUNorm() {
        return new double[]{0.0, 0.1, 0.85, 1.0, 1.1, 1.15, 1.18, 1.19, 1.25};
    }

    private static double[] pOutToInNorm() {
        return new double[]{0.0, 0.2, 0.4, 0.6, 0.8, 1.0, 1.3, 1.8, 2.7};
    }

    private final String registryName;
    private final double nominalVoltageV;
    private final double nominalPowerW;
    private final double nominalDeltaTC;
    private final double electricalRsOhm;
    private final double internalResistorOhm;
    private final double powerOutPerDeltaU;
    private final double warmLimitRelC;
    private final double thermalCapacityJPerK;
    private final double thermalRpKPerW;
    private final double thermalRsKPerW;
    private final FunctionTable tToU;
    private final FunctionTable pOutToPin;

    HeatTurbineTier(
            String registryName,
            double nominalVoltageV,
            double nominalPowerW,
            double nominalDeltaTC,
            double electricalRsOhm,
            double thermalCapacityJPerK,
            double thermalRsKPerW
    ) {
        this.registryName = registryName;
        this.nominalVoltageV = nominalVoltageV;
        this.nominalPowerW = nominalPowerW;
        this.nominalDeltaTC = nominalDeltaTC;
        this.electricalRsOhm = electricalRsOhm;
        this.internalResistorOhm = electricalRsOhm * 30.0;
        this.powerOutPerDeltaU = nominalPowerW / (nominalVoltageV / 25.0);
        this.warmLimitRelC = nominalDeltaTC * 2.0;
        this.thermalCapacityJPerK = thermalCapacityJPerK;
        this.thermalRpKPerW = nominalDeltaTC / (nominalPowerW / 40.0);
        this.thermalRsKPerW = thermalRsKPerW;

        double[] tNorm = tToUNorm();
        double[] scaledU = new double[tNorm.length];
        for (int i = 0; i < tNorm.length; i++) {
            scaledU[i] = tNorm[i] * nominalVoltageV;
        }
        this.tToU = new FunctionTable(scaledU, nominalDeltaTC * CURVE_X_SCALE, 0.0, Double.POSITIVE_INFINITY);

        double[] pNorm = pOutToInNorm();
        double[] scaledP = new double[pNorm.length];
        for (int i = 0; i < pNorm.length; i++) {
            scaledP[i] = pNorm[i] * nominalPowerW;
        }
        this.pOutToPin = new FunctionTable(scaledP, nominalPowerW * CURVE_X_SCALE, 0.0, Double.POSITIVE_INFINITY);
    }

    public String registryName() {
        return registryName;
    }

    public double nominalVoltageV() {
        return nominalVoltageV;
    }

    public double nominalPowerW() {
        return nominalPowerW;
    }

    public double nominalDeltaTC() {
        return nominalDeltaTC;
    }

    public double electricalRsOhm() {
        return electricalRsOhm;
    }

    public double internalResistorOhm() {
        return internalResistorOhm;
    }

    public double powerOutPerDeltaU() {
        return powerOutPerDeltaU;
    }

    public double warmLimitRelC() {
        return warmLimitRelC;
    }

    public double thermalCapacityJPerK() {
        return thermalCapacityJPerK;
    }

    public double thermalRpKPerW() {
        return thermalRpKPerW;
    }

    public double thermalRsKPerW() {
        return thermalRsKPerW;
    }

    public double lookupTargetVoltage(double deltaTC) {
        if (!Double.isFinite(deltaTC) || deltaTC <= 0.0) {
            return 0.0;
        }
        return tToU.getValue(deltaTC);
    }

    public double lookupInputThermalPowerBeforeCarnot(double outputPowerW) {
        if (!Double.isFinite(outputPowerW) || outputPowerW <= 0.0) {
            return 0.0;
        }
        return pOutToPin.getValue(outputPowerW);
    }
}
