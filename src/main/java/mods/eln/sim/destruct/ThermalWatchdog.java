package mods.eln.sim.destruct;

import java.util.function.DoubleSupplier;

/**
 * Pure-Java 17 port of {@code mods.eln.sim.process.destruct.ThermalLoadWatchDog} from ElectricalAge 1.7.10.
 * <p>
 * Monitors component temperature in Celsius and triggers destruction when sustained
 * thermal limits ({@code max} / {@code min}) are exceeded.
 */
public class ThermalWatchdog extends ValueWatchdog {
    private final DoubleSupplier temperatureSupplier;
    private double lastTemperature;
    private double lastDeltaPerSecond;

    public ThermalWatchdog(DoubleSupplier temperatureSupplier) {
        super();
        this.temperatureSupplier = temperatureSupplier;
        this.lastTemperature = temperatureSupplier.getAsDouble();
    }

    public ThermalWatchdog(DoubleSupplier temperatureSupplier, DoubleSupplier randomFactorSupplier) {
        super(randomFactorSupplier);
        this.temperatureSupplier = temperatureSupplier;
        this.lastTemperature = temperatureSupplier.getAsDouble();
    }

    @Override
    public double getValue() {
        return temperatureSupplier.getAsDouble();
    }

    @Override
    public boolean process(double dtSeconds) {
        double current = getValue();
        if (dtSeconds > 0.0) {
            lastDeltaPerSecond = (current - lastTemperature) / dtSeconds;
        } else {
            lastDeltaPerSecond = 0.0;
        }
        lastTemperature = current;
        return super.process(dtSeconds);
    }

    public ThermalWatchdog setMaximumTemperature(double maximumTemperature) {
        this.max = maximumTemperature;
        this.min = -80.0;
        this.timeoutReset = maximumTemperature * 0.1 * 10.0;
        return this;
    }

    public ThermalWatchdog setTemperatureLimits(double maximumTemperature, double minimumTemperature) {
        this.max = maximumTemperature;
        this.min = minimumTemperature;
        this.timeoutReset = maximumTemperature * 0.1 * 10.0;
        return this;
    }

    public ThermalWatchdog setTemperatureLimits(
            double maximumTemperature,
            double minimumTemperature,
            double timeoutReset
    ) {
        this.max = maximumTemperature;
        this.min = minimumTemperature;
        this.timeoutReset = timeoutReset;
        return this;
    }

    public double getLastDeltaPerSecond() {
        return lastDeltaPerSecond;
    }
}
