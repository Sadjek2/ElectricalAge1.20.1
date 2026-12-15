package mods.eln.mechanical;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

/**
 * Pure-Java 17 port of {@code mods.eln.mechanical.ShaftNetwork} from ElectricalAge 1.7.10.
 * <p>
 * Represents a connected mechanical shaft network sharing a common angular velocity ({@code rads}),
 * total rotational mass (moment of inertia), and kinetic energy {@code E = 0.5 * m * rads^2}.
 */
public class ShaftNetwork {
    /** Speed above which shafts will explode (rad/s). */
    public static final double ABSOLUTE_MAXIMUM_SHAFT_SPEED = 250.0;
    /** Standard drag loss in J/tick per rad/s. */
    public static final double DEFAULT_DRAG = 0.02;
    /** Energy lost due to merging, proportional to square of delta speed. */
    public static final double ENERGY_LOST_PER_DELTA_RAD = 0.05;
    /** Global shaft energy scaling factor (1.0 in 1.7.10 default). */
    public static final double SHAFT_ENERGY_FACTOR = 1.0;

    public record ShaftPart(ShaftElement element, ShaftDirection side) {
    }

    private record ShaftNeighbour(
            ShaftPart thisPart,
            ShaftNetwork thisShaft,
            ShaftDirection side,
            ShaftPart otherPart,
            ShaftNetwork otherShaft
    ) {
        void makeConnection() {
            ShaftNetwork thisNet = thisPart.element().getShaft(thisPart.side());
            ShaftNetwork otherNet = otherPart.element().getShaft(otherPart.side());
            if (thisNet != null) {
                thisPart.element().connectedOnSide(thisPart.side(), thisNet);
            }
            if (otherNet != null) {
                otherPart.element().connectedOnSide(otherPart.side(), otherNet);
            }
        }

        void breakConnection() {
            ShaftNetwork thisNet = thisPart.element().getShaft(thisPart.side());
            ShaftNetwork otherNet = otherPart.element().getShaft(otherPart.side());
            thisPart.element().disconnectedOnSide(thisPart.side(), thisNet);
            otherPart.element().disconnectedOnSide(otherPart.side(), otherNet);
        }
    }

    private final Set<ShaftPart> parts = new HashSet<>();
    private final Set<ShaftElement> elements = new HashSet<>();
    private double mass = 0.0;
    private double rads = 0.0;
    private double radsLastPublished = 0.0;
    private long lastTickedGameTime = Long.MIN_VALUE;

    public ShaftNetwork() {
    }

    public ShaftNetwork(ShaftElement first, ShaftDirection side) {
        parts.add(new ShaftPart(first, side));
        updateCache();
    }

    public ShaftNetwork(ShaftElement first, Collection<ShaftDirection> sides) {
        for (ShaftDirection side : sides) {
            parts.add(new ShaftPart(first, side));
        }
        updateCache();
    }

    /**
     * Checks whether merging two shaft networks would cause a mechanical explosion
     * due to excessive angular velocity mismatch.
     */
    public static boolean wouldExplode(ShaftNetwork a, ShaftNetwork b) {
        return Math.abs(a.getRads() - b.getRads()) > (50.0 - 0.1 * Math.max(a.getRads(), b.getRads()));
    }

    /**
     * Recomputes distinct {@link ShaftElement}s and total rotational mass from {@link #parts}.
     */
    public void updateCache() {
        elements.clear();
        mass = 0.0;
        for (ShaftPart part : parts) {
            elements.add(part.element());
        }
        for (ShaftElement element : elements) {
            double elementMass = element.getShaftMass();
            if (Double.isFinite(elementMass) && elementMass > 0.0) {
                mass += elementMass;
            }
        }
    }

    public Set<ShaftPart> getParts() {
        return Collections.unmodifiableSet(parts);
    }

    public Set<ShaftElement> getElements() {
        return Collections.unmodifiableSet(elements);
    }

    public double getMass() {
        return Double.isFinite(mass) ? mass : 0.0;
    }

    public double getRads() {
        return Double.isFinite(rads) ? rads : 0.0;
    }

    public void setRads(double value) {
        if (Double.isFinite(value)) {
            this.rads = value;
        }
        afterSetRads();
    }

