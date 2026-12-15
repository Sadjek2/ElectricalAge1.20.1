package mods.eln.logic;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogicCoreTest {
    private static final double EPS = 1e-2;

    private static boolean evalCombinational(LogicGateType type, double vA, double vB) {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();

        ElectricalLoad srcALoad = new ElectricalLoad();
        srcALoad.setSerialResistance(0.01);
        VoltageSource srcA = new VoltageSource("srcA", srcALoad, null);
        srcA.setVoltage(vA);
        sim.addElectricalLoad(srcALoad);
        sim.addElectricalComponent(srcA);

        LogicGateCore gate = new LogicGateCore(type);
        gate.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcALoad, gate.getInputALoad()));

        if (type.isTwoInput() && gate.getInputBLoad() != null) {
            ElectricalLoad srcBLoad = new ElectricalLoad();
            srcBLoad.setSerialResistance(0.01);
            VoltageSource srcB = new VoltageSource("srcB", srcBLoad, null);
            srcB.setVoltage(vB);
            sim.addElectricalLoad(srcBLoad);
            sim.addElectricalComponent(srcB);
            sim.addElectricalComponent(new ElectricalConnection(srcBLoad, gate.getInputBLoad()));
        }

        for (int i = 0; i < 3; i++) {
            sim.step();
        }
        return gate.step(0.05);
    }

    @Test
    void combinationalTruthTablesMatchBooleanLogic() {
        assertTrue(evalCombinational(LogicGateType.NOT_GATE, 0.0, 0.0));
        assertFalse(evalCombinational(LogicGateType.NOT_GATE, 5.0, 0.0));

        assertFalse(evalCombinational(LogicGateType.AND_GATE, 0.0, 5.0));
        assertTrue(evalCombinational(LogicGateType.AND_GATE, 5.0, 5.0));

        assertTrue(evalCombinational(LogicGateType.NAND_GATE, 0.0, 5.0));
        assertFalse(evalCombinational(LogicGateType.NAND_GATE, 5.0, 5.0));

        assertFalse(evalCombinational(LogicGateType.OR_GATE, 0.0, 0.0));
        assertTrue(evalCombinational(LogicGateType.OR_GATE, 0.0, 5.0));

        assertTrue(evalCombinational(LogicGateType.NOR_GATE, 0.0, 0.0));
        assertFalse(evalCombinational(LogicGateType.NOR_GATE, 5.0, 0.0));

        assertTrue(evalCombinational(LogicGateType.XOR_GATE, 5.0, 0.0));
        assertFalse(evalCombinational(LogicGateType.XOR_GATE, 5.0, 5.0));

        assertFalse(evalCombinational(LogicGateType.XNOR_GATE, 5.0, 0.0));
        assertTrue(evalCombinational(LogicGateType.XNOR_GATE, 5.0, 5.0));
    }

    @Test
    void schmittTriggerEnforcesHysteresis() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        SignalTrimmerCore trimmer = new SignalTrimmerCore();
        LogicGateCore schmitt = new LogicGateCore(LogicGateType.SCHMITT_TRIGGER);
        trimmer.attachToSimulator(sim);
        schmitt.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(trimmer.getOutputLoad(), schmitt.getInputALoad()));

        trimmer.setTargetVoltage(2.6);
        sim.step();
        assertFalse(schmitt.step(0.05)); // below 3.0V stays OFF

        trimmer.setTargetVoltage(3.2);
        sim.step();
        assertTrue(schmitt.step(0.05)); // >= 3.0V turns ON

        trimmer.setTargetVoltage(2.3);
        sim.step();
        assertTrue(schmitt.step(0.05)); // above 2.0V stays ON

        trimmer.setTargetVoltage(1.8);
        sim.step();
        assertFalse(schmitt.step(0.05)); // <= 2.0V turns OFF
    }

    @Test
    void dFlipFlopLatchesOnlyOnRisingClockEdge() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        SignalTrimmerCore data = new SignalTrimmerCore();
        SignalTrimmerCore clk = new SignalTrimmerCore();
        LogicGateCore dff = new LogicGateCore(LogicGateType.D_FLIP_FLOP);
        data.attachToSimulator(sim);
        clk.attachToSimulator(sim);
        dff.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(data.getOutputLoad(), dff.getInputALoad()));
        sim.addElectricalComponent(new ElectricalConnection(clk.getOutputLoad(), dff.getInputBLoad()));

        data.setTargetVoltage(5.0);
        clk.setTargetVoltage(0.0);
        sim.step();
        assertFalse(dff.step(0.05)); // no rising edge yet

        clk.setTargetVoltage(5.0);
        sim.step();
        assertTrue(dff.step(0.05)); // latched 5V on rising edge

        data.setTargetVoltage(0.0);
        sim.step();
        assertTrue(dff.step(0.05)); // steady HIGH clock holds latched value

        clk.setTargetVoltage(0.0);
        sim.step();
        assertTrue(dff.step(0.05)); // falling edge holds latched value

        clk.setTargetVoltage(5.0);
        sim.step();
        assertFalse(dff.step(0.05)); // rising edge latches 0V
    }

    @Test
    void oscillatorTogglesWhenEnabledAndResetsWhenDisabled() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        SignalTrimmerCore enable = new SignalTrimmerCore();
        LogicGateCore osc = new LogicGateCore(LogicGateType.OSCILLATOR);
        enable.attachToSimulator(sim);
        osc.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(enable.getOutputLoad(), osc.getInputALoad()));

        enable.setTargetVoltage(5.0);
        sim.step();
        assertFalse(osc.step(0.25));
        assertTrue(osc.step(0.30)); // crossed 0.5s -> HIGH
        assertEquals(5.0, osc.getOutputVoltage(), EPS);
        assertFalse(osc.step(0.50)); // crossed next 0.5s -> LOW

        enable.setTargetVoltage(0.0);
        sim.step();
        assertFalse(osc.step(0.50));
        assertEquals(0.0, osc.getOutputVoltage(), EPS);
    }

    @Test
    void signalTrimmerClampsAndHandlesNonFiniteInputs() {
        SignalTrimmerCore trimmer = new SignalTrimmerCore();
        trimmer.setTargetVoltage(10.0);
        assertEquals(5.0, trimmer.getTargetVoltage(), EPS);
        trimmer.setTargetVoltage(-2.0);
        assertEquals(0.0, trimmer.getTargetVoltage(), EPS);
        trimmer.setTargetVoltage(Double.NaN);
        assertEquals(0.0, trimmer.getTargetVoltage(), EPS);
    }
}
