package mods.eln.redstoneio;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class RedstoneIoTest {

    private static final double DT = 0.05;

    @Test
    void redstoneVoltageConversionRoundTrip() {
        for (int level = 0; level <= 15; level++) {
            double voltage = RedstoneIoConstants.redstoneToVoltage(level);
            assertEquals((level / 15.0) * 5.0, voltage, 1e-9);
            assertEquals(level, RedstoneIoConstants.voltageToRedstone(voltage));
        }
        assertEquals(0.0, RedstoneIoConstants.redstoneToVoltage(-5), 1e-9);
        assertEquals(5.0, RedstoneIoConstants.redstoneToVoltage(20), 1e-9);
        assertEquals(0, RedstoneIoConstants.voltageToRedstone(-1.0));
        assertEquals(15, RedstoneIoConstants.voltageToRedstone(10.0));
        assertEquals(0, RedstoneIoConstants.voltageToRedstone(Double.NaN));
        assertEquals(0, RedstoneIoConstants.voltageToRedstone(Double.POSITIVE_INFINITY));
    }

    @Test
    void inputDrivesOutputAcrossSimulator() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        ElectricalRedstoneInputCore input = new ElectricalRedstoneInputCore();
        ElectricalRedstoneOutputCore output = new ElectricalRedstoneOutputCore();
        input.attachToSimulator(sim);
        output.attachToSimulator(sim);

        sim.addElectricalComponent(new ElectricalConnection(input.getOutputLoad(), output.getInputLoad()));

        int[] testLevels = {15, 8, 1, 0};
        for (int level : testLevels) {
            input.setRedstoneLevel(level);
            // Advance at least 0.25s (5 ticks) so output's 0.2s rate-limiter allows update
            for (int i = 0; i < 6; i++) {
                input.preSimulatorStep(DT);
                sim.step();
                input.postSimulatorStep(DT);
                output.postSimulatorStep(DT);
            }
            assertEquals(RedstoneIoConstants.redstoneToVoltage(level), output.getInputVoltage(), 1e-4);
            assertEquals(level, output.getRedstoneLevel());
        }

        sim.stop();
    }

    @Test
    void openOutputHasPullDownWithoutNaN() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        ElectricalRedstoneOutputCore output = new ElectricalRedstoneOutputCore();
        output.attachToSimulator(sim);

        for (int i = 0; i < 10; i++) {
            sim.step();
            output.postSimulatorStep(DT);
            assertTrue(Double.isFinite(output.getInputVoltage()));
            assertTrue(Double.isFinite(output.getCurrent()));
        }
        assertEquals(0.0, output.getInputVoltage(), 1e-6);
        assertEquals(0, output.getRedstoneLevel());

        sim.stop();
    }

    @Test
    void outputRateLimitingPreventsRapidChanges() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        ElectricalRedstoneInputCore input = new ElectricalRedstoneInputCore();
        ElectricalRedstoneOutputCore output = new ElectricalRedstoneOutputCore();
        AtomicInteger changes = new AtomicInteger(0);
        output.setOnRedstoneChanged(changes::incrementAndGet);

        input.attachToSimulator(sim);
        output.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(input.getOutputLoad(), output.getInputLoad()));

        input.setRedstoneLevel(15);
        input.preSimulatorStep(DT);
        sim.step();
        output.postSimulatorStep(DT);
        assertEquals(15, output.getRedstoneLevel());
        assertEquals(1, changes.get());

        // Immediately drop input to 0; within 0.2s sleep window output must hold 15
        input.setRedstoneLevel(0);
        input.preSimulatorStep(DT);
        sim.step();
        output.postSimulatorStep(DT);
        assertEquals(15, output.getRedstoneLevel());
        assertEquals(1, changes.get());

        // Advance past 0.2s cooldown
        for (int i = 0; i < 5; i++) {
            input.preSimulatorStep(DT);
            sim.step();
            output.postSimulatorStep(DT);
        }
        assertEquals(0, output.getRedstoneLevel());
        assertEquals(2, changes.get());

        sim.stop();
    }

    @Test
    void statePersistenceAndDetachCleanup() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        ElectricalRedstoneInputCore input = new ElectricalRedstoneInputCore();
        ElectricalRedstoneOutputCore output = new ElectricalRedstoneOutputCore();

        input.loadState(12, 4.0);
        output.loadState(12, 4.0);
        assertEquals(12, input.getRedstoneLevel());
        assertEquals(4.0, input.getOutputVoltage(), 1e-9);
        assertEquals(12, output.getRedstoneLevel());
        assertEquals(4.0, output.getInputVoltage(), 1e-9);

        input.attachToSimulator(sim);
        output.attachToSimulator(sim);
        assertTrue(sim.isRegistered(input.getOutputLoad()));
        assertTrue(sim.isRegistered(output.getInputLoad()));

        input.detachFromSimulator(sim);
        output.detachFromSimulator(sim);
        assertNull(input.getOutputLoad());
        assertNull(output.getInputLoad());

        sim.stop();
    }

    @Test
    void inputThroughSignalCableDrivesOutputForAll16Levels() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        ElectricalRedstoneInputCore input = new ElectricalRedstoneInputCore();
        ElectricalRedstoneOutputCore output = new ElectricalRedstoneOutputCore();
        ElectricalLoad signalCable = new ElectricalLoad();
        signalCable.setSerialResistance(RedstoneIoConstants.SIGNAL_SERIES_RESISTANCE);

        input.attachToSimulator(sim);
        sim.addElectricalLoad(signalCable);
        output.attachToSimulator(sim);

        sim.addElectricalComponent(new ElectricalConnection(input.getOutputLoad(), signalCable));
        sim.addElectricalComponent(new ElectricalConnection(signalCable, output.getInputLoad()));

        for (int level = 15; level >= 0; level--) {
            input.setRedstoneLevel(level);
            // Advance 0.3s (6 ticks) so output's 0.2s rate-limiter clears between every level step
            for (int i = 0; i < 6; i++) {
                input.preSimulatorStep(DT);
                sim.step();
                input.postSimulatorStep(DT);
                output.postSimulatorStep(DT);
            }
            assertEquals(RedstoneIoConstants.redstoneToVoltage(level), signalCable.getVoltage(), 1e-4);
            assertEquals(level, output.getRedstoneLevel(), "Mismatch for level " + level);
        }

        sim.stop();
    }

    @Test
    void loadStateDoesNotTriggerFalseCallbacks() {
        ElectricalRedstoneInputCore input = new ElectricalRedstoneInputCore();
        ElectricalRedstoneOutputCore output = new ElectricalRedstoneOutputCore();

        AtomicInteger inputCallbacks = new AtomicInteger(0);
        AtomicInteger outputCallbacks = new AtomicInteger(0);
        input.setOnSignalChanged(inputCallbacks::incrementAndGet);
        output.setOnRedstoneChanged(outputCallbacks::incrementAndGet);

        input.loadState(9, 3.0);
        output.loadState(9, 3.0);

        assertEquals(0, inputCallbacks.get());
        assertEquals(0, outputCallbacks.get());
        assertEquals(9, input.getRedstoneLevel());
        assertEquals(9, output.getRedstoneLevel());
    }
}
