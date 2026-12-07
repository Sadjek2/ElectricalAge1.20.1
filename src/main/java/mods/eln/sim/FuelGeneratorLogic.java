package mods.eln.sim;

/**
 * Pure-Java 17 port of {@code FuelGeneratorDescriptor} and {@code FuelGeneratorSlowProcess}
 * from ElectricalAge 1.7.10 ({@code mods.eln.transparentnode.FuelGenerator.kt}).
 */
public final class FuelGeneratorLogic {
    public static final int TANK_CAPACITY_IN_BUCKETS = 2;
    public static final double GENERATOR_BAIL_OUT_VOLTAGE_RATIO = 0.5;
    public static final double MINIMAL_LOAD_FRACTION_OF_NOMINAL_POWER = 0.1;
    public static final double VOLTAGE_STABILIZATION_GRACE_PERIOD = 1.0;
    public static final double DEFAULT_TANK_DURATION_SECONDS = 1200.0;

    public enum Tier {
        LV_50V(50.0, 50.0 * 1.25, 1200.0, 0.25, DEFAULT_TANK_DURATION_SECONDS),
        MV_200V(200.0, 200.0 * 1.25, 6000.0, 0.5, DEFAULT_TANK_DURATION_SECONDS);

        public final double nominalVoltage;
        public final double maxVoltage;
        public final double nominalPower;
        public final double internalResistance;
        public final double tankEnergyCapacity;

        Tier(
                double nominalVoltage,
                double maxVoltage,
                double nominalPower,
                double internalResistance,
                double tankDurationSeconds
        ) {
            this.nominalVoltage = nominalVoltage;
            this.maxVoltage = maxVoltage;
            this.nominalPower = nominalPower;
            this.internalResistance = internalResistance;
            this.tankEnergyCapacity = tankDurationSeconds * nominalPower;
        }
    }

    private final Tier tier;
    private double tankLevel;
    private boolean running;
    private double voltageGracePeriod;
    private boolean trippedByOverload;

    public FuelGeneratorLogic(Tier tier) {
        this.tier = tier;
    }

    /**
     * Exact port of {@code FuelGeneratorDescriptor.EfficiencyFactorVsLoadFactor(loadFactor)}.
     * Values > 1.0 represent higher fuel consumption per Watt (lower efficiency at idle or overload).
     */
    public static double efficiencyFactorVsLoadFactor(double loadFactor) {
        double clamped = Math.max(0.0, Math.min(loadFactor, 1.5));
        if (clamped <= 0.1) return 1.375;
        if (clamped <= 0.2) return 1.125;
        if (clamped <= 0.3) return 1.050;
        if (clamped <= 0.4) return 1.025;
        if (clamped <= 0.5) return 1.010;
        if (clamped <= 1.1) return 1.000;
        if (clamped <= 1.2) return 1.050;
        if (clamped <= 1.3) return 1.100;
        if (clamped <= 1.4) return 1.150;
        return 1.5;
    }

    public Tier getTier() {
        return tier;
    }

    /**
     * Maximum output current matching 1.7.10 {@code FuelGeneratorElement.initialize()}:
     * {@code powerSource.setMaximumCurrent(descriptor.nominalPower * 5 / descriptor.maxVoltage)}.
     */
    public double getMaxCurrent() {
        return tier.nominalPower * 5.0 / tier.maxVoltage;
    }

    public double getTankLevel() {
        return tankLevel;
    }

    public void setTankLevel(double tankLevel) {
        this.tankLevel = Math.max(0.0, Math.min(1.0, tankLevel));
    }

    public boolean isRunning() {
        return running;
    }

    public void setRunning(boolean running) {
        if (running && tankLevel <= 0.0) {
            this.running = false;
            return;
        }
        if (running && !this.running) {
            this.voltageGracePeriod = VOLTAGE_STABILIZATION_GRACE_PERIOD;
            this.trippedByOverload = false;
        }
        this.running = running;
    }

    public double getVoltageGracePeriod() {
        return voltageGracePeriod;
    }

    public void setVoltageGracePeriod(double voltageGracePeriod) {
        this.voltageGracePeriod = Math.max(0.0, voltageGracePeriod);
    }

    public boolean wasTrippedByOverload() {
        return trippedByOverload;
    }

    /**
     * Attempts to add one bucket of liquid fuel (1 / TANK_CAPACITY_IN_BUCKETS = 0.5).
     * Mirrors original 1.7.10 check: {@code tankLevel <= 1.0 - deltaLevel}.
     */
    public boolean tryAddFuelBucket() {
        double delta = 1.0 / TANK_CAPACITY_IN_BUCKETS;
        if (tankLevel <= 1.0 - delta + 1e-6) {
            tankLevel = Math.min(1.0, tankLevel + delta);
            return true;
        }
        return false;
    }

    /**
     * Attempts to add an arbitrary fuel fraction (e.g. coal or charcoal item).
     */
    public boolean tryAddFuelFraction(double fraction) {
        if (fraction <= 0.0 || tankLevel >= 1.0 - 1e-6) {
            return false;
        }
        tankLevel = Math.min(1.0, tankLevel + fraction);
        return true;
    }

    /**
     * Toggles the generator on/off.
     *
     * @return {@code true} if the generator is now running, {@code false} if stopped or out of fuel.
     */
    public boolean toggle() {
        if (running) {
            running = false;
            trippedByOverload = false;
            return false;
        }
        if (tankLevel > 0.0) {
            running = true;
            voltageGracePeriod = VOLTAGE_STABILIZATION_GRACE_PERIOD;
            trippedByOverload = false;
            return true;
        }
        return false;
    }

    /**
     * Advances generator fuel consumption and overload protection by {@code dtSeconds}.
     * Exact port of {@code FuelGeneratorSlowProcess.process(time)}.
     */
    public void tick(double dtSeconds, double effectivePowerWatts, double measuredVoltageVolts) {
        if (!running) {
            return;
        }

        double power = Math.max(
                effectivePowerWatts,
                tier.nominalPower * MINIMAL_LOAD_FRACTION_OF_NOMINAL_POWER
        );
        double effFactor = efficiencyFactorVsLoadFactor(power / tier.nominalPower);
        double consumedFraction = dtSeconds * effFactor * power / tier.tankEnergyCapacity;
        tankLevel = Math.max(0.0, tankLevel - consumedFraction);

        if (tankLevel <= 0.0) {
            running = false;
            return;
        }

        if (voltageGracePeriod > 0.0) {
            voltageGracePeriod = Math.max(0.0, voltageGracePeriod - dtSeconds);
        } else if (measuredVoltageVolts < GENERATOR_BAIL_OUT_VOLTAGE_RATIO * tier.maxVoltage) {
            running = false;
            trippedByOverload = true;
        }
    }

    public double getOutputVoltage() {
        return running ? tier.nominalVoltage : 0.0;
    }

    public double getTargetPower() {
        return running ? tier.nominalPower : 0.0;
    }
}
