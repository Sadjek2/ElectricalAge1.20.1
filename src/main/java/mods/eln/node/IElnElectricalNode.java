package mods.eln.node;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/**
 * Contract for any {@link net.minecraft.world.level.block.entity.BlockEntity} that participates
 * in the per-level {@link Simulator} managed by {@link WorldCircuitManager}.
 * <p>
 * Decouples {@link WorldCircuitManager} from {@link ElnNodeBlockEntity} and {@link ElnNodeKind},
 * allowing independent devices (batteries, relays, furnaces, etc.) to own their own
 * {@code BlockEntity} implementations while sharing the same electrical and thermal network.
 */
public interface IElnElectricalNode {
    /**
     * @return the world position of this electrical node.
     */
    BlockPos getNodePos();

    /**
     * @return {@code true} if the underlying {@code BlockEntity} has been removed/unloaded.
     */
    boolean isNodeRemoved();

    /**
     * @return {@code true} if this node can electrically/thermally connect toward {@code direction}.
     */
    boolean canConnectInDirection(Direction direction);

    /**
     * Returns the {@link ElectricalLoad} terminal exposed on {@code direction}, or {@code null}
     * if this node has no electrical port on that face.
     */
    @Nullable
    ElectricalLoad getElectricalLoadForDirection(Direction direction);

    /**
     * Returns the {@link ThermalLoad} of this node if it participates in conductive heat transfer,
     * or {@code null} otherwise.
     */
    @Nullable
    default ThermalLoad getThermalLoad() {
        return null;
    }

    /**
     * Returns the {@link ThermalLoad} exposed on {@code direction}, defaulting to {@link #getThermalLoad()}.
     * Directional thermal devices (such as active thermal dissipators) can override this to exclude
     * non-thermal faces.
     */
    @Nullable
    default ThermalLoad getThermalLoadForDirection(Direction direction) {
        return getThermalLoad();
    }

    /**
     * Registers this node's {@link ElectricalLoad}s, {@link ThermalLoad}, internal MNA components,
     * and simulation processes into {@code simulator}.
     */
    void attachToSimulator(Simulator simulator);

    /**
     * Unregisters all owned loads, components, and processes from {@code simulator}.
     */
    void detachFromSimulator(Simulator simulator);

    /**
     * Called on each server tick immediately before {@link Simulator#step()}.
     */
    default void preSimulatorStep(double dtSeconds) {
    }

    /**
     * Called on each server tick immediately after {@link Simulator#step()}.
     */
    default void postSimulatorStep(double dtSeconds) {
    }
}
