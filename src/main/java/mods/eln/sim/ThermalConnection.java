package mods.eln.sim;

/**
 * Conductive thermal connection between two {@link ThermalLoad} nodes.
 * <p>
 * Ported from {@code mods.eln.sim.ThermalConnection} in ElectricalAge 1.7.10.
 */
public class ThermalConnection {
    public ThermalLoad L1;
    public ThermalLoad L2;

    public ThermalConnection(ThermalLoad L1, ThermalLoad L2) {
        this.L1 = L1;
        this.L2 = L2;
    }
}
