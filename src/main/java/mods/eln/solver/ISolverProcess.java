package mods.eln.solver;

/**
 * Time-stepped process hook for stateful equation operators (e.g. integrators, PID, RC filters).
 */
@FunctionalInterface
public interface ISolverProcess {
    void process(double deltaTime);
}
