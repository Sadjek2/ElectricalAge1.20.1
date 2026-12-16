package mods.eln.mechanical;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShaftNetworkTest {

    private static final class TestShaftElement implements ShaftElement {
        private final double mass;
        private final List<ShaftDirection> connectivity;
        private final Map<ShaftDirection, ShaftElement> neighbors = new EnumMap<>(ShaftDirection.class);
        private ShaftNetwork shaft;
        private boolean destructing = false;
        private final AtomicBoolean exploded = new AtomicBoolean(false);

        TestShaftElement(double mass, ShaftDirection... dirs) {
            this.mass = mass;
            this.connectivity = List.of(dirs);
            this.shaft = new ShaftNetwork(this, this.connectivity);
        }

        void link(ShaftDirection dir, TestShaftElement other) {
            this.neighbors.put(dir, other);
            other.neighbors.put(dir.opposite(), this);
        }

        void unlink(ShaftDirection dir, TestShaftElement other) {
            this.neighbors.remove(dir);
            other.neighbors.remove(dir.opposite());
        }

        void connectAll() {
            for (ShaftDirection dir : connectivity) {
                shaft.connectShaft(this, dir);
            }
        }

        @Override
        public double getShaftMass() {
            return mass;
        }

        @Override
        public List<ShaftDirection> getShaftConnectivity() {
            return connectivity;
        }

        @Override
        public ShaftNetwork getShaft(ShaftDirection dir) {
            return shaft;
        }

        @Override
        public void setShaft(ShaftDirection dir, ShaftNetwork net) {
            this.shaft = net;
        }

        @Override
        public ShaftElement getNeighborElement(ShaftDirection dir) {
            return neighbors.get(dir);
        }

        @Override
        public boolean isShaftElementDestructing() {
            return destructing;
        }

        void setDestructing(boolean destructing) {
            this.destructing = destructing;
        }

        @Override
        public void onShaftExplode() {
            exploded.set(true);
        }

        boolean hasExploded() {
            return exploded.get();
        }
    }

    @Test
    void energyAndRadsRoundtrip() {
        TestShaftElement elem = new TestShaftElement(10.0, ShaftDirection.NORTH, ShaftDirection.SOUTH);
        ShaftNetwork net = elem.getShaft(ShaftDirection.NORTH);

        net.setRads(20.0);
        // E = 0.5 * 10 * 20^2 = 2000 J
        assertEquals(2000.0, net.getEnergy(), 1e-6);

        net.setEnergy(4500.0);
        // rads = sqrt(2 * 4500 / 10) = 30.0
        assertEquals(30.0, net.getRads(), 1e-6);

        net.setEnergy(-100.0);
        assertEquals(0.0, net.getRads(), 1e-9);
        net.setEnergy(Double.NaN);
        assertEquals(0.0, net.getRads(), 1e-9);
    }

    @Test
    void dragSlowsDownShaftAndTickDeduplicatesSameGameTime() {
        TestShaftElement elem = new TestShaftElement(5.0, ShaftDirection.EAST, ShaftDirection.WEST);
        ShaftNetwork net = elem.getShaft(ShaftDirection.EAST);
        net.setRads(10.0);
        double initialEnergy = net.getEnergy(); // 250 J

        // Calling tick twice with same gameTime should apply drag only once
        net.tick(100L, elem);
        double afterFirstTick = net.getEnergy();
        net.tick(100L, elem);
        assertEquals(afterFirstTick, net.getEnergy(), 1e-9);
        assertTrue(afterFirstTick < initialEnergy);

        // Next gameTime applies drag again
        net.tick(101L, elem);
        assertTrue(net.getEnergy() < afterFirstTick);
    }

    @Test
    void mergingShaftsConservesEnergyMinusFriction() {
        TestShaftElement a = new TestShaftElement(10.0, ShaftDirection.NORTH, ShaftDirection.SOUTH);
        TestShaftElement b = new TestShaftElement(10.0, ShaftDirection.NORTH, ShaftDirection.SOUTH);
        a.getShaft(ShaftDirection.NORTH).setRads(20.0); // E = 2000 J
        b.getShaft(ShaftDirection.NORTH).setRads(10.0); // E = 500 J

        a.link(ShaftDirection.SOUTH, b);
        a.connectAll();

        ShaftNetwork merged = a.getShaft(ShaftDirection.NORTH);
        assertSame(merged, b.getShaft(ShaftDirection.NORTH));
        assertEquals(20.0, merged.getMass(), 1e-6);
        assertFalse(a.hasExploded());

        double deltaRads = 10.0;
        double expectedEnergy = 2500.0 - ShaftNetwork.ENERGY_LOST_PER_DELTA_RAD * deltaRads * deltaRads;
        assertEquals(expectedEnergy, merged.getEnergy(), 1e-6);
    }

    @Test
    void wouldExplodeTriggersOnLargeSpeedMismatch() {
        TestShaftElement stationary = new TestShaftElement(5.0, ShaftDirection.NORTH, ShaftDirection.SOUTH);
        TestShaftElement fast = new TestShaftElement(5.0, ShaftDirection.NORTH, ShaftDirection.SOUTH);
        stationary.getShaft(ShaftDirection.NORTH).setRads(0.0);
        fast.getShaft(ShaftDirection.NORTH).setRads(100.0);

        assertTrue(ShaftNetwork.wouldExplode(
                stationary.getShaft(ShaftDirection.NORTH),
                fast.getShaft(ShaftDirection.NORTH)
        ));

        stationary.link(ShaftDirection.SOUTH, fast);
        stationary.connectAll();
        assertTrue(stationary.hasExploded());
    }

    @Test
    void overspeedTriggersExplosionCallback() {
        TestShaftElement elem = new TestShaftElement(5.0, ShaftDirection.NORTH, ShaftDirection.SOUTH);
        ShaftNetwork net = elem.getShaft(ShaftDirection.NORTH);

        net.setRads(ShaftNetwork.ABSOLUTE_MAXIMUM_SHAFT_SPEED);
        assertFalse(net.checkOverspeed(elem));
        assertFalse(elem.hasExploded());

        net.setRads(ShaftNetwork.ABSOLUTE_MAXIMUM_SHAFT_SPEED + 1.0);
        assertTrue(net.checkOverspeed(elem));
        assertTrue(elem.hasExploded());
    }

    @Test
    void disconnectingMiddleShaftSplitsNetwork() {
        TestShaftElement left = new TestShaftElement(4.0, ShaftDirection.EAST, ShaftDirection.WEST);
        TestShaftElement middle = new TestShaftElement(6.0, ShaftDirection.EAST, ShaftDirection.WEST);
        TestShaftElement right = new TestShaftElement(8.0, ShaftDirection.EAST, ShaftDirection.WEST);

        left.link(ShaftDirection.EAST, middle);
        middle.link(ShaftDirection.EAST, right);
        left.connectAll();
        middle.connectAll();
        right.connectAll();

        ShaftNetwork fullNet = middle.getShaft(ShaftDirection.EAST);
        assertEquals(18.0, fullNet.getMass(), 1e-6);
        fullNet.setRads(15.0);

        middle.setDestructing(true);
        left.unlink(ShaftDirection.EAST, middle);
        middle.unlink(ShaftDirection.EAST, right);
        fullNet.disconnectShaft(middle);

        ShaftNetwork leftNet = left.getShaft(ShaftDirection.WEST);
        ShaftNetwork rightNet = right.getShaft(ShaftDirection.EAST);
        assertNotSame(fullNet, leftNet);
        assertNotSame(fullNet, rightNet);
        assertNotSame(leftNet, rightNet);
        assertEquals(0.0, fullNet.getMass(), 1e-6);
        assertEquals(4.0, leftNet.getMass(), 1e-6);
        assertEquals(8.0, rightNet.getMass(), 1e-6);
        assertEquals(15.0, leftNet.getRads(), 1e-6);
        assertEquals(15.0, rightNet.getRads(), 1e-6);
    }

    @Test
    void disconnectingMiddleShaftBeforeNeighborUnlinkPreservesBothHalvesAndRads() {
        TestShaftElement left = new TestShaftElement(4.0, ShaftDirection.EAST, ShaftDirection.WEST);
        TestShaftElement middle = new TestShaftElement(6.0, ShaftDirection.EAST, ShaftDirection.WEST);
        TestShaftElement right = new TestShaftElement(8.0, ShaftDirection.EAST, ShaftDirection.WEST);

        left.link(ShaftDirection.EAST, middle);
        middle.link(ShaftDirection.EAST, right);
        left.connectAll();
        middle.connectAll();
        right.connectAll();

        ShaftNetwork fullNet = middle.getShaft(ShaftDirection.EAST);
        fullNet.setRads(22.5);

        // Simulate BlockEntity.setRemoved() order: destructing=true, then disconnectShaft(middle) while neighbors still see it
        middle.setDestructing(true);
        fullNet.disconnectShaft(middle);

        ShaftNetwork leftNet = left.getShaft(ShaftDirection.EAST);
        ShaftNetwork rightNet = right.getShaft(ShaftDirection.WEST);
        assertNotSame(fullNet, leftNet);
        assertNotSame(fullNet, rightNet);
        assertNotSame(leftNet, rightNet);
        assertEquals(0.0, fullNet.getMass(), 1e-6);
        assertEquals(4.0, leftNet.getMass(), 1e-6);
        assertEquals(8.0, rightNet.getMass(), 1e-6);
        assertEquals(22.5, leftNet.getRads(), 1e-6);
        assertEquals(22.5, rightNet.getRads(), 1e-6);
    }

    @Test
    void saveAndLoadStatePreservesSpeedAndSanitizesInvalidValues() {
        ShaftNetwork net = new ShaftNetwork();
        net.setRads(42.5);
        double saved = net.saveState();

        ShaftNetwork restored = new ShaftNetwork();
        restored.loadState(saved);
        assertEquals(42.5, restored.getRads(), 1e-9);

        restored.loadState(Double.NaN);
        assertEquals(0.0, restored.getRads(), 1e-9);
    }
}
