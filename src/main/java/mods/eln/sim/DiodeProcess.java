package mods.eln.sim;

import mods.eln.sim.mna.component.ResistorSwitch;

/**
 * Idealized diode behavior using a {@link ResistorSwitch} that conducts when forward-biased.
 * <p>
 * Ported from {@code mods.eln.sim.DiodeProcess} in ElectricalAge 1.7.10.
 */
public class DiodeProcess implements IProcess {
    private final ResistorSwitch resistor;

    public DiodeProcess(ResistorSwitch resistor) {
        this.resistor = resistor;
    }

    @Override
    public void process(double time) {
        resistor.setState(resistor.getVoltage() > 0.0);
    }
}
