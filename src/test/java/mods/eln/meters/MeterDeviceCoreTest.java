package mods.eln.meters;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeterDeviceCoreTest {
    @Test
    void dataLoggerComputesMinAvgMax() {
        MeterDeviceCore logger = new MeterDeviceCore(MeterDeviceType.DATA_LOGGER);
        logger.recordSample(10.0);
        logger.recordSample(20.0);
        logger.recordSample(30.0);
        assertEquals(3, logger.getSampleCount());
        assertEquals(10.0, logger.getMinSample(), 1e-6);
        assertEquals(20.0, logger.getAvgSample(), 1e-6);
        assertEquals(30.0, logger.getMaxSample(), 1e-6);
        logger.clearSamples();
        assertEquals(0, logger.getSampleCount());
    }

    @Test
    void alarmTriggersAboveThreshold() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        MeterDeviceCore alarm = new MeterDeviceCore(MeterDeviceType.ALARM);
        alarm.setAlarmThresholdV(2.5);
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.01);
        VoltageSource src = new VoltageSource("src", srcLoad, null);
        src.setVoltage(0.0);
        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);
        alarm.attachToSimulator(sim);
        sim.addElectricalComponent(new mods.eln.sim.ElectricalConnection(srcLoad, alarm.getPortLoad()));

        src.setVoltage(1.0);
        for (int i = 0; i < 5; i++) sim.step();
        assertFalse(alarm.isAlarmActive());

        src.setVoltage(5.0);
        for (int i = 0; i < 5; i++) sim.step();
        assertTrue(alarm.isAlarmActive());
    }

    @Test
    void digitalDisplayScalesVoltage() {
        MeterDeviceCore disp = new MeterDeviceCore(MeterDeviceType.DIGITAL_DISPLAY);
        assertEquals(1.0, disp.getDisplayScale(), 1e-6);
        disp.cycleDisplayScale();
        assertEquals(10.0, disp.getDisplayScale(), 1e-6);
        disp.cycleDisplayScale();
        assertEquals(100.0, disp.getDisplayScale(), 1e-6);
        disp.cycleDisplayScale();
        assertEquals(1.0, disp.getDisplayScale(), 1e-6);
    }
}
