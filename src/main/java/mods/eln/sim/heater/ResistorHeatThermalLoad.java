package mods.eln.sim.heater;

import mods.eln.sim.IProcess;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.mna.component.Resistor;

/**
 * Transfers dissipated power {@code V * I} from an MNA {@link Resistor} into a {@link ThermalLoad}.
 * <p>
 * Ported from {@code ResistorHeatThermalLoad.java} in ElectricalAge 1.7.10.
 */
public class ResistorHeatThermalLoad implements IProcess {
    private final Resistor resistor;
    private final ThermalLoad load;

    public ResistorHeatThermalLoad(Resistor resistor, ThermalLoad load) {
        this.resistor = resistor;
        this.load = load;
    }

    @Override
    public void process(double time) {
        load.movePowerTo(resistor.getPower());
    }
}
