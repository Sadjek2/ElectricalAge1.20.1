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

/**
 * Independent QA Physics tests for Mechanical expansion (Issue #10):
 * FlywheelCore, ElectricalMotorCore, TachometerCore, RollingShaftMachineCore.
 */
class MechanicalRemainingPhysicsIndependentTest {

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

    // --- ElectricalMotorCore ---

    @Test
    void electricalMotorSoftStartAndCurrentLimitUnderHeavyLoad() {
        Simulator sim = createTestSimulator();
        ElectricalMotorCore motor = new ElectricalMotorCore();
        ShaftNetwork heavyShaft = createShaft(200.0);
        motor.setShaft(heavyShaft);

        ElectricalLoad supplyNode = new ElectricalLoad();
        supplyNode.setSerialResistance(0.025);
        VoltageSource supply = new VoltageSource("Supply200V", supplyNode, null).setVoltage(200.0);
        Resistor link = new Resistor(supplyNode, motor.getWireLoad()).setResistance(0.05);

        sim.addElectricalLoad(supplyNode);
        sim.addElectricalComponent(supply);
        sim.addElectricalComponent(link);
        motor.attachToSimulator(sim);

        double maxObservedCurrent = 0.0;
        for (int i = 0; i < 60; i++) {
            sim.step();
            motor.postSimulatorStep(0.05);
            double currentReq = motor.getDriveCurrentRequest();
            maxObservedCurrent = Math.max(maxObservedCurrent, currentReq);
            assertTrue(currentReq >= 0.0 && currentReq <= 10.0 + 1e-6,
                    "Drive current request must stay within [0, 10A], got " + currentReq);
            if (heavyShaft.getRads() < ElectricalMotorCore.DRIVE_STARTUP_SPEED_LIMIT) {
                assertTrue(motor.getDriveSpeedTarget() <= ElectricalMotorCore.DRIVE_STARTUP_SPEED_LIMIT + 1e-6,
                        "Soft-start target must respect startup speed limit while below 20 rad/s");
            }
        }
        assertTrue(maxObservedCurrent > 1.0, "Motor should draw meaningful current under heavy load");
        assertTrue(Double.isFinite(motor.getTemperatureC()), "Temperature must remain finite");
    }

    @Test
    void electricalMotorStallProtectionTriggersWhenShaftHeldAtZero() {
        Simulator sim = createTestSimulator();
        ElectricalMotorCore motor = new ElectricalMotorCore();
        ShaftNetwork shaft = createShaft(5.0);
        motor.setShaft(shaft);

        ElectricalLoad supplyNode = new ElectricalLoad();
        supplyNode.setSerialResistance(0.025);
        VoltageSource supply = new VoltageSource("Supply200V", supplyNode, null).setVoltage(200.0);
        Resistor link = new Resistor(supplyNode, motor.getWireLoad()).setResistance(0.05);

        sim.addElectricalLoad(supplyNode);
        sim.addElectricalComponent(supply);
        sim.addElectricalComponent(link);
        motor.attachToSimulator(sim);

        boolean targetResetObserved = false;
        double peakTargetBeforeReset = 0.0;
        for (int i = 0; i < 200; i++) {
            shaft.setRads(0.0); // mechanically locked rotor
            sim.step();
            double target = motor.getDriveSpeedTarget();
            if (target < peakTargetBeforeReset - 1.0) {
                targetResetObserved = true;
                break;
            }
            peakTargetBeforeReset = Math.max(peakTargetBeforeReset, target);
        }
        assertTrue(targetResetObserved,
                "Stall protection should reset driveSpeedTarget when rotor is locked at 0 rad/s");
    }

    @Test
    void electricalMotorIdleAndLowSupplyDoNotInjectPhantomEnergy() {
        // Case 1: High impedance (no supply connected), shaft at 0
        Simulator sim1 = createTestSimulator();
        ElectricalMotorCore motor1 = new ElectricalMotorCore();
        ShaftNetwork shaft1 = createShaft(10.0);
        motor1.setShaft(shaft1);
        motor1.attachToSimulator(sim1);

        for (int i = 0; i < 30; i++) {
            sim1.step();
            motor1.postSimulatorStep(0.05);
            assertEquals(0.0, shaft1.getRads(), 1e-9, "Unpowered stationary shaft must not gain phantom speed");
            assertEquals(0.0, shaft1.getEnergy(), 1e-9, "Unpowered stationary shaft must not gain phantom energy");
            assertEquals(0.0, motor1.getDriveCurrentRequest(), 1e-9);
        }

        // Case 2: Low voltage (< 10% of 200V = 20V) with pre-spinning shaft
        Simulator sim2 = createTestSimulator();
        ElectricalMotorCore motor2 = new ElectricalMotorCore();
        ShaftNetwork shaft2 = createShaft(10.0);
        shaft2.setRads(30.0);
        double initialEnergy = shaft2.getEnergy();
        motor2.setShaft(shaft2);

        ElectricalLoad supplyNode = new ElectricalLoad();
        supplyNode.setSerialResistance(0.025);
        VoltageSource lowSupply = new VoltageSource("LowSupply10V", supplyNode, null).setVoltage(10.0);
        Resistor link = new Resistor(supplyNode, motor2.getWireLoad()).setResistance(0.05);

        sim2.addElectricalLoad(supplyNode);
        sim2.addElectricalComponent(lowSupply);
        sim2.addElectricalComponent(link);
        motor2.attachToSimulator(sim2);

        for (int i = 0; i < 20; i++) {
            sim2.step();
            assertEquals(0.0, motor2.getDriveCurrentRequest(), 1e-9);
            assertTrue(shaft2.getEnergy() <= initialEnergy + 1e-6,
                    "Sub-threshold supply must not inject phantom energy into spinning shaft");
        }
    }

