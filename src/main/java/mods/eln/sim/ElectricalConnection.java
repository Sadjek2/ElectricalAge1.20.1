package mods.eln.sim;

import mods.eln.sim.mna.component.InterSystem;

/**
 * Series connection between two {@link ElectricalLoad} nodes with resistance {@code R_s,1 + R_s,2}.
 * <p>
 * Ported from {@code mods.eln.sim.ElectricalConnection} in ElectricalAge 1.7.10.
 */
public class ElectricalConnection extends InterSystem {
    public final ElectricalLoad L1;
    public final ElectricalLoad L2;

    public ElectricalConnection(ElectricalLoad L1, ElectricalLoad L2) {
        this.L1 = L1;
        this.L2 = L2;
    }

    public void notifyRsChange() {
        if (aPin instanceof ElectricalLoad loadA && bPin instanceof ElectricalLoad loadB) {
            setResistance(loadA.getSerialResistance() + loadB.getSerialResistance());
        }
    }

    @Override
    public void onAddToRootSystem() {
        this.connectTo(L1, L2);
        notifyRsChange();
    }

    @Override
    public void onRemoveFromRootSystem() {
        this.breakConnection();
    }
}