    private void afterSetRads() {
        if (rads < 0.0 || !Double.isFinite(rads)) {
            rads = 0.0;
        }
        if (radsLastPublished > rads * 1.05 || radsLastPublished < rads * 0.95) {
            for (ShaftElement element : elements) {
                element.needPublish();
            }
            radsLastPublished = rads;
        }
    }

    /**
     * @return rotational kinetic energy in Joules: {@code 0.5 * mass * rads^2}.
     */
    public double getEnergy() {
        double m = getMass();
        double r = getRads();
        if (Double.isFinite(m) && Double.isFinite(r) && m > 0.0) {
            return 0.5 * m * r * r * SHAFT_ENERGY_FACTOR;
        }
        return 0.0;
    }

    /**
     * Sets angular velocity from kinetic energy in Joules. Clamps negative/non-finite energy to 0.
     */
    public void setEnergy(double value) {
        double m = getMass();
        if (value <= 0.0 || !Double.isFinite(value) || m <= 0.0) {
            setRads(0.0);
        } else {
            setRads(Math.sqrt(2.0 * value / (m * SHAFT_ENERGY_FACTOR)));
        }
    }

    /**
     * Applies standard mechanical drag for one tick: {@code E -= DEFAULT_DRAG * max(rads, minRads)}.
     */
    public void applyDrag(double minRads) {
        if (getRads() <= 0.0) {
            return;
        }
        double dragEnergy = DEFAULT_DRAG * Math.max(getRads(), minRads);
        setEnergy(Math.max(0.0, getEnergy() - dragEnergy));
    }

    /**
     * Applies standard mechanical drag and checks overspeed at most once per {@code gameTime} tick.
     */
    public void tick(long gameTime, ShaftElement invoker) {
        if (lastTickedGameTime == gameTime) {
            return;
        }
        lastTickedGameTime = gameTime;
        applyDrag(0.0);
        checkOverspeed(invoker);
    }

    /**
     * Checks if angular velocity exceeds {@link #ABSOLUTE_MAXIMUM_SHAFT_SPEED} and triggers
     * {@link ShaftElement#onShaftExplode()} if so.
     *
     * @return {@code true} if overspeed destruction was triggered.
     */
    public boolean checkOverspeed(ShaftElement invoker) {
        if (getRads() > ABSOLUTE_MAXIMUM_SHAFT_SPEED) {
            if (invoker != null) {
                invoker.onShaftExplode();
            } else {
                for (ShaftElement element : List.copyOf(elements)) {
                    element.onShaftExplode();
                }
            }
            return true;
        }
        return false;
    }

    /**
     * Merges {@code other} into this network, conserving kinetic energy minus merge friction loss,
     * and checking {@link #wouldExplode(ShaftNetwork, ShaftNetwork)}.
     */
    public ShaftNetwork mergeShafts(ShaftNetwork other, ShaftElement invoker) {
        return mergeShafts(other, invoker, false);
    }

    /**
     * Merges {@code other} into this network.
     *
     * @param other     network to merge into {@code this} (cleared afterwards)
     * @param invoker   element triggering the merge (receives explosion callback on mismatch)
     * @param isLoading when {@code true}, skips energy loss and explosion checks (world load)
     */
    public ShaftNetwork mergeShafts(ShaftNetwork other, ShaftElement invoker, boolean isLoading) {
        if (other == null || other == this) {
            return this;
        }

        double deltaRads = 0.0;
        double newEnergy = 0.0;
        if (!isLoading) {
            deltaRads = Math.abs(getRads() - other.getRads());
            if (wouldExplode(this, other) && invoker != null) {
                invoker.onShaftExplode();
            }
            newEnergy = getEnergy() + other.getEnergy();
        }

        for (ShaftPart part : other.parts) {
            parts.add(part);
            part.element().setShaft(part.side(), this);
        }
        other.parts.clear();
        updateCache();
        other.updateCache();

        if (!isLoading) {
            setEnergy(Math.max(0.0, newEnergy - ENERGY_LOST_PER_DELTA_RAD * deltaRads * deltaRads));
        }
        return this;
    }