    @Test
    void electricalMotorNormalOperatingTempDoesNotDestructAndInvalidDtSafe() {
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
        motor.attachToSimulator(sim);

        motor.postSimulatorStep(0.0);
        motor.postSimulatorStep(-0.05);
        assertFalse(destroyed.get(), "Motor at ambient temp must not destruct on dt<=0");
        assertTrue(Double.isFinite(motor.getTemperatureC()));
        assertEquals(PhysicalConstant.ambientTemperatureCelsius, motor.getTemperatureC(), 1.0);
    }

    // --- FlywheelCore ---

    @Test
    void flywheelMassScaleClampingAndMonotonicScaling() {
        FlywheelCore tiny = new FlywheelCore(0.01);
        assertEquals(0.1, tiny.getMassScale(), 1e-9);
        assertEquals(5.0, tiny.getShaftMass(), 1e-9);
        assertEquals(1.0, tiny.getYTolerance(), 1e-9);
        assertEquals(0.5, tiny.getXzTolerance(), 1e-9);

        FlywheelCore heavy = new FlywheelCore(2.0);
        assertEquals(100.0, heavy.getShaftMass(), 1e-9);
        assertEquals(2.0, heavy.getYTolerance(), 1e-9);
        assertEquals(1.5, heavy.getXzTolerance(), 1e-9);

        double prevMag = -1.0;
        int prevDmg = -1;
        for (double rads = 5.0; rads <= ShaftNetwork.ABSOLUTE_MAXIMUM_SHAFT_SPEED; rads += 5.0) {
            assertTrue(tiny.shouldFling(rads));
            double mag = tiny.computeFlingMagnitude(rads);
            int dmg = tiny.computeFlingDamage(rads);
            assertTrue(mag > prevMag, "Fling magnitude must be strictly increasing up to 250 rad/s");
            assertTrue(dmg >= prevDmg, "Fling damage must be monotonically non-decreasing up to 250 rad/s");
            prevMag = mag;
            prevDmg = dmg;
        }
        assertEquals(1.0, prevMag, 1e-9);
        assertEquals(20, prevDmg);
    }

    @Test
    void flywheelBoundaryAndAdversarialInputs() {
        FlywheelCore core = new FlywheelCore();
        assertFalse(core.shouldFling(-10.0));
        assertFalse(core.shouldFling(4.9999));
        assertFalse(core.shouldFling(Double.NaN));
        assertEquals(0, core.computeFlingDamage(-10.0));
        assertEquals(0, core.computeFlingDamage(Double.NaN));
        assertEquals(0.0, core.computeFlingMagnitude(-10.0), 1e-9);

        assertEquals(1.0, core.computeFlingMagnitude(Double.POSITIVE_INFINITY), 1e-9);
        assertEquals(FlywheelCore.MAX_DAMAGE_CLAMP, core.computeFlingDamage(Double.POSITIVE_INFINITY));

        assertFalse(core.tickTimer(0.0));
        assertFalse(core.tickTimer(-1.0));
        assertFalse(core.tickTimer(0.02));
        assertFalse(core.tickTimer(0.02));
        assertTrue(core.tickTimer(0.02)); // 0.06 >= 0.05 -> fires and resets
        assertFalse(core.tickTimer(0.02)); // reset verified
    }

    // --- TachometerCore ---

