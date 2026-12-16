package mods.eln.sim;

import mods.eln.sim.mna.component.Bipole;
import mods.eln.sim.mna.component.Component;
import mods.eln.sim.mna.component.Line;
import mods.eln.sim.mna.misc.MnaConst;
import mods.eln.sim.mna.state.State;
import mods.eln.sim.mna.state.VoltageStateLineReady;

/**
 * Electrical node state in the MNA simulation with series resistance and through-current tracking.
 * <p>
 * Ported from {@code mods.eln.sim.ElectricalLoad} in ElectricalAge 1.7.10.
 */
public class ElectricalLoad extends VoltageStateLineReady {
    public static final State groundLoad = null;

    private double serialResistance = MnaConst.highImpedance;

    public ElectricalLoad() {
    }

    public void setSerialResistance(double serialResistance) {
        if (this.serialResistance != serialResistance) {
            this.serialResistance = serialResistance;
            for (Component c : getConnectedComponents()) {
                if (c instanceof ElectricalConnection conn) {
                    conn.notifyRsChange();
                }
            }
        }
    }

    public double getSerialResistance() {
        return serialResistance;
    }

    public void highImpedance() {
        setSerialResistance(MnaConst.highImpedance);
    }

    public double getCurrent() {
        double current = 0.0;
        for (Component c : getConnectedComponents()) {
            if (c instanceof Bipole bipole && !(c instanceof Line)) {
                current += Math.abs(bipole.getCurrent());
            }
        }
        return current * 0.5;
    }
}
