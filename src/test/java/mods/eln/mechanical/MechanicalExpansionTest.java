package mods.eln.mechanical;

import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link ClutchCore}, {@link WindTurbineCore}, and {@link WaterTurbineCore}
 * on production {@link Simulator} ({@code overSampling = 50}).
 */
class MechanicalExpansionTest {

    private static Simulator newProductionSimulator() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        return sim;
    }

    @Test
    void clutchDisengagedDoesNotTransferAndEngagedEqualizesMomentum() {
        Simulator sim = newProductionSimulator();
        ClutchCore clutch = new ClutchCore();
        clutch.attachToSimulator(sim);

        ShaftNetwork left = new ShaftNetwork();
        ShaftNetwork right = new ShaftNetwork();
        // Set non-zero masses via dummy elements
        SimpleShaftElementStub leftStub = new SimpleShaftElementStub(10.0);
        SimpleShaftElementStub rightStub = new SimpleShaftElementStub(10.0);
        left = new ShaftNetwork(leftStub, ShaftDirection.WEST);
        right = new ShaftNetwork(rightStub, ShaftDirection.EAST);
        left.setRads(80.0);
        right.setRads(0.0);

        clutch.setLeftShaft(left);
        clutch.setRightShaft(right);

        VoltageSource cmd = new VoltageSource("clutch_cmd", clutch.getElectricalCmdLoad(), null);
        sim.addElectricalComponent(cmd);

        // 0 V -> disengaged
        cmd.setVoltage(0.0);
        sim.step();
        assertTrue(clutch.isSlipping());
        assertEquals(80.0, left.getRads(), 1e-6);
        assertEquals(0.0, right.getRads(), 1e-6);

        // 5 V -> full engagement -> equalizes to ~40 rad/s
        cmd.setVoltage(5.0);
        for (int i = 0; i < 40; i++) {
            sim.step();
        }
        assertFalse(clutch.isSlipping(), "Clutch should lock once speeds equalize");
        assertEquals(left.getRads(), right.getRads(), 1e-3);
        assertEquals(40.0, left.getRads(), 0.5);
        assertTrue(clutch.getWear() > 0.0, "Slipping should accumulate minor wear");
    }

    @Test
    void windTurbineSpinsUpUnderWindAndGeneratesRegulated200VPower() {
        Simulator sim = newProductionSimulator();
        WindTurbineCore windTurbine = new WindTurbineCore();
        windTurbine.attachToSimulator(sim);

        Resistor load = new Resistor(windTurbine.getPositiveLoad(), null).setResistance(40.0);
        sim.addElectricalComponent(load);

        // Below cut-in wind (2 m/s < 3 m/s) -> 0 aero power
        windTurbine.stepSlow(0.05, 2.0);
        assertEquals(0.0, windTurbine.getLastAerodynamicPowerW(), 1e-9);

        // Strong wind (12 m/s) -> spins up and delivers regulated power
        for (int tick = 0; tick < 200; tick++) {
            windTurbine.stepSlow(0.05, 12.0);
            sim.step();
        }

        assertTrue(windTurbine.getRotorRads() > 15.0, "Rotor should spin up in 12 m/s wind");
        assertTrue(windTurbine.getOutputVoltageV() > 80.0, "Wind turbine should generate significant MV voltage");
        assertTrue(windTurbine.getOutputVoltageV() <= WindTurbineCore.MAX_VOLTAGE_V + 1e-6);
        assertTrue(windTurbine.getLastElectricalPowerW() > 100.0, "Wind turbine should deliver power into 40 Ohm load");
    }

    @Test
    void waterTurbineRespondsToFlowingWaterStillWaterAndNoWater() {
        Simulator sim = newProductionSimulator();
        WaterTurbineCore waterTurbine = new WaterTurbineCore();
        waterTurbine.attachToSimulator(sim);

        Resistor load = new Resistor(waterTurbine.getPositiveLoad(), null).setResistance(50.0);
        sim.addElectricalComponent(load);

        // Still water -> 0 factor
        assertEquals(0.0, WaterTurbineCore.computeWaterFactor(true, false, 6000L, false, false), 1e-9);
        // No water -> -1 factor
        assertEquals(-1.0, WaterTurbineCore.computeWaterFactor(false, false, 6000L, false, false), 1e-9);

        // Flowing water during thunderstorm -> boosted power
        double flowFactor = WaterTurbineCore.computeWaterFactor(true, true, 6000L, true, true);
        assertTrue(flowFactor > 2.0);

        for (int tick = 0; tick < 100; tick++) {
            waterTurbine.stepSlow(0.05, flowFactor);
            sim.step();
        }

        assertTrue(waterTurbine.getActualPowerW() > 30.0, "Flowing water + storm should produce > 30 W");
        assertTrue(waterTurbine.getOutputVoltageV() > 20.0 && waterTurbine.getOutputVoltageV() <= 50.0 + 1e-6);

        // Remove water -> decays cleanly
        double beforeDecay = waterTurbine.getFilteredPowerW();
        for (int tick = 0; tick < 40; tick++) {
            waterTurbine.stepSlow(0.05, -1.0);
        }
        assertTrue(waterTurbine.getFilteredPowerW() < beforeDecay * 0.5);
    }

    private static final class SimpleShaftElementStub implements ShaftElement {
        private final double mass;
        private ShaftNetwork net;

        private SimpleShaftElementStub(double mass) {
            this.mass = mass;
        }

        @Override
        public double getShaftMass() {
            return mass;
        }

        @Override
        public java.util.List<ShaftDirection> getShaftConnectivity() {
            return java.util.List.of();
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
}
