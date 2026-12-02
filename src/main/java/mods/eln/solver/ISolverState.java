package mods.eln.solver;

/**
 * Pure-Java persistence contract for stateful solver nodes, decoupled from Minecraft NBT.
 */
public interface ISolverState {
    void readState(StateStore store, String prefix);

    void writeState(StateStore store, String prefix);

    interface StateStore {
        double getDouble(String key);

        void putDouble(String key, double value);

        boolean getBoolean(String key);

        void putBoolean(String key, boolean value);
    }
}
