package mods.eln.sim.destruct;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Per-tick batching queue for {@link IDestructible} targets, mirroring {@code destructableSet}
 * in ElectricalAge 1.7.10 {@code Simulator.java}.
 * <p>
 * Separates overload detection (watchdog evaluation) from actual destruction so all
 * components that trip within the same simulation tick are destroyed together at tick end.
 */
public final class DestructionQueue {
    private final Set<IDestructible> pending = new LinkedHashSet<>();

    public void enqueue(IDestructible target) {
        if (target != null) {
            pending.add(target);
        }
    }

    public int size() {
        return pending.size();
    }

    public boolean isEmpty() {
        return pending.isEmpty();
    }

    /**
     * Executes {@link IDestructible#destruct()} for all queued targets and clears the queue.
     */
    public void flush() {
        if (pending.isEmpty()) {
            return;
        }
        Set<IDestructible> batch = new LinkedHashSet<>(pending);
        pending.clear();
        for (IDestructible target : batch) {
            target.destruct();
        }
    }
}
