package mods.eln.mechanical;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent QA test suite covering edge cases, physical invariants,
 * energy conservation, thermal scaling across simulator sub-step rates,
 * network splitting, and package isolation for the mechanical module.
 */
class MechanicalIndependentTest {

    private static final class TestShaft implements ShaftElement {
        private final double mass;
        private final List<ShaftDirection> connectivity;
        private final Map<ShaftDirection, ShaftNetwork> nets = new EnumMap<>(ShaftDirection.class);
        private final Map<ShaftDirection, ShaftElement> neighbors = new EnumMap<>(ShaftDirection.class);
        private boolean destructing = false;
        private int explodeCount = 0;

        TestShaft(double mass, ShaftDirection... dirs) {
            this.mass = mass;
            this.connectivity = List.of(dirs);
        }

        void connectNeighbor(ShaftDirection dir, ShaftElement other) {
            neighbors.put(dir, other);
        }

        void disconnectNeighbor(ShaftDirection dir) {
            neighbors.remove(dir);
        }

        void setDestructing(boolean destructing) {
            this.destructing = destructing;
        }

        int getExplodeCount() {
            return explodeCount;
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
            return nets.get(dir);
        }

        @Override
        public void setShaft(ShaftDirection dir, ShaftNetwork net) {
            if (net == null) {
                nets.remove(dir);
            } else {
                nets.put(dir, net);
            }
        }

        @Override
        public ShaftElement getNeighborElement(ShaftDirection dir) {
            return neighbors.get(dir);
        }

        @Override
        public boolean isShaftElementDestructing() {
            return destructing;
        }

        @Override
        public void onShaftExplode() {
            explodeCount++;
        }
    }

    private static void linkPair(TestShaft a, ShaftDirection dirFromA, TestShaft b) {
        a.connectNeighbor(dirFromA, b);
        b.connectNeighbor(dirFromA.opposite(), a);
    }

    private static void unlinkAll(TestShaft middle, TestShaft left, ShaftDirection dirFromLeft, TestShaft right, ShaftDirection dirFromRight) {
        left.disconnectNeighbor(dirFromLeft);
        right.disconnectNeighbor(dirFromRight);
        middle.disconnectNeighbor(dirFromLeft.opposite());
        middle.disconnectNeighbor(dirFromRight.opposite());
    }

    // -------------------------------------------------------------------------
    // 1. Package Isolation (Pure Java classes must not reference MC/Forge)
    // -------------------------------------------------------------------------

