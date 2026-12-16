package mods.eln.mechanical;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class MechanicalRemainingTest {

    private static Simulator createTestSimulator() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.0025);
        sim.init();
        return sim;
    }

    private static ShaftNetwork createShaft(double mass) {
        ShaftElement element = new ShaftElement() {
            private ShaftNetwork net;

            @Override
            public double getShaftMass() {
                return mass;
            }

            @Override
            public List<ShaftDirection> getShaftConnectivity() {
                return List.of(ShaftDirection.NORTH, ShaftDirection.SOUTH);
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
        };
        return new ShaftNetwork(element, ShaftDirection.NORTH);
    }

    @Test
    void flywheelMassAndFlingCalculations() {
        FlywheelCore core = new FlywheelCore();
        assertEquals(50.0, core.getShaftMass(), 1e-6);
        assertFalse(core.shouldFling(4.9));
        assertEquals(0, core.computeFlingDamage(4.9));
        assertEquals(0.0, core.computeFlingMagnitude(4.9), 1e-9);

        assertTrue(core.shouldFling(5.0));
        assertTrue(core.computeFlingDamage(5.0) >= 1);
        assertTrue(core.computeFlingMagnitude(100.0) > 0.0);
        assertEquals(1.0, core.computeFlingMagnitude(ShaftNetwork.ABSOLUTE_MAXIMUM_SHAFT_SPEED + 500.0), 1e-9);
        assertEquals(20, core.computeFlingDamage(ShaftNetwork.ABSOLUTE_MAXIMUM_SHAFT_SPEED), 1);

        assertFalse(core.tickTimer(0.02));
        assertTrue(core.tickTimer(0.03));
    }

    @Test
    void electricalMotorSpinsUpShaftWhenPowered() {
        Simulator sim = createTestSimulator();
        ElectricalMotorCore motor = new ElectricalMotorCore();
        ShaftNetwork shaft = createShaft(5.0);
        motor.setShaft(shaft);

        ElectricalLoad supplyNode = new ElectricalLoad();
        supplyNode.setSerialResistance(0.025);
        VoltageSource supply = new VoltageSource("TestSupply200V", supplyNode, null).setVoltage(200.0);
        Resistor link = new Resistor(supplyNode, motor.getWireLoad()).setResistance(0.05);

        sim.addElectricalLoad(supplyNode);
        sim.addElectricalComponent(supply);
        sim.addElectricalComponent(link);
        motor.attachToSimulator(sim);

        for (int i = 0; i < 40; i++) {
            sim.step();
        }

        assertTrue(shaft.getRads() > 1.0, "Motor should spin up shaft when powered by 200V");
        assertTrue(shaft.getEnergy() > 0.0, "Motor should transfer kinetic energy to shaft");
        assertTrue(motor.getDriveCurrentRequest() > 0.0, "Motor drive should request current");
    }

    @Test
    void electricalMotorTriggersThermalDestructOnOverheat() {
        Simulator sim = createTestSimulator();
        ElectricalMotorCore motor = new ElectricalMotorCore();
        ShaftNetwork shaft = createShaft(5.0);
        motor.setShaft(shaft);

        AtomicBoolean destroyed = new AtomicBoolean(false);
        motor.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                destroyed.set(true);
            }

            @Override
            public String describe() {
                return "TestMotor";
            }
        });
        motor.setTemperatureC(PhysicalConstant.ambientTemperatureCelsius + 250.0);
        motor.attachToSimulator(sim);

        for (int i = 0; i < 40 && !destroyed.get(); i++) {
            motor.postSimulatorStep(0.05);
        }
        assertTrue(destroyed.get(), "ThermalWatchdog should trigger destruct on overheat");
    }

    @Test
    void tachometerOutputsScaledVoltageInSimulator() {
        Simulator sim = createTestSimulator();
        TachometerCore tach = new TachometerCore();
        ShaftNetwork shaft = createShaft(5.0);
        tach.setShaft(shaft);
        tach.setRange(10.0, 110.0);
        tach.attachToSimulator(sim);

        shaft.setRads(60.0);
        sim.step();
        assertEquals(2.5, tach.getLastOutputVoltage(), 1e-3);
        assertEquals(2.5, tach.getOutputLoad().getVoltage(), 0.05);

        shaft.setRads(200.0);
        sim.step();
        assertEquals(5.0, tach.getLastOutputVoltage(), 1e-3);

        tach.setRange(50.0, 50.0);
        assertEquals(0.0, tach.computeOutputVoltage(50.0), 1e-9);
    }

    @Test
    void rollingShaftMachineConsumesShaftEnergyAndCompletesRecipe() {
        RollingShaftMachineCore core = new RollingShaftMachineCore();
        ShaftNetwork shaft = createShaft(10.0);
        shaft.setRads(50.0); // E = 0.5 * 10 * 2500 = 12500 J

        double recipeEnergy = 4000.0;
        assertFalse(core.step(0.5, shaft, true, recipeEnergy));
        assertEquals(2000.0, core.getProgressJ(), 1e-6);
        assertEquals(0.5, core.getProgressNormalized(), 1e-6);
        assertTrue(core.isActive());

        assertTrue(core.step(0.5, shaft, true, recipeEnergy));
        assertEquals(0.0, core.getProgressJ(), 1e-6);
        assertEquals(12500.0 - 4000.0, shaft.getEnergy(), 1e-3);

        assertFalse(core.step(0.5, shaft, false, recipeEnergy));
        assertFalse(core.isActive());
    }
}
