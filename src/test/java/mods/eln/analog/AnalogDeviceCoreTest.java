package mods.eln.analog;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnalogDeviceCoreTest {
    @Test
    void opAmpAndSummingClampToSignalRange() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        ElectricalLoad a = new ElectricalLoad();
        ElectricalLoad b = new ElectricalLoad();
        a.setSerialResistance(0.01);
        b.setSerialResistance(0.01);
        VoltageSource sA = new VoltageSource("a", a, null);
        VoltageSource sB = new VoltageSource("b", b, null);
        sA.setVoltage(3.5);
        sB.setVoltage(2.0);
        sim.addElectricalLoad(a);
        sim.addElectricalLoad(b);
        sim.addElectricalComponent(sA);
        sim.addElectricalComponent(sB);

        AnalogDeviceCore op = new AnalogDeviceCore(AnalogDeviceType.OP_AMP);
        op.setGain(2.0);
        op.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(a, op.getInputALoad()));
        sim.addElectricalComponent(new ElectricalConnection(b, op.getInputBLoad()));
        for (int i = 0; i < 3; i++) sim.step();
        assertEquals(3.0, op.step(0.05), 0.1);

        AnalogDeviceCore sum = new AnalogDeviceCore(AnalogDeviceType.SUMMING_AMP);
        sum.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(a, sum.getInputALoad()));
        sim.addElectricalComponent(new ElectricalConnection(b, sum.getInputBLoad()));
        for (int i = 0; i < 3; i++) sim.step();
        assertEquals(5.0, sum.step(0.05), 0.05);
    }

    @Test
    void buttonAndToggleProduceExpectedVoltages() {
        AnalogDeviceCore btn = new AnalogDeviceCore(AnalogDeviceType.SIGNAL_BUTTON);
        assertEquals(0.0, btn.step(0.05), 1e-6);
        btn.pressButton();
        assertEquals(5.0, btn.step(0.05), 1e-6);
        assertEquals(0.0, btn.step(2.0), 1e-6);

        AnalogDeviceCore tog = new AnalogDeviceCore(AnalogDeviceType.SIGNAL_TOGGLE);
        assertEquals(0.0, tog.step(0.05), 1e-6);
        tog.pressButton();
        assertEquals(5.0, tog.step(0.05), 1e-6);
        tog.pressButton();
        assertEquals(0.0, tog.step(0.05), 1e-6);
    }

    @Test
    void pidProducesPositiveOutputWhenBelowSetpoint() {
        AnalogDeviceCore pid = new AnalogDeviceCore(AnalogDeviceType.PID_CONTROLLER);
        pid.setSetpointV(3.0);
        double out = pid.step(0.05);
        assertTrue(out > 0.0 && out <= 5.0);
    }
}