    /**
     * Connects {@code from} on {@code side} to any adjacent compatible shaft networks.
     */
    public void connectShaft(ShaftElement from, ShaftDirection side) {
        connectShaft(from, side, false);
    }

    /**
     * Connects {@code from} on {@code side} to any adjacent compatible shaft networks.
     */
    public void connectShaft(ShaftElement from, ShaftDirection side, boolean isLoading) {
        List<ShaftNeighbour> neighbours = getNeighbours(from);
        for (ShaftNeighbour neighbour : neighbours) {
            if (neighbour.thisShaft() != this) {
                continue;
            }
            if (neighbour.otherShaft() != null && neighbour.otherShaft() != this) {
                mergeShafts(neighbour.otherShaft(), from, isLoading);
                neighbour.makeConnection();
            }
        }
    }

    /**
     * Disconnects {@code from} from this network and splits any disconnected sub-networks via BFS.
     */
    public void disconnectShaft(ShaftElement from) {
        for (ShaftNeighbour neighbour : getNeighbours(from)) {
            if (neighbour.thisShaft() == this) {
                neighbour.breakConnection();
                from.setShaft(neighbour.thisPart().side(), new ShaftNetwork(from, neighbour.thisPart().side()));
            }
        }

        parts.removeIf(part -> part.element().equals(from));
        rebuildNetwork();
    }

    private void rebuildNetwork() {
        Set<ShaftPart> unseen = new HashSet<>(parts);
        Set<ShaftPart> seen = new HashSet<>();
        double curRads = Double.isFinite(rads) ? rads : 0.0;

        parts.clear();
        updateCache();

        while (!unseen.isEmpty()) {
            ShaftPart start = unseen.iterator().next();
            unseen.remove(start);
            if (seen.contains(start) || start.element().isShaftElementDestructing()) {
                continue;
            }

            ShaftNetwork componentNet = new ShaftNetwork();
            componentNet.setRads(curRads);

            Queue<ShaftPart> bfsOrder = new ArrayDeque<>();
            seen.add(start);
            bfsOrder.add(start);

            while (!bfsOrder.isEmpty()) {
                ShaftPart current = bfsOrder.poll();
                if (current.element().isShaftElementDestructing()) {
                    continue;
                }
                componentNet.parts.add(current);
                current.element().setShaft(current.side(), componentNet);

                if (current.element().isInternalShaftCoupled()) {
                    for (ShaftDirection side : current.element().getShaftConnectivity()) {
                        ShaftPart internalPart = new ShaftPart(current.element(), side);
                        unseen.remove(internalPart);
                        if (seen.add(internalPart)) {
                            bfsOrder.add(internalPart);
                        }
                    }
                }

                for (ShaftNeighbour neighbour : getNeighbours(current.element())) {
                    if (neighbour.side() != current.side()) {
                        continue;
                    }
                    ShaftPart otherPart = neighbour.otherPart();
                    unseen.remove(otherPart);
                    if (!otherPart.element().isShaftElementDestructing() && seen.add(otherPart)) {
                        bfsOrder.add(otherPart);
                    }
                }
            }

            componentNet.updateCache();
            for (ShaftElement element : componentNet.elements) {
                element.needPublish();
            }
        }
    }

    private List<ShaftNeighbour> getNeighbours(ShaftElement from) {
        List<ShaftNeighbour> result = new ArrayList<>(6);
        for (ShaftDirection dir : from.getShaftConnectivity()) {
            ShaftElement candidate = from.getNeighborElement(dir);
            if (candidate == null) {
                continue;
            }
            ShaftDirection opposite = dir.opposite();
            if (candidate.getShaftConnectivity().contains(opposite)) {
                result.add(new ShaftNeighbour(
                        new ShaftPart(from, dir),
                        from.getShaft(dir),
                        dir,
                        new ShaftPart(candidate, opposite),
                        candidate.getShaft(opposite)
                ));
            }
        }
        return result;
    }

    /**
     * @return serializable angular velocity state.
     */
    public double saveState() {
        return getRads();
    }

    /**
     * Restores angular velocity state.
     */
    public void loadState(double savedRads) {
        setRads(Double.isFinite(savedRads) ? savedRads : 0.0);
    }
}
