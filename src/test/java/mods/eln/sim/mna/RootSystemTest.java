package mods.eln.sim.mna;

import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.mna.component.Capacitor;
import mods.eln.sim.mna.component.CurrentSource;
import mods.eln.sim.mna.component.Inductor;
import mods.eln.sim.mna.component.InterSystem;
import mods.eln.sim.mna.component.PowerSource;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.ResistorSwitch;
import mods.eln.sim.mna.component.Transformer;
import mods.eln.sim.mna.component.VoltageSource;
import mods.eln.sim.mna.state.VoltageState;
import mods.eln.sim.mna.state.VoltageStateLineReady;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RootSystemTest {

    @Test
    void physicalConstantsMatchReference() {
        assertEquals(273.15, PhysicalConstant.zeroCelsiusInKelvin, 1e-9);
        assertEquals(20.0, PhysicalConstant.ambientTemperatureCelsius, 1e-9);
        assertEquals(293.15, PhysicalConstant.ambientTemperatureKelvin, 1e-9);
    }

    @Test
    void voltageDividerAndSwitchWorkInRootSystem() {
        RootSystem root = new RootSystem(0.05, 1);
        VoltageState n1 = new VoltageState();
        VoltageState n2 = new VoltageState();
        root.addState(n1);
        root.addState(n2);

        VoltageSource src = new VoltageSource("src", n1, null).setVoltage(60.0);
        ResistorSwitch sw = new ResistorSwitch("sw", n1, n2);
        sw.setResistance(10.0);
        sw.setState(true);
        Resistor load = new Resistor(n2, null).setResistance(20.0);

        root.addComponent(src);
        root.addComponent(sw);
        root.addComponent(load);

        root.step();
        assertEquals(60.0, n1.getVoltage(), 1e-6);
        assertEquals(40.0, n2.getVoltage(), 1e-6);
        assertEquals(2.0, load.getCurrent(), 1e-6);
        assertEquals(2.0, src.getCurrent(), 1e-6);

        sw.setState(false);
        root.step();
        assertEquals(60.0, n1.getVoltage(), 1e-6);
        assertEquals(0.0, n2.getVoltage(), 1e-3);
    }

    @Test
    void currentSourceDrivesLoadVoltage() {
        RootSystem root = new RootSystem(0.05, 1);
        VoltageState n1 = new VoltageState();
        root.addState(n1);

        CurrentSource cs = new CurrentSource("cs", n1, null).setCurrent(0.5);
        Resistor r = new Resistor(n1, null).setResistance(20.0);
        root.addComponent(cs);
        root.addComponent(r);

        root.step();
        assertEquals(10.0, n1.getVoltage(), 1e-6);
        assertEquals(0.5, r.getCurrent(), 1e-6);
    }

    @Test
    void lineSimplificationPreservesIntermediateNodeVoltages() {
        RootSystem root = new RootSystem(0.05, 1);
        VoltageState n0 = new VoltageState();
        VoltageStateLineReady n1 = new VoltageStateLineReady();
        VoltageStateLineReady n2 = new VoltageStateLineReady();
        VoltageState n3 = new VoltageState();
        n1.setCanBeSimplifiedByLine(true);
        n2.setCanBeSimplifiedByLine(true);

        root.addState(n0);
        root.addState(n1);
        root.addState(n2);
        root.addState(n3);

        root.addComponent(new VoltageSource("v", n0, null).setVoltage(30.0));
        root.addComponent(new Resistor(n0, n1).setResistance(10.0));
        root.addComponent(new Resistor(n1, n2).setResistance(10.0));
        root.addComponent(new Resistor(n2, n3).setResistance(10.0));
        root.addComponent(new Resistor(n3, null).pullDown());

        root.step();
        assertTrue(n1.isAbstracted(), "Middle line nodes should be abstracted into a Line");
        assertTrue(n2.isAbstracted());
        assertEquals(30.0, n0.getVoltage(), 1e-4);
        assertEquals(30.0, n1.getVoltage(), 1e-4);
        assertEquals(30.0, n2.getVoltage(), 1e-4);
        assertEquals(30.0, n3.getVoltage(), 1e-4);
    }

    @Test
    void capacitorChargesAndInductorRampsOverSteps() {
        // RC circuit: 10V -> 10 Ohm -> 0.1F capacitor to ground (tau = 1.0s)
        RootSystem rcRoot = new RootSystem(0.05, 1);
        VoltageState cNode = new VoltageState();
        VoltageState sNode = new VoltageState();
        rcRoot.addState(sNode);
        rcRoot.addState(cNode);
        rcRoot.addComponent(new VoltageSource("v", sNode, null).setVoltage(10.0));
        rcRoot.addComponent(new Resistor(sNode, cNode).setResistance(10.0));
        Capacitor cap = new Capacitor(cNode, null);
        cap.setCoulombs(0.1);
        rcRoot.addComponent(cap);

        for (int i = 0; i < 100; i++) {
            rcRoot.step();
        }
        assertTrue(cNode.getVoltage() > 9.9, "Capacitor should charge close to 10V after 5 tau");
        assertTrue(cap.getEnergy() > 4.9);

        // RL circuit: 10V -> 10 Ohm -> 1H inductor to ground (tau = 0.1s)
        RootSystem rlRoot = new RootSystem(0.01, 1);
        VoltageState lsNode = new VoltageState();
        VoltageState lNode = new VoltageState();
        rlRoot.addState(lsNode);
        rlRoot.addState(lNode);
        rlRoot.addComponent(new VoltageSource("v", lsNode, null).setVoltage(10.0));
        rlRoot.addComponent(new Resistor(lsNode, lNode).setResistance(10.0));
        Inductor ind = new Inductor("ind", lNode, null);
        ind.setInductance(1.0);
        rlRoot.addComponent(ind);

        for (int i = 0; i < 100; i++) {
            rlRoot.step();
        }
        assertEquals(1.0, ind.getCurrent(), 1e-3, "Inductor current should reach V/R = 1A");
        assertEquals(0.5, ind.getEnergy(), 1e-3);
    }

    @Test
    void transformerStepsUpVoltageByRatio() {
        RootSystem root = new RootSystem(0.05, 1);
        VoltageState p = new VoltageState();
        VoltageState s = new VoltageState();
        root.addState(p);
        root.addState(s);

        root.addComponent(new VoltageSource("v", p, null).setVoltage(50.0));
        Transformer tx = new Transformer(p, s);
        tx.setRatio(4.0);
        root.addComponent(tx);
        root.addComponent(new Resistor(s, null).setResistance(100.0));

        root.step();
        assertEquals(50.0, p.getVoltage(), 1e-4);
        assertEquals(200.0, s.getVoltage(), 1e-3);
    }

    @Test
    void powerSourceRegulatesConstantPowerAndClampsLimits() {
        RootSystem root = new RootSystem(0.05, 1);
        VoltageState n = new VoltageState();
        root.addState(n);

        PowerSource ps = new PowerSource("gen", n);
        ps.setPower(100.0);
        ps.setMaximums(50.0, 5.0);
        Resistor load = new Resistor(n, null).setResistance(16.0);

        root.addComponent(ps);
        root.addComponent(load);

        root.step();
        // P = U^2 / R => U = sqrt(100 * 16) = 40V (< 50V max), I = 2.5A (< 5A max)
        assertEquals(40.0, n.getVoltage(), 1e-3);
        assertEquals(2.5, ps.getCurrent(), 1e-3);
        assertEquals(100.0, ps.getEffectivePower(), 1e-2);
    }

    @Test
    void interSystemBridgesTwoSubsystems() {
        RootSystem root = new RootSystem(0.1, 4);
        VoltageState n1 = new VoltageState();
        VoltageState n2 = new VoltageState();
        VoltageState n11 = new VoltageState();
        VoltageState n12 = new VoltageState();
        root.addState(n1);
        root.addState(n2);
        root.addState(n11);
        root.addState(n12);

        root.addComponent(new VoltageSource("u1", n1, null).setVoltage(10.0));
        root.addComponent(new Resistor(n1, n2).setResistance(10.0));
        root.addComponent(new Resistor(n2, null).setResistance(20.0));

        root.addComponent(new VoltageSource("u11", n11, null).setVoltage(10.0));
        root.addComponent(new Resistor(n11, n12).setResistance(10.0));
        root.addComponent(new Resistor(n12, null).setResistance(30.0));

        root.addComponent(new InterSystem().setResistance(10.0).connectTo(n2, n12));

        for (int i = 0; i < 30; i++) {
            root.step();
        }
        assertTrue(Double.isFinite(n2.getVoltage()) && n2.getVoltage() > 0.0);
        assertTrue(Double.isFinite(n12.getVoltage()) && n12.getVoltage() > 0.0);
    }
}
