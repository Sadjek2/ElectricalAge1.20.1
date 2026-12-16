package mods.eln.capacitor;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class PowerCapacitorTest {

    private static final double DT = 0.05;

    private static IDestructible destructible(Runnable action) {
        return new IDestructible() {
            @Override
            public void destruct() {
                action.run();
            }

            @Override
            public String describe() {
                return "TestCapacitorDestructible";
            }
        };
    }

    @Test
    void chargesFromVoltageSourceAndComputesEnergy() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        PowerCapacitorCore cap = new PowerCapacitorCore();
        cap.updateConfiguration(1, 1); // 0.1 F, 50 V nominal
        cap.attachToSimulator(sim, destructible(() -> fail("Should not explode at 40 V")));

        ElectricalLoad srcNode = new ElectricalLoad();
        srcNode.setSerialResistance(0.0);
        ElectricalLoad midNode = new ElectricalLoad();
        midNode.setSerialResistance(0.0);
        sim.addElectricalLoad(srcNode);
        sim.addElectricalLoad(midNode);

        VoltageSource source = new VoltageSource("src", srcNode, null).setVoltage(40.0);
        Resistor seriesR = new Resistor(srcNode, midNode).setResistance(10.0);
        Resistor gndReturn = new Resistor(cap.getNegativeLoad(), null).setResistance(0.01);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(seriesR);
        sim.addElectricalComponent(gndReturn);
        sim.addElectricalComponent(new ElectricalConnection(midNode, cap.getPositiveLoad()));

        // Tau = R * C = 10 * 0.1 = 1.0 s -> after 5 s (100 ticks) should be > 99% of 40 V
        for (int i = 0; i < 100; i++) {
            cap.preSimulatorStep(DT);
            sim.step();
            cap.postSimulatorStep(DT);
            if (i == 0) {
                assertTrue(cap.getCurrent() > 0.0, "Initial charging current should be positive");
                assertTrue(cap.getPower() > 0.0, "Initial charging power should be positive");
            }
        }

        double v = cap.getVoltage();
        assertTrue(v > 39.0 && v <= 40.05, "Capacitor should charge close to 40 V, was " + v);
        assertEquals(0.5 * cap.getCapacitance() * v * v, cap.getEnergy(), 1e-6);
        assertEquals(v / 50.0 * 100.0, cap.getVoltagePercent(), 1e-3);
    }

    @Test
    void dischargesIntoLoadAfterSourceDisconnected() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        PowerCapacitorCore cap = new PowerCapacitorCore();
        cap.updateConfiguration(1, 1); // 0.1 F, 50 V nominal
        cap.setStoredState(40.0, 0.0, 0.0);
        cap.attachToSimulator(sim, destructible(() -> fail("Should not explode at 40 V")));

        Resistor load = new Resistor(cap.getPositiveLoad(), cap.getNegativeLoad()).setResistance(10.0);
        sim.addElectricalComponent(load);

        double initialEnergy = cap.getEnergy();
        assertEquals(80.0, initialEnergy, 1e-6); // 0.5 * 0.1 * 40^2 = 80 J

        // Step 20 ticks (1.0 s = 1 tau -> voltage drops to ~40 * e^-1 = 14.7 V)
        for (int i = 0; i < 20; i++) {
            cap.preSimulatorStep(DT);
            sim.step();
            cap.postSimulatorStep(DT);
        }

        assertTrue(cap.getVoltage() < 20.0 && cap.getVoltage() > 10.0,
                "Capacitor should discharge through 10 ohm load, was " + cap.getVoltage());
        assertTrue(cap.getEnergy() < initialEnergy * 0.3, "Stored energy should decay");
        assertTrue(cap.getCurrent() < 0.0, "Discharging current should be negative");
        assertTrue(cap.getPower() < 0.0, "Discharging power should be negative");
    }

    @Test
    void capacitanceAndNominalVoltageScaleWithSlots() {
        assertEquals(PowerCapacitorCore.EMPTY_CAPACITANCE, PowerCapacitorCore.computeCapacitance(0, 0));
        assertEquals(PowerCapacitorCore.EMPTY_NOMINAL_VOLTAGE, PowerCapacitorCore.computeNominalVoltage(0));

        double c1x1 = PowerCapacitorCore.computeCapacitance(1, 1);
        double u1 = PowerCapacitorCore.computeNominalVoltage(1);
        assertEquals(0.1, c1x1, 1e-9);
        assertEquals(50.0, u1, 1e-9);

        // Doubling dielectric doubles voltage and quarters capacitance (constant max energy)
        double c1x2 = PowerCapacitorCore.computeCapacitance(1, 2);
        double u2 = PowerCapacitorCore.computeNominalVoltage(2);
        assertEquals(0.025, c1x2, 1e-9);
        assertEquals(100.0, u2, 1e-9);
        assertEquals(0.5 * c1x1 * u1 * u1, 0.5 * c1x2 * u2 * u2, 1e-9);

        // Second redstone steps up along E6 series (0.1 -> 0.15 F)
        assertEquals(0.15, PowerCapacitorCore.computeCapacitance(2, 1), 1e-9);
    }

    @Test
    void punkProcessDissipatesArtificialEnergyOnCapacitanceIncrease() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        PowerCapacitorCore cap = new PowerCapacitorCore();
        cap.updateConfiguration(1, 1); // 0.1 F
        cap.setStoredState(40.0, 0.0, 0.0);
        cap.attachToSimulator(sim, destructible(() -> {}));

        // Increase redstone from 1 to 4 while charged (0.1 F -> 0.33 F)
        cap.updateConfiguration(4, 1);
        assertTrue(cap.getPunkELeft() > 0.0, "PunkProcess should track excess energy deltaE");

        double initialPunk = cap.getPunkELeft();
        for (int i = 0; i < 40; i++) {
            cap.preSimulatorStep(DT);
            sim.step();
            cap.postSimulatorStep(DT);
        }
        assertTrue(cap.getPunkELeft() < initialPunk, "PunkProcess should bleed off excess energy");
    }

    @Test
    void overvoltageTriggersWatchdogDestruction() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        AtomicBoolean destroyed = new AtomicBoolean(false);
        PowerCapacitorCore cap = new PowerCapacitorCore();
        cap.updateConfiguration(1, 1); // 50 V nominal (max 65 V)
        cap.attachToSimulator(sim, destructible(() -> destroyed.set(true)));

        ElectricalLoad srcNode = new ElectricalLoad();
        srcNode.setSerialResistance(0.0);
        sim.addElectricalLoad(srcNode);

        VoltageSource overSource = new VoltageSource("over", srcNode, null).setVoltage(100.0);
        Resistor gndReturn = new Resistor(cap.getNegativeLoad(), null).setResistance(0.01);
        sim.addElectricalComponent(overSource);
        sim.addElectricalComponent(gndReturn);
        sim.addElectricalComponent(new ElectricalConnection(srcNode, cap.getPositiveLoad()));

        for (int i = 0; i < 100 && !destroyed.get(); i++) {
            cap.preSimulatorStep(DT);
            sim.step();
            cap.postSimulatorStep(DT);
        }

        assertTrue(destroyed.get(), "Sustained 100 V on 50 V capacitor should trip BipoleVoltageWatchdog");
    }

    @Test
    void preservesChargeAcrossDetachAndReattach() {
        Simulator sim1 = new Simulator(DT, DT, 1, DT);
        sim1.init();

        PowerCapacitorCore cap = new PowerCapacitorCore();
        cap.updateConfiguration(1, 1);
        cap.setStoredState(35.0, 0.0, 0.0);
        cap.attachToSimulator(sim1, destructible(() -> {}));

        cap.preSimulatorStep(DT);
        sim1.step();
        cap.postSimulatorStep(DT);

        double savedPos = cap.getPositiveVoltage();
        double savedNeg = cap.getNegativeVoltage();
        double savedPunk = cap.getPunkELeft();
        cap.detachFromSimulator(sim1);

        Simulator sim2 = new Simulator(DT, DT, 1, DT);
        sim2.init();

        PowerCapacitorCore restored = new PowerCapacitorCore();
        restored.updateConfiguration(1, 1);
        restored.setStoredState(savedPos, savedNeg, savedPunk);
        restored.attachToSimulator(sim2, destructible(() -> {}));

        restored.preSimulatorStep(DT);
        sim2.step();
        restored.postSimulatorStep(DT);

        assertEquals(savedPos - savedNeg, restored.getVoltage(), 0.1,
                "Restored capacitor should retain its stored voltage across Simulator re-attach");
    }
}
