package mods.eln.sim.mna.misc;

/**
 * Impedance constants for Modified Nodal Analysis (MNA) components.
 * <p>
 * Ported from {@code mods.eln.sim.mna.misc.MnaConst} in ElectricalAge 1.7.10.
 */
public final class MnaConst {
    // Note: ultraImpedance (1e16) caused instability above 5 kV in grid tech.
    public static final double highImpedance = 1e9;
    public static final double pullDown = 1e9;
    public static final double noImpedance = 1e-9;

    private MnaConst() {
    }
}
