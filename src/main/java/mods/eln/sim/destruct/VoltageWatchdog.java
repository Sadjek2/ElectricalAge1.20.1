package mods.eln.sim.destruct;

import java.util.function.DoubleSupplier;

/**
 * Pure-Java 17 port of {@code mods.eln.sim.process.destruct.VoltageStateWatchDog} from ElectricalAge 1.7.10.
 * <p>
 * Monitors node voltage and triggers destruction when sustained voltage exceeds
 * {@code 1.3 * nominalVoltage} (positive or negative).
 */
public class VoltageWatchdog extends ValueWatchdog {
    public static final double OVERVOLTAGE_FACTOR = 1.3;
    private final DoubleSupplier voltageSupplier;

    public VoltageWatchdog(DoubleSupplier voltageSupplier) {
        super();
        this.voltageSupplier = voltageSupplier;
    }

    public VoltageWatchdog(DoubleSupplier voltageSupplier, DoubleSupplier randomFactorSupplier) {
        super(randomFactorSupplier);
        this.voltageSupplier = voltageSupplier;
    }

    @Override
    public double getValue() {
        return voltageSupplier.getAsDouble();
    }

    public VoltageWatchdog setNominalVoltage(double nominalVoltage) {
        this.max = nominalVoltage * OVERVOLTAGE_FACTOR;
        this.min = -nominalVoltage * OVERVOLTAGE_FACTOR;
        this.timeoutReset = nominalVoltage * 0.05 * 5.0;
        return this;
    }
}