    @Test
    void pureJavaClassesHaveNoMinecraftOrForgeSignatures() {
        List<Class<?>> pureClasses = List.of(
                ShaftDirection.class,
                ShaftElement.class,
                ShaftNetwork.class,
                MechanicalGeneratorCore.class
        );
        for (Class<?> cls : pureClasses) {
            for (Field f : cls.getDeclaredFields()) {
                String typeName = f.getType().getName();
                assertFalse(typeName.startsWith("net.minecraft.") || typeName.startsWith("net.minecraftforge."),
                        cls.getSimpleName() + " field " + f.getName() + " leaks MC/Forge type: " + typeName);
            }
            for (Method m : cls.getDeclaredMethods()) {
                String ret = m.getReturnType().getName();
                assertFalse(ret.startsWith("net.minecraft.") || ret.startsWith("net.minecraftforge."),
                        cls.getSimpleName() + " method " + m.getName() + " returns MC/Forge type: " + ret);
                for (Class<?> p : m.getParameterTypes()) {
                    String pName = p.getName();
                    assertFalse(pName.startsWith("net.minecraft.") || pName.startsWith("net.minecraftforge."),
                            cls.getSimpleName() + " method " + m.getName() + " takes MC/Forge param: " + pName);
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 2. ShaftNetwork Edge Cases: NaN / Infinity / Zero Mass / Overspeed
    // -------------------------------------------------------------------------

    @Test
    void handlesNonFiniteAndNegativeInputsSafely() {
        TestShaft shaft = new TestShaft(5.0, ShaftDirection.NORTH, ShaftDirection.SOUTH);
        ShaftNetwork net = new ShaftNetwork(shaft, shaft.getShaftConnectivity());
        shaft.setShaft(ShaftDirection.NORTH, net);
        shaft.setShaft(ShaftDirection.SOUTH, net);

        net.setRads(50.0);
        net.setRads(Double.NaN);
        assertEquals(50.0, net.getRads(), 1e-9, "NaN rads should be ignored");

        net.setRads(Double.POSITIVE_INFINITY);
        assertEquals(50.0, net.getRads(), 1e-9, "Infinity rads should be ignored");

        net.setRads(-10.0);
        assertEquals(0.0, net.getRads(), 1e-9, "Negative rads must clamp to 0");

        net.setEnergy(Double.NaN);
        assertEquals(0.0, net.getRads(), 1e-9);
        net.setEnergy(Double.POSITIVE_INFINITY);
        assertEquals(0.0, net.getRads(), 1e-9);
        net.setEnergy(-500.0);
        assertEquals(0.0, net.getRads(), 1e-9);

        net.loadState(Double.NaN);
        assertEquals(0.0, net.getRads(), 1e-9);
        net.loadState(Double.NEGATIVE_INFINITY);
        assertEquals(0.0, net.getRads(), 1e-9);
    }

    @Test
    void zeroAndInvalidMassShaftNetworkDoesNotProduceNaN() {
        TestShaft zeroMass = new TestShaft(0.0, ShaftDirection.NORTH);
        TestShaft nanMass = new TestShaft(Double.NaN, ShaftDirection.SOUTH);
        TestShaft negMass = new TestShaft(-10.0, ShaftDirection.EAST);

        ShaftNetwork net = new ShaftNetwork(zeroMass, zeroMass.getShaftConnectivity());
        net.mergeShafts(new ShaftNetwork(nanMass, nanMass.getShaftConnectivity()), null);
        net.mergeShafts(new ShaftNetwork(negMass, negMass.getShaftConnectivity()), null);

        assertEquals(0.0, net.getMass(), 1e-9);
        net.setRads(100.0);
        assertEquals(0.0, net.getEnergy(), 1e-9);

        net.setEnergy(5000.0);
        assertEquals(0.0, net.getRads(), 1e-9, "Setting energy on zero-mass network must clamp rads to 0");
        net.applyDrag(1.0);
        assertTrue(Double.isFinite(net.getRads()));
    }

    @Test
    void overspeedBoundaryAt250Rads() {
        TestShaft shaft = new TestShaft(5.0, ShaftDirection.NORTH, ShaftDirection.SOUTH);
        ShaftNetwork net = new ShaftNetwork(shaft, shaft.getShaftConnectivity());
        shaft.setShaft(ShaftDirection.NORTH, net);
        shaft.setShaft(ShaftDirection.SOUTH, net);

        // Exactly 250.0 rad/s must NOT explode (condition is > 250.0)
        net.setRads(ShaftNetwork.ABSOLUTE_MAXIMUM_SHAFT_SPEED);
        assertFalse(net.checkOverspeed(shaft));
        assertEquals(0, shaft.getExplodeCount());

        // Above 250.0 rad/s must explode
        net.setRads(250.001);
        assertTrue(net.checkOverspeed(shaft));
        assertEquals(1, shaft.getExplodeCount());

        // tick() deduplicates by gameTime
        net.setRads(260.0);
        net.tick(42L, shaft);
        net.tick(42L, shaft);
        assertEquals(2, shaft.getExplodeCount(), "Same gameTime tick must execute at most once");
        net.tick(43L, shaft);
        assertEquals(3, shaft.getExplodeCount());
    }

    // -------------------------------------------------------------------------
    // 3. ShaftNetwork.rebuildNetwork() Split on Middle Shaft Removal
    // -------------------------------------------------------------------------

    @Test
    void removingMiddleShaftSplitsNetworkIntoTwoIndependentValidHalves() {
        // Chain of 5 shafts along EAST-WEST axis: s0 - s1 - s2 - s3 - s4
        List<TestShaft> shafts = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            TestShaft s = new TestShaft(5.0, ShaftDirection.EAST, ShaftDirection.WEST);
            ShaftNetwork initial = new ShaftNetwork(s, s.getShaftConnectivity());
            s.setShaft(ShaftDirection.EAST, initial);
            s.setShaft(ShaftDirection.WEST, initial);
            shafts.add(s);
        }
        for (int i = 0; i < 4; i++) {
            linkPair(shafts.get(i), ShaftDirection.EAST, shafts.get(i + 1));
        }

        // Connect all sequentially
        for (int i = 1; i < 5; i++) {
            ShaftNetwork net0 = shafts.get(0).getShaft(ShaftDirection.EAST);
            ShaftNetwork netI = shafts.get(i).getShaft(ShaftDirection.WEST);
            if (net0 != netI) {
                net0.mergeShafts(netI, shafts.get(i), true);
            }
        }

        ShaftNetwork originalNet = shafts.get(0).getShaft(ShaftDirection.EAST);
        originalNet.setRads(80.0);
        assertEquals(25.0, originalNet.getMass(), 1e-9);

        // Remove middle shaft s2
        TestShaft middle = shafts.get(2);
        middle.setDestructing(true);
        unlinkAll(middle, shafts.get(1), ShaftDirection.EAST, shafts.get(3), ShaftDirection.WEST);
        originalNet.disconnectShaft(middle);

        // Old network must be empty
        assertTrue(originalNet.getParts().isEmpty(), "Original network parts should be empty after rebuild");
        assertTrue(originalNet.getElements().isEmpty(), "Original network elements should be empty after rebuild");
        assertEquals(0.0, originalNet.getMass(), 1e-9, "Original network mass should be 0 after rebuild");

        // Left half (s0, s1) and right half (s3, s4) must be distinct non-empty networks with 80 rad/s
        ShaftNetwork leftNet = shafts.get(0).getShaft(ShaftDirection.EAST);
        ShaftNetwork rightNet = shafts.get(3).getShaft(ShaftDirection.EAST);

        assertNotNull(leftNet);
        assertNotNull(rightNet);
        assertNotSame(originalNet, leftNet);
        assertNotSame(originalNet, rightNet);
        assertNotSame(leftNet, rightNet);

        assertSame(leftNet, shafts.get(1).getShaft(ShaftDirection.WEST));
        assertSame(rightNet, shafts.get(4).getShaft(ShaftDirection.WEST));

        assertEquals(10.0, leftNet.getMass(), 1e-9);
        assertEquals(10.0, rightNet.getMass(), 1e-9);
        assertEquals(80.0, leftNet.getRads(), 1e-9);
        assertEquals(80.0, rightNet.getRads(), 1e-9);
    }

    // -------------------------------------------------------------------------
    // 4. MechanicalGeneratorCore: Energy Conservation & Thermal Sub-Step Scaling
    // -------------------------------------------------------------------------

    private static final class SimRunResult {
        final double finalTempC;
        final double initialShaftEnergyJ;
        final double finalShaftEnergyJ;
        final double totalElectricalDeliveredJ;
        final double totalThermalStoredJ;

        SimRunResult(double finalTempC, double initialShaftEnergyJ, double finalShaftEnergyJ,
                     double totalElectricalDeliveredJ, double totalThermalStoredJ) {
            this.finalTempC = finalTempC;
            this.initialShaftEnergyJ = initialShaftEnergyJ;
            this.finalShaftEnergyJ = finalShaftEnergyJ;
            this.totalElectricalDeliveredJ = totalElectricalDeliveredJ;
            this.totalThermalStoredJ = totalThermalStoredJ;
        }
    }

    private SimRunResult runGeneratorInSimulator(double electricalPeriod, int ticks, double loadResistanceOhm) {
        Simulator sim = new Simulator(0.05, electricalPeriod, 50, 0.0025);
        sim.init();

        MechanicalGeneratorCore gen = new MechanicalGeneratorCore();
        TestShaft shaftEl = new TestShaft(50.0, ShaftDirection.EAST, ShaftDirection.WEST);
        ShaftNetwork net = new ShaftNetwork(shaftEl, shaftEl.getShaftConnectivity());
        net.setRads(100.0);
        gen.setShaft(net);

        ElectricalLoad consumer = new ElectricalLoad();
        consumer.setSerialResistance(0.0125);
        Resistor connection = new Resistor(gen.getInputLoad(), consumer).setResistance(0.0375);
        Resistor loadResistor = new Resistor(consumer, null).setResistance(loadResistanceOhm);

        gen.attachToSimulator(sim);
        sim.addElectricalLoad(consumer);
        sim.addElectricalComponent(connection);
        sim.addElectricalComponent(loadResistor);

        double initialEnergy = net.getEnergy();
        double electricalDeliveredJ = 0.0;

        for (int t = 0; t < ticks; t++) {
            sim.step();
            gen.postSimulatorStep(0.05);
            double v = consumer.getVoltage();
            double pLoad = (v * v) / loadResistanceOhm;
            electricalDeliveredJ += pLoad * 0.05;
        }

        double finalTempC = gen.getTemperatureC();
        double tempRiseC = finalTempC - PhysicalConstant.ambientTemperatureCelsius;
        double thermalStoredJ = tempRiseC * gen.getThermalLoad().heatCapacity;

        gen.detachFromSimulator(sim);
        sim.stop();

        return new SimRunResult(finalTempC, initialEnergy, net.getEnergy(), electricalDeliveredJ, thermalStoredJ);
    }

    @Test
    void thermalHeatingIsInvariantAcrossElectricalSubSteppingAndNo50xOverheat() {
        // Coarse electrical step (0.05s) vs fine electrical step (0.001s -> 50 substeps per tick)
        SimRunResult coarse = runGeneratorInSimulator(0.05, 40, 20.0);
        SimRunResult fine = runGeneratorInSimulator(0.001, 40, 20.0);

        assertTrue(Double.isFinite(coarse.finalTempC));
        assertTrue(Double.isFinite(fine.finalTempC));

        double coarseRise = coarse.finalTempC - PhysicalConstant.ambientTemperatureCelsius;
        double fineRise = fine.finalTempC - PhysicalConstant.ambientTemperatureCelsius;

        assertTrue(coarseRise > 0.0, "Generator should heat up under load");
        assertTrue(fineRise > 0.0, "Generator should heat up under load");

        // Must NOT overheat 50x at electricalPeriod = 0.001
        double ratio = fineRise / coarseRise;
        assertTrue(ratio > 0.85 && ratio < 1.15,
                "Temperature rise ratio (fine/coarse) should be ~1.0, was: " + ratio +
                        " (coarseRise=" + coarseRise + " C, fineRise=" + fineRise + " C)");
    }

    @Test
    void energyConservationMechanicalExtractedExceedsElectricalPlusThermal() {
        SimRunResult res = runGeneratorInSimulator(0.05, 20, 20.0);

        double mechanicalExtractedJ = res.initialShaftEnergyJ - res.finalShaftEnergyJ;
        assertTrue(mechanicalExtractedJ > 0.0, "Shaft must lose kinetic energy while generating");
        assertTrue(res.totalElectricalDeliveredJ > 0.0, "Load must receive electrical energy");
        assertTrue(res.totalThermalStoredJ > 0.0, "Thermal load must absorb efficiency losses");

        // Mechanical energy extracted from shaft must be >= electrical delivered + thermal stored
        // (difference is drag + minor cooling to ambient + internal resistor losses)
        assertTrue(mechanicalExtractedJ >= res.totalElectricalDeliveredJ + res.totalThermalStoredJ - 1e-3,
                String.format("Energy conservation violated: mechExtracted=%.3f J < elec=%.3f J + thermal=%.3f J",
                        mechanicalExtractedJ, res.totalElectricalDeliveredJ, res.totalThermalStoredJ));
    }

    // -------------------------------------------------------------------------
    // 5. Lifecycle & Edge Cases: detachFromSimulator, ThermalWatchdog, computeTargetVoltage
    // -------------------------------------------------------------------------

    @Test
    void detachFromSimulatorStopsAllGeneratorProcessesCleanly() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();

        MechanicalGeneratorCore gen = new MechanicalGeneratorCore();
        TestShaft shaftEl = new TestShaft(20.0, ShaftDirection.EAST, ShaftDirection.WEST);
        ShaftNetwork net = new ShaftNetwork(shaftEl, shaftEl.getShaftConnectivity());
        net.setRads(100.0);
        gen.setShaft(net);

        gen.attachToSimulator(sim);
        sim.step();
        gen.postSimulatorStep(0.05);

        gen.detachFromSimulator(sim);
        double energyAfterDetach = net.getEnergy();
        double tempAfterDetach = gen.getTemperatureC();

        // Stepping simulator after detach must not drain shaft energy or heat generator
        for (int i = 0; i < 10; i++) {
            sim.step();
            gen.postSimulatorStep(0.05);
        }

        assertEquals(energyAfterDetach, net.getEnergy(), 1e-9, "Detached generator must not drain shaft energy");
        assertEquals(tempAfterDetach, gen.getTemperatureC(), 1e-9, "Detached generator must not change temperature");
        sim.stop();
    }

    @Test
    void thermalWatchdogTriggersDestructionOnOverheat() {
        MechanicalGeneratorCore gen = new MechanicalGeneratorCore();
        AtomicBoolean destroyed = new AtomicBoolean(false);
        AtomicInteger destroyCount = new AtomicInteger(0);
        gen.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                destroyed.set(true);
                destroyCount.incrementAndGet();
            }

            @Override
            public String describe() {
                return "TestGenerator";
            }
        });

