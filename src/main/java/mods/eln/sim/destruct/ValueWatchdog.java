package mods.eln.sim.destruct;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;

/**
 * Pure-Java 17 port of {@code mods.eln.sim.process.destruct.ValueWatchdog} from ElectricalAge 1.7.10.
 * <p>
 * Integrates threshold overflow over time with single-tick spike hysteresis ({@code joker})
 * and randomized tolerance factor {@code [0.5, 1.5)} before triggering {@link IDestructible#destruct()}.
 */
public abstract class ValueWatchdog {
    private IDestructible destructible;
    protected double min = 0.0;
    protected double max = 0.0;
    protected double timeoutReset = 2.0;
    protected double timeout = 0.0;
    protected boolean boot = true;
    private boolean joker = true;
    private boolean tripped = false;
    private final DoubleSupplier randomFactorSupplier;

    protected ValueWatchdog() {
        this(() -> 0.5 + ThreadLocalRandom.current().nextDouble());
    }

    protected ValueWatchdog(DoubleSupplier randomFactorSupplier) {
        this.randomFactorSupplier = randomFactorSupplier;
    }

    public abstract double getValue();

    /**
     * Advances the watchdog by {@code dtSeconds}.
     *
     * @param dtSeconds elapsed simulation step in seconds
     * @return {@code true} if the watchdog tripped during this step
     */
    public boolean process(double dtSeconds) {
        if (boot) {
            boot = false;
            timeout = timeoutReset;
            tripped = false;
        }

        double value = getValue();
        double overflow = Math.max(value - max, min - value);
        if (overflow > 0.0) {
            if (joker) {
                joker = false;
                overflow = 0.0;
            }
        } else {
            joker = true;
        }

        timeout -= dtSeconds * overflow * randomFactorSupplier.getAsDouble();
        if (timeout > timeoutReset) {
            timeout = timeoutReset;
        }

        if (timeout < 0.0) {
            tripped = true;
            onDestroy(value, overflow);
            if (destructible != null) {
                destructible.destruct();
            }
            return true;
        }
        return false;
    }

    protected void onDestroy(double value, double overflow) {
        // Subclasses may override for diagnostics
    }

    public ValueWatchdog setDestroys(IDestructible destructible) {
        this.destructible = destructible;
        return this;
    }

    public void reset() {
        boot = true;
        joker = true;
        tripped = false;
    }

    public double getMin() {
        return min;
    }

    public double getMax() {
        return max;
    }

    public double getTimeout() {
        return boot ? timeoutReset : timeout;
    }

    public double getTimeoutReset() {
        return timeoutReset;
    }

    public boolean isTripped() {
        return tripped;
    }
}
