package mods.eln.relaydiode;

import mods.eln.sim.IProcess;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.mna.component.Resistor;

/**
 * Transfers Joule heating power from a diode {@link Resistor} to its {@link ThermalLoad},
 * skipping the single tick when the diode's resistance changes to avoid switching transients.
 * <p>
 * Ported 1:1 from {@code mods.eln.sim.process.heater.DiodeHeatThermalLoad} in ElectricalAge 1.7.10.
 */
public class DiodeHeatThermalLoad implements IProcess {
    private final Resistor resistor;
    private final ThermalLoad load;
    private double lastResistance;

    public DiodeHeatThermalLoad(Resistor resistor, ThermalLoad load) {
        this.resistor = resistor;
        this.load = load;
        this.lastResistance = resistor.getResistance();
    }

    @Override
    public void process(double time) {
        if (resistor.getResistance() == lastResistance) {
            load.movePowerTo(resistor.getPower());
        } else {
            lastResistance = resistor.getResistance();
        }
    }
}