        // Default maxTemperatureC is 20 + 130 = 150 C; set far above limit to trigger quickly
        gen.setRelativeTemperatureC(500.0);
        for (int i = 0; i < 100 && !destroyed.get(); i++) {
            gen.postSimulatorStep(0.05);
        }

        assertTrue(destroyed.get(), "ThermalWatchdog must trigger destruct() on sustained overheat");
        assertEquals(1, destroyCount.get());
    }

    @Test
    void computeTargetVoltageAndTemperatureSettersHandleInvalidInputs() {
        MechanicalGeneratorCore gen = new MechanicalGeneratorCore();
        assertEquals(0.0, gen.computeTargetVoltage(Double.NaN), 1e-9);
        assertEquals(0.0, gen.computeTargetVoltage(Double.POSITIVE_INFINITY), 1e-9);
        assertEquals(0.0, gen.computeTargetVoltage(Double.NEGATIVE_INFINITY), 1e-9);
        assertEquals(0.0, gen.computeTargetVoltage(-50.0), 1e-9);
        assertEquals(0.0, gen.computeTargetVoltage(0.0), 1e-9);
        assertEquals(gen.getNominalVoltage(), gen.computeTargetVoltage(gen.getNominalRads()), 1e-9);

        MechanicalGeneratorCore invalidNominal = new MechanicalGeneratorCore(0.0, 200.0, 2000.0, 100.0, 0.95);
        assertEquals(0.0, invalidNominal.computeTargetVoltage(100.0), 1e-9);

        double initialTemp = gen.getTemperatureC();
        gen.setRelativeTemperatureC(Double.NaN);
        assertEquals(initialTemp, gen.getTemperatureC(), 1e-9);
        gen.setRelativeTemperatureC(Double.POSITIVE_INFINITY);
        assertEquals(initialTemp, gen.getTemperatureC(), 1e-9);
    }
}
