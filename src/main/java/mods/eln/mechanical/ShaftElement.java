package mods.eln.mechanical;

import java.util.List;

/**
 * Contract for any mechanical component that participates in a {@link ShaftNetwork}.
 * <p>
 * Pure-Java interface without Minecraft API dependencies.
 */
public interface ShaftElement {
    /**
     * @return rotational inertia / mass contribution of this element (must be > 0).
     */
    double getShaftMass();

    /**
     * @return list of directions along which this element can connect to neighboring shafts.
     */
    List<ShaftDirection> getShaftConnectivity();

    /**
     * @return the {@link ShaftNetwork} currently assigned to {@code dir}, or {@code null}.
     */
    ShaftNetwork getShaft(ShaftDirection dir);

    /**
     * Assigns {@code net} as the active {@link ShaftNetwork} for {@code dir}.
     */
    void setShaft(ShaftDirection dir, ShaftNetwork net);

    /**
     * Looks up the neighboring {@link ShaftElement} adjacent in {@code dir}, or {@code null} if none.
     */
    ShaftElement getNeighborElement(ShaftDirection dir);

    /**
     * @return {@code true} if this element is currently being removed/destroyed.
     */
    boolean isShaftElementDestructing();

    /**
     * Callback invoked when the shaft network explodes (e.g. speed mismatch on merge or overspeed).
     */
    default void onShaftExplode() {
    }

    /**
     * @return {@code true} if all ports of this element share one internal shaft network,
     *         or {@code false} for decoupling elements like {@link ClutchBlockEntity}.
     */
    default boolean isInternalShaftCoupled() {
        return true;
    }

    /**
     * Optional notification that the network's angular velocity changed significantly.
     */
    default void needPublish() {
    }

    /**
     * Optional callback when a mechanical connection is established on {@code dir}.
     */
    default void connectedOnSide(ShaftDirection dir, ShaftNetwork net) {
    }

    /**
     * Optional callback when a mechanical connection is broken on {@code dir}.
     */
    default void disconnectedOnSide(ShaftDirection dir, ShaftNetwork net) {
    }
}
