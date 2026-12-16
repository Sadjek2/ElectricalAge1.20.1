package mods.eln.sim.heater;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.ThermalLoad;

/**
 * Transfers Joule heating {@code 2 * I^2 * R_s} from an {@link ElectricalLoad} into a {@link ThermalLoad},
 * with optional dT/dt spike limiting.
 * <p>
 * Ported from {@code ElectricalLoadHeatThermalLoad.kt} in ElectricalAge 1.7.10.
 */
public class ElectricalLoadHeatThermalLoad implements IProcess {
    private final ElectricalLoad resistor;
    private final ThermalLoad load;
    private Double maxDeltaTPerSecond = null;

    public ElectricalLoadHeatThermalLoad(ElectricalLoad resistor, ThermalLoad load) {
        this.resistor = resistor;
        this.load = load;
    }

    public ElectricalLoadHeatThermalLoad limitTemperatureRate(double maxDeltaTPerSecond) {
        this.maxDeltaTPerSecond = maxDeltaTPerSecond;
        return this;
    }

    @Override
    public void process(double time) {
        if (resistor.isNotSimulated()) {
            return;
        }
        double current = resistor.getCurrent();
        double power = current * current * resistor.getSerialResistance() * 2.0;
        if (maxDeltaTPerSecond != null && Double.isFinite(maxDeltaTPerSecond)
                && maxDeltaTPerSecond > 0.0 && load.heatCapacity > 0.0) {
            double maxPower = maxDeltaTPerSecond * load.heatCapacity;
            power = Math.max(-maxPower, Math.min(maxPower, power));
        }
        load.movePowerTo(power);
    }
}
