package mods.eln.mechanical;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent QA Physics tests for {@link ClutchCore}, {@link WindTurbineCore},
 * {@link WaterTurbineCore}, and {@link ShaftNetwork} decoupling behavior.
 */
class MechanicalExpansionPhysicsIndependentTest {

    private static Simulator newProductionSimulator() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        return sim;
    }

    // =========================================================================
    // 1. Clutch Edge Cases & ShaftNetwork Decoupling
    // =========================================================================

    @Test
    void clutchAsymmetricInertiaConservesMomentumWhileSlippingAndAtLock() {
        Simulator sim = newProductionSimulator();
        ClutchCore clutch = new ClutchCore();
        clutch.attachToSimulator(sim);

        ShaftNetwork left = new ShaftNetwork(new SimpleShaftStub(20.0), ShaftDirection.WEST);
        ShaftNetwork right = new ShaftNetwork(new SimpleShaftStub(5.0), ShaftDirection.EAST);
        left.setRads(80.0);
        right.setRads(0.0);

        clutch.setLeftShaft(left);
        clutch.setRightShaft(right);

        VoltageSource cmd = new VoltageSource("clutch_cmd", clutch.getElectricalCmdLoad(), null);
        sim.addElectricalComponent(cmd);
        cmd.setVoltage(5.0);

        double initialMomentum = 20.0 * 80.0 + 5.0 * 0.0; // 1600.0

        // First slipping tick: torque = 50 -> left drops by 50/20 = 2.5, right gains 50/5 = 10.0
        sim.step();
        assertTrue(clutch.isSlipping());
        assertEquals(77.5, left.getRads(), 1e-6);
        assertEquals(10.0, right.getRads(), 1e-6);
        assertEquals(initialMomentum, 20.0 * left.getRads() + 5.0 * right.getRads(), 1e-6);

        // Run until locked
        for (int i = 0; i < 20 && clutch.isSlipping(); i++) {
            sim.step();
        }
        assertFalse(clutch.isSlipping(), "Clutch should lock after velocities converge");
        double expectedMerged = initialMomentum / (20.0 + 5.0); // 64.0
        assertEquals(expectedMerged, left.getRads(), 1e-4);
        assertEquals(expectedMerged, right.getRads(), 1e-4);
    }

    @Test
    void wornOutClutchDisengagesEvenAtFull5VSignal() {
        Simulator sim = newProductionSimulator();
        ClutchCore clutch = new ClutchCore();
        clutch.attachToSimulator(sim);
        clutch.setWear(1.0);

        ShaftNetwork left = new ShaftNetwork(new SimpleShaftStub(10.0), ShaftDirection.WEST);
        ShaftNetwork right = new ShaftNetwork(new SimpleShaftStub(10.0), ShaftDirection.EAST);
        left.setRads(60.0);
        right.setRads(10.0);

        clutch.setLeftShaft(left);
        clutch.setRightShaft(right);

        VoltageSource cmd = new VoltageSource("clutch_cmd", clutch.getElectricalCmdLoad(), null);
        sim.addElectricalComponent(cmd);
        cmd.setVoltage(5.0);

        for (int i = 0; i < 10; i++) {
            sim.step();
        }

        assertTrue(clutch.isSlipping(), "Worn-out clutch (wear >= 1.0) must stay disengaged");
        assertEquals(60.0, left.getRads(), 1e-6);
        assertEquals(10.0, right.getRads(), 1e-6);
    }

    @Test
    void pinEngagedPreventsSlippingUnderLargeVelocityMismatch() {
        Simulator sim = newProductionSimulator();
        ClutchCore clutch = new ClutchCore();
        clutch.attachToSimulator(sim);

        ShaftNetwork left = new ShaftNetwork(new SimpleShaftStub(10.0), ShaftDirection.WEST);
        ShaftNetwork right = new ShaftNetwork(new SimpleShaftStub(10.0), ShaftDirection.EAST);
        left.setRads(20.0);
        right.setRads(20.0);

        clutch.setLeftShaft(left);
        clutch.setRightShaft(right);

        VoltageSource cmd = new VoltageSource("clutch_cmd", clutch.getElectricalCmdLoad(), null);
        sim.addElectricalComponent(cmd);
        cmd.setVoltage(5.0);

        // Lock first
        sim.step();
        assertFalse(clutch.isSlipping());

        // With pinEngaged = true, a velocity mismatch > maxDynamicTorque * clutching (50) must stay locked
        clutch.setPinEngaged(true);
        left.setRads(150.0);
        right.setRads(0.0);
        sim.step();
        assertFalse(clutch.isSlipping(), "pinEngaged=true should keep clutch locked");
        assertEquals(75.0, left.getRads(), 1e-6);
        assertEquals(75.0, right.getRads(), 1e-6);

        // With pinEngaged = false, the same large mismatch must break lock into slipping
        clutch.setPinEngaged(false);
        left.setRads(150.0);
        right.setRads(0.0);
        sim.step();
        assertTrue(clutch.isSlipping(), "pinEngaged=false should break lock when |wL - wR| > maxDynamicTorque * clutching");
    }

    @Test
    void clutchGuardsAgainstNonFiniteAndInvalidInputs() {
        ClutchCore clutch = new ClutchCore();
        clutch.setWear(0.25);
        clutch.setWear(Double.NaN);
        clutch.setWear(Double.POSITIVE_INFINITY);
        clutch.setWear(Double.NEGATIVE_INFINITY);
        assertEquals(0.25, clutch.getWear(), 1e-9);

        clutch.setWear(-1.0);
        assertEquals(0.0, clutch.getWear(), 1e-9);
        clutch.setWear(2.0);
        assertEquals(1.0, clutch.getWear(), 1e-9);

        clutch.setMaxDynamicTorque(80.0);
        clutch.setMaxDynamicTorque(Double.NaN);
        clutch.setMaxDynamicTorque(Double.POSITIVE_INFINITY);
        clutch.setMaxDynamicTorque(0.0);
        clutch.setMaxDynamicTorque(-20.0);
        assertEquals(80.0, clutch.getMaxDynamicTorque(), 1e-9);

        ShaftNetwork left = new ShaftNetwork(new SimpleShaftStub(10.0), ShaftDirection.WEST);
        ShaftNetwork right = new ShaftNetwork(new SimpleShaftStub(10.0), ShaftDirection.EAST);
        left.setRads(40.0);
        right.setRads(10.0);
        clutch.setLeftShaft(left);
        clutch.setRightShaft(right);

        clutch.getElectricalCmdLoad().setVoltage(Double.NaN);
        assertEquals(0.0, clutch.getClutchingFactor(), 1e-9);
        clutch.snapshotPreVelocities();
        clutch.stepClutch(0.05);
        assertTrue(clutch.isSlipping());
        assertEquals(40.0, left.getRads(), 1e-9);
        assertEquals(10.0, right.getRads(), 1e-9);

        clutch.getElectricalCmdLoad().setVoltage(Double.POSITIVE_INFINITY);
        assertEquals(0.0, clutch.getClutchingFactor(), 1e-9);
        clutch.snapshotPreVelocities();
        clutch.stepClutch(0.05);
        assertEquals(40.0, left.getRads(), 1e-9);
        assertEquals(10.0, right.getRads(), 1e-9);
    }

    @Test
    void shaftNetworkRebuildDoesNotBridgeAcrossDecouplingElement() {
        // Chain: extraLeft -- leftElem -- decouplingElem(W|E) -- rightElem
        TopologyShaftStub extraLeft = new TopologyShaftStub(5.0, true, List.of(ShaftDirection.EAST));
        TopologyShaftStub leftElem = new TopologyShaftStub(10.0, true, List.of(ShaftDirection.WEST, ShaftDirection.EAST));
        TopologyShaftStub decouplingElem = new TopologyShaftStub(5.0, false, List.of(ShaftDirection.WEST, ShaftDirection.EAST));
        TopologyShaftStub rightElem = new TopologyShaftStub(10.0, true, List.of(ShaftDirection.WEST));

        extraLeft.setNeighbor(ShaftDirection.EAST, leftElem);
        leftElem.setNeighbor(ShaftDirection.WEST, extraLeft);
        leftElem.setNeighbor(ShaftDirection.EAST, decouplingElem);
        decouplingElem.setNeighbor(ShaftDirection.WEST, leftElem);
        decouplingElem.setNeighbor(ShaftDirection.EAST, rightElem);
        rightElem.setNeighbor(ShaftDirection.WEST, decouplingElem);

        // Build two separate shaft networks on either side of the decoupling element
        ShaftNetwork leftNet = new ShaftNetwork(leftElem, List.of(ShaftDirection.WEST, ShaftDirection.EAST));
        leftNet.mergeShafts(new ShaftNetwork(extraLeft, ShaftDirection.EAST), leftElem, true);
        leftNet.mergeShafts(new ShaftNetwork(decouplingElem, ShaftDirection.WEST), decouplingElem, true);
        leftNet.setRads(50.0);

        ShaftNetwork rightNet = new ShaftNetwork(decouplingElem, ShaftDirection.EAST);
        rightNet.mergeShafts(new ShaftNetwork(rightElem, ShaftDirection.WEST), rightElem, true);
        rightNet.setRads(10.0);

        // Trigger rebuildNetwork on leftNet by disconnecting extraLeft
        leftNet.disconnectShaft(extraLeft);

        ShaftNetwork rebuiltLeft = leftElem.getShaft(ShaftDirection.EAST);
        ShaftNetwork afterRight = rightElem.getShaft(ShaftDirection.WEST);

        assertNotNull(rebuiltLeft);
        assertNotNull(afterRight);
        assertNotSame(rebuiltLeft, afterRight,
                "rebuildNetwork must NOT merge left and right sides across a decoupling element (isInternalShaftCoupled() == false)");
        assertNotSame(decouplingElem.getShaft(ShaftDirection.WEST), decouplingElem.getShaft(ShaftDirection.EAST),
                "Decoupling element's WEST and EAST ports must remain in separate networks");
        assertEquals(10.0, afterRight.getRads(), 1e-9);
    }

    // =========================================================================
    // 2. Wind Turbine Aerodynamics & Regulation
    // =========================================================================

    @Test
    void windTurbinePowerCoefficientPeaksAtOptimalTsrAndDropsOutside() {
        double wind = 10.0;
        double optRads = WindTurbineCore.optimalRotorRads(wind); // 6.0 * 10 / 2 = 30.0
        assertEquals(30.0, optRads, 1e-9);

        double cpPeak = WindTurbineCore.powerCoefficient(optRads, wind);
        assertEquals(WindTurbineCore.MAX_POWER_COEFFICIENT, cpPeak, 1e-9);

        // Below optimal TSR (lambda = 3.0)
        double cpLow = WindTurbineCore.powerCoefficient(optRads * 0.5, wind);
        assertTrue(cpLow > 0.0 && cpLow < cpPeak, "Cp should drop below optimal TSR");

        // Above optimal TSR (lambda = 12.0)
        double cpHigh = WindTurbineCore.powerCoefficient(optRads * 2.0, wind);
        assertTrue(cpHigh > 0.0 && cpHigh < cpPeak, "Cp should drop above optimal TSR");

        // Below cut-in wind (3.0 m/s)
        assertEquals(0.0, WindTurbineCore.powerCoefficient(optRads, 2.99), 1e-9);
        assertEquals(0.0, WindTurbineCore.availableWindPower(2.99), 1e-9);
        assertEquals(0.0, WindTurbineCore.aerodynamicPower(optRads, 2.99), 1e-9);
    }

    @Test
    void windTurbineReverseCurrentDiodeGuardPreventsSinkingFromHigherVoltageBus() {
        Simulator sim = newProductionSimulator();
        WindTurbineCore windTurbine = new WindTurbineCore();
        windTurbine.attachToSimulator(sim);
        windTurbine.setRotorRads(18.0); // noLoadVoltage = 100 V

        // Connect a 220 V bus through a 1 Ohm series resistor
        ElectricalLoad busLoad = new ElectricalLoad();
        busLoad.setSerialResistance(0.005);
        sim.addElectricalLoad(busLoad);
        VoltageSource busSource = new VoltageSource("Bus220V", busLoad, null);
        busSource.setVoltage(220.0);
        sim.addElectricalComponent(busSource);
        Resistor tie = new Resistor(busLoad, windTurbine.getPositiveLoad()).setResistance(1.0);
        sim.addElectricalComponent(tie);

        for (int i = 0; i < 20; i++) {
            sim.step();
        }

        // VoltageSource current in ELN is positive when sinking? Or check tie current:
        // If diode guard works, positiveLoad voltage >= 220 V (or equal to bus voltage) and no current flows into turbine.
        assertTrue(windTurbine.getPositiveLoad().getVoltage() >= 220.0 - 1e-2,
                "Turbine terminal must not pull down higher-voltage bus");
        assertTrue(Math.abs(busLoad.getVoltage() - windTurbine.getPositiveLoad().getVoltage()) < 1e-2,
                "No reverse current should flow from 220V bus into 100V wind turbine");
    }

    @Test
    void windTurbineCurrentLimitCapsAt15AUnderShortCircuit() {
        Simulator sim = newProductionSimulator();
        WindTurbineCore windTurbine = new WindTurbineCore();
        windTurbine.attachToSimulator(sim);

        Resistor shortCircuit = new Resistor(windTurbine.getPositiveLoad(), null).setResistance(0.1);
        sim.addElectricalComponent(shortCircuit);

        for (int i = 0; i < 80; i++) {
            windTurbine.setRotorRads(WindTurbineCore.NOMINAL_ROTOR_RADS); // 200 V no-load
            sim.step();
        }

        double loadCurrent = windTurbine.getPositiveLoad().getVoltage() / 0.1;
        assertTrue(loadCurrent <= WindTurbineCore.REGULATOR_CURRENT_LIMIT_A + 0.1,
                "Short-circuit current must be capped at 15 A, was " + loadCurrent);
        assertTrue(loadCurrent >= WindTurbineCore.REGULATOR_CURRENT_LIMIT_A - 0.5,
                "Regulator should deliver ~15 A into 0.1 Ohm short circuit, was " + loadCurrent);
    }

    @Test
    void windTurbineGuardsAgainstNonFiniteInputs() {
        WindTurbineCore windTurbine = new WindTurbineCore();
        windTurbine.setRotorRads(25.0);
        windTurbine.setRotorRads(Double.NaN);
        windTurbine.setRotorRads(Double.POSITIVE_INFINITY);
        windTurbine.setRotorRads(Double.NEGATIVE_INFINITY);
        assertEquals(25.0, windTurbine.getRotorRads(), 1e-9);

        windTurbine.setEnvironmentWindFactor(0.75);
        windTurbine.setEnvironmentWindFactor(Double.NaN);
        windTurbine.setEnvironmentWindFactor(Double.POSITIVE_INFINITY);
        assertEquals(0.75, windTurbine.getEnvironmentWindFactor(), 1e-9);

        windTurbine.stepSlow(0.05, Double.NaN);
        assertEquals(0.0, windTurbine.getWindSpeedMs(), 1e-9);
        assertEquals(0.0, windTurbine.getLastAerodynamicPowerW(), 1e-9);
        assertTrue(Double.isFinite(windTurbine.getRotorRads()) && windTurbine.getRotorRads() >= 0.0);

        windTurbine.stepSlow(0.05, Double.POSITIVE_INFINITY);
        assertEquals(0.0, windTurbine.getWindSpeedMs(), 1e-9);
        assertTrue(Double.isFinite(windTurbine.getRotorRads()) && windTurbine.getRotorRads() >= 0.0);
    }

    // =========================================================================
    // 3. Water Turbine Regulation & Guards
    // =========================================================================

    @Test
    void waterTurbineCapsOpenCircuitAt50VAndShortCircuitAt3A() {
        // Open-circuit (very high resistance) -> capped at 50 V
        Simulator openSim = newProductionSimulator();
        WaterTurbineCore openTurbine = new WaterTurbineCore();
        openTurbine.attachToSimulator(openSim);
        openTurbine.setFilteredPowerW(200.0);
        Resistor highLoad = new Resistor(openTurbine.getPositiveLoad(), null).setResistance(1_000_000.0);
        openSim.addElectricalComponent(highLoad);

        for (int i = 0; i < 20; i++) {
            openSim.step();
        }
        assertTrue(openTurbine.getOutputVoltageV() <= WaterTurbineCore.MAX_VOLTAGE_V + 1e-4,
                "Open-circuit voltage must cap at 50 V");
        assertTrue(openTurbine.getOutputVoltageV() >= WaterTurbineCore.MAX_VOLTAGE_V - 0.5,
                "Open-circuit voltage should reach ~50 V");

        // Short-circuit (0.05 Ohm) -> capped at 3 A
        Simulator shortSim = newProductionSimulator();
        WaterTurbineCore shortTurbine = new WaterTurbineCore();
        shortTurbine.attachToSimulator(shortSim);
        shortTurbine.setFilteredPowerW(200.0);
        Resistor lowLoad = new Resistor(shortTurbine.getPositiveLoad(), null).setResistance(0.05);
        shortSim.addElectricalComponent(lowLoad);

        for (int i = 0; i < 20; i++) {
            shortSim.step();
        }
        double currentA = shortTurbine.getOutputVoltageV() / 0.05;
        assertTrue(currentA <= WaterTurbineCore.MAX_CURRENT_A + 1e-2,
                "Short-circuit current must cap at 3 A, was " + currentA);
    }

    @Test
    void waterTurbineComputeWaterFactorBoundsAndWeatherMultipliers() {
        double minClear = Double.POSITIVE_INFINITY;
        double maxClear = Double.NEGATIVE_INFINITY;

        for (long tick = -24000L; tick <= 24000L; tick += 200L) {
            double clear = WaterTurbineCore.computeWaterFactor(true, true, tick, false, false);
            double rain = WaterTurbineCore.computeWaterFactor(true, true, tick, true, false);
            double thunder = WaterTurbineCore.computeWaterFactor(true, true, tick, false, true);
            double rainAndThunder = WaterTurbineCore.computeWaterFactor(true, true, tick, true, true);

            assertTrue(clear >= 0.8 - 1e-9 && clear <= 1.2 + 1e-9,
                    "Clear water factor out of [0.8, 1.2] at tick " + tick + ": " + clear);
            assertEquals(clear * 2.0, rain, 1e-9, "Rain multiplier should be 2.0x");
            assertEquals(clear * 3.0, thunder, 1e-9, "Thunder multiplier should be 3.0x");
            assertEquals(thunder, rainAndThunder, 1e-9, "Thunder takes precedence over rain");

            minClear = Math.min(minClear, clear);
            maxClear = Math.max(maxClear, clear);
        }

        assertEquals(0.8, minClear, 1e-3);
        assertEquals(1.2, maxClear, 1e-3);
    }

    @Test
    void waterTurbineGuardsAgainstNonFiniteAndRepeatedAttachDetach() {
        WaterTurbineCore turbine = new WaterTurbineCore();
        turbine.setFilteredPowerW(25.0);
        turbine.setFilteredPowerW(Double.NaN);
        turbine.setFilteredPowerW(Double.POSITIVE_INFINITY);
        assertEquals(25.0, turbine.getFilteredPowerW(), 1e-9);

        turbine.stepSlow(0.05, Double.NaN);
        turbine.stepSlow(0.05, Double.NEGATIVE_INFINITY);
        assertEquals(25.0, turbine.getFilteredPowerW(), 1e-9);

        Simulator sim1 = newProductionSimulator();
        Simulator sim2 = newProductionSimulator();

        turbine.attachToSimulator(sim1);
        turbine.attachToSimulator(sim1); // idempotent
        turbine.attachToSimulator(sim2); // detaches from sim1, attaches to sim2
        turbine.detachFromSimulator(sim2);
        turbine.detachFromSimulator(sim2); // idempotent
        turbine.detachFromSimulator(null); // no-op

        turbine.attachToSimulator(sim2);
        Resistor load = new Resistor(turbine.getPositiveLoad(), null).setResistance(50.0);
        sim2.addElectricalComponent(load);
        turbine.stepSlow(0.05, 1.0);
        sim2.step();
        assertTrue(Double.isFinite(turbine.getOutputVoltageV()));
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private static final class SimpleShaftStub implements ShaftElement {
        private final double mass;
        private ShaftNetwork net;

        private SimpleShaftStub(double mass) {
            this.mass = mass;
        }

        @Override
        public double getShaftMass() {
            return mass;
        }

        @Override
        public List<ShaftDirection> getShaftConnectivity() {
            return List.of();
        }

        @Override
        public ShaftNetwork getShaft(ShaftDirection dir) {
            return net;
        }

        @Override
        public void setShaft(ShaftDirection dir, ShaftNetwork net) {
            this.net = net;
        }

        @Override
        public ShaftElement getNeighborElement(ShaftDirection dir) {
            return null;
        }

        @Override
        public boolean isShaftElementDestructing() {
            return false;
        }
    }

    private static final class TopologyShaftStub implements ShaftElement {
        private final double mass;
        private final boolean coupled;
        private final List<ShaftDirection> connectivity;
        private final Map<ShaftDirection, ShaftNetwork> shafts = new EnumMap<>(ShaftDirection.class);
        private final Map<ShaftDirection, ShaftElement> neighbors = new EnumMap<>(ShaftDirection.class);

        private TopologyShaftStub(double mass, boolean coupled, List<ShaftDirection> connectivity) {
            this.mass = mass;
            this.coupled = coupled;
            this.connectivity = connectivity;
        }

        void setNeighbor(ShaftDirection dir, ShaftElement neighbor) {
            neighbors.put(dir, neighbor);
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
            return shafts.get(dir);
        }

        @Override
        public void setShaft(ShaftDirection dir, ShaftNetwork net) {
            shafts.put(dir, net);
        }

        @Override
        public ShaftElement getNeighborElement(ShaftDirection dir) {
            return neighbors.get(dir);
        }

        @Override
        public boolean isShaftElementDestructing() {
            return false;
        }

        @Override
        public boolean isInternalShaftCoupled() {
            return coupled;
        }
    }
}