    @Test
    void tachometerLinearityClampingAndDegenerateRanges() {
        TachometerCore tach = new TachometerCore();
        tach.setRange(20.0, 120.0);

        assertEquals(0.0, tach.computeOutputVoltage(-10.0), 1e-9);
        assertEquals(0.0, tach.computeOutputVoltage(20.0), 1e-9);
        assertEquals(1.25, tach.computeOutputVoltage(45.0), 1e-9);
        assertEquals(2.5, tach.computeOutputVoltage(70.0), 1e-9);
        assertEquals(3.75, tach.computeOutputVoltage(95.0), 1e-9);
        assertEquals(5.0, tach.computeOutputVoltage(120.0), 1e-9);
        assertEquals(5.0, tach.computeOutputVoltage(500.0), 1e-9);
        assertEquals(5.0, tach.computeOutputVoltage(Double.POSITIVE_INFINITY), 1e-9);
        assertEquals(0.0, tach.computeOutputVoltage(Double.NEGATIVE_INFINITY), 1e-9);

        // Degenerate range: min > max -> clamped to min == max -> 0V
        tach.setRange(100.0, 50.0);
        assertEquals(100.0, tach.getMinRads(), 1e-9);
        assertEquals(100.0, tach.getMaxRads(), 1e-9);
        assertEquals(0.0, tach.computeOutputVoltage(100.0), 1e-9);

        // Non-finite setRange arguments are ignored safely
        tach.setRange(10.0, 110.0);
        tach.setRange(Double.NaN, Double.POSITIVE_INFINITY);
        assertEquals(10.0, tach.getMinRads(), 1e-9);
        assertEquals(110.0, tach.getMaxRads(), 1e-9);

        // Out-of-bounds setRange clamps to [0, 250]
        tach.setRange(-50.0, 500.0);
        assertEquals(0.0, tach.getMinRads(), 1e-9);
        assertEquals(ShaftNetwork.ABSOLUTE_MAXIMUM_SHAFT_SPEED, tach.getMaxRads(), 1e-9);
    }

    // --- RollingShaftMachineCore ---

    @Test
    void rollingShaftMachinePowerCapAndEnergyConservation() {
        RollingShaftMachineCore core = new RollingShaftMachineCore();
        ShaftNetwork shaft = createShaft(100.0);
        shaft.setRads(100.0); // E = 0.5 * 100 * 10000 = 500,000 J
        double startEnergy = shaft.getEnergy();

        double recipeEnergy = 5000.0;
        // Step 1: dt = 0.5s -> max draw = 4000 * 0.5 = 2000 J
        assertFalse(core.step(0.5, shaft, true, recipeEnergy));
        assertEquals(4000.0, core.getLastPowerW(), 1e-6);
        assertEquals(2000.0, core.getProgressJ(), 1e-6);
        assertEquals(startEnergy - 2000.0, shaft.getEnergy(), 1e-4);

        // Step 2: dt = 0.5s -> max draw = 2000 J (total 4000 J)
        assertFalse(core.step(0.5, shaft, true, recipeEnergy));
        assertEquals(4000.0, core.getProgressJ(), 1e-6);
        assertEquals(startEnergy - 4000.0, shaft.getEnergy(), 1e-4);

        // Step 3: dt = 0.5s -> needed = 1000 J (< 2000 J cap), must only draw 1000 J
        assertTrue(core.step(0.5, shaft, true, recipeEnergy));
        assertEquals(0.0, core.getProgressJ(), 1e-6);
        assertEquals(startEnergy - 5000.0, shaft.getEnergy(), 1e-4);
        assertEquals(2000.0, core.getLastPowerW(), 1e-6);
    }

    @Test
    void rollingShaftMachineZeroEnergyAndInvalidStepReset() {
        RollingShaftMachineCore core = new RollingShaftMachineCore();
        ShaftNetwork emptyShaft = createShaft(10.0);
        emptyShaft.setRads(0.0);

        assertFalse(core.step(0.5, emptyShaft, true, 4000.0));
        assertFalse(core.isActive());
        assertEquals(0.0, core.getLastPowerW(), 1e-9);
        assertEquals(0.0, core.getProgressJ(), 1e-9);
        assertEquals(0.0, emptyShaft.getEnergy(), 1e-9);

        // Invalid inputs (dt <= 0, recipeEnergy <= 0, null shaft, NaN)
        ShaftNetwork chargedShaft = createShaft(10.0);
        chargedShaft.setRads(50.0);
        double eBefore = chargedShaft.getEnergy();
        assertFalse(core.step(0.5, chargedShaft, true, 4000.0));
        assertTrue(core.isActive());
        assertEquals(2000.0, core.getProgressJ(), 1e-6);

        assertFalse(core.step(0.0, chargedShaft, true, 4000.0));
        assertFalse(core.isActive());
        assertEquals(0.0, core.getProgressJ(), 1e-9);
        assertEquals(0.0, core.getLastPowerW(), 1e-9);

        assertFalse(core.step(0.5, null, true, 4000.0));
        assertFalse(core.step(0.5, chargedShaft, true, 0.0));
        assertFalse(core.step(Double.NaN, chargedShaft, true, 4000.0));
        assertEquals(eBefore - 2000.0, chargedShaft.getEnergy(), 1e-4);
    }
}
