package mods.eln.sim.destruct;

/**
 * Pure-Java abstraction for an electrical or thermal component that can be destroyed
 * when a {@link ValueWatchdog} trips (e.g. cable/machine explosion or burnout).
 * <p>
 * Ported from {@code mods.eln.sim.process.destruct.IDestructible} in ElectricalAge 1.7.10.
 */
public interface IDestructible {
    /**
     * Triggers destruction of the component (explosion, block removal, or burnout).
     */
    void destruct();

    /**
     * Human-readable description for diagnostics and logging.
     */
    String describe();
}
