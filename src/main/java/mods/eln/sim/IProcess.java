package mods.eln.sim;

/**
 * Simulation process stepped by {@link Simulator} (electrical, thermal, or slow tick).
 * <p>
 * Ported from {@code mods.eln.sim.IProcess} in ElectricalAge 1.7.10.
 */
public interface IProcess {
    void process(double time);
}
