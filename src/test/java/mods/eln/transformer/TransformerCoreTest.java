package mods.eln.transformer;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class TransformerCoreTest {
    private static final double CALL_PERIOD = 0.05;
    private static final double ELECTRICAL_PERIOD = 0.05;
    private static final int OVERSAMPLING = 50;
    private static final double THERMAL_PERIOD = 0.0025;

    private static IDestructible countingDestructible(AtomicInteger counter) {
        return new IDestructible() {
            @Override
            public void destruct() {
                counter.incrementAndGet();
            }

            @Override
            public String describe() {
                return "TestTransformer";
            }
        };
    }

    private static Simulator createSimulator() {
        Simulator sim = new Simulator(CALL_PERIOD, ELECTRICAL_PERIOD, OVERSAMPLING, THERMAL_PERIOD);
        sim.init();
        return sim;
    }

    @Test
    void stepUp50VTo200VWithLoad() {
        Simulator sim = createSimulator();
        TransformerCore core = new TransformerCore(() -> 1.0);
        core.setRatioPreset(TransformerCore.RatioPreset.STEP_UP_1_4);
        core.attachToSimulator(sim);

        ElectricalLoad sourceLoad = new ElectricalLoad();
        sourceLoad.setSerialResistance(0.0125);
        VoltageSource source = new VoltageSource("src", sourceLoad, null);
        source.setVoltage(50.0);

        ElectricalLoad loadPin = new ElectricalLoad();
        loadPin.setSerialResistance(0.0125);
        Resistor loadResistor = new Resistor(loadPin, null).setResistance(100.0);

        ElectricalConnection primaryConn = new ElectricalConnection(sourceLoad, core.getPrimaryPortLoad());
        ElectricalConnection secondaryConn = new ElectricalConnection(core.getSecondaryPortLoad(), loadPin);

        sim.addElectricalLoad(sourceLoad);
        sim.addElectricalLoad(loadPin);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(loadResistor);
        sim.addElectricalComponent(primaryConn);
        sim.addElectricalComponent(secondaryConn);

        sim.step();

        assertEquals(50.0, core.getPrimaryVoltage(), 1.0);
        assertEquals(200.0, core.getSecondaryVoltage(), 3.0);
        assertEquals(2.0, Math.abs(core.getSecondaryCurrent()), 0.1);
        assertEquals(8.0, Math.abs(core.getPrimaryCurrent()), 0.3);
        assertFalse(core.isDestroyed());
    }

    @Test
    void stepDown200VTo50VWithLoad() {
        Simulator sim = createSimulator();
        TransformerCore core = new TransformerCore(() -> 1.0);
        core.setRatioPreset(TransformerCore.RatioPreset.STEP_DOWN_4_1);
        core.attachToSimulator(sim);

        ElectricalLoad sourceLoad = new ElectricalLoad();
        sourceLoad.setSerialResistance(0.0125);
        VoltageSource source = new VoltageSource("src", sourceLoad, null);
        source.setVoltage(200.0);

        ElectricalLoad loadPin = new ElectricalLoad();
        loadPin.setSerialResistance(0.0125);
        Resistor loadResistor = new Resistor(loadPin, null).setResistance(25.0);

        sim.addElectricalLoad(sourceLoad);
        sim.addElectricalLoad(loadPin);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(loadResistor);
        sim.addElectricalComponent(new ElectricalConnection(sourceLoad, core.getPrimaryPortLoad()));
        sim.addElectricalComponent(new ElectricalConnection(core.getSecondaryPortLoad(), loadPin));

        sim.step();

        assertEquals(200.0, core.getPrimaryVoltage(), 1.0);
        assertEquals(50.0, core.getSecondaryVoltage(), 1.0);
        assertEquals(2.0, Math.abs(core.getSecondaryCurrent()), 0.1);
        assertEquals(0.5, Math.abs(core.getPrimaryCurrent()), 0.05);
        assertFalse(core.isDestroyed());
    }

    @Test
    void stepUp1To16Produces800VFrom50V() {
        Simulator sim = createSimulator();
        TransformerCore core = new TransformerCore(() -> 1.0);
        core.setRatioPreset(TransformerCore.RatioPreset.STEP_UP_1_16);
        core.attachToSimulator(sim);

        ElectricalLoad sourceLoad = new ElectricalLoad();
        sourceLoad.setSerialResistance(0.0125);
        VoltageSource source = new VoltageSource("src", sourceLoad, null);
        source.setVoltage(50.0);

        ElectricalLoad loadPin = new ElectricalLoad();
        loadPin.setSerialResistance(0.0125);
        Resistor loadResistor = new Resistor(loadPin, null).setResistance(800.0);

        sim.addElectricalLoad(sourceLoad);
        sim.addElectricalLoad(loadPin);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(loadResistor);
        sim.addElectricalComponent(new ElectricalConnection(sourceLoad, core.getPrimaryPortLoad()));
        sim.addElectricalComponent(new ElectricalConnection(core.getSecondaryPortLoad(), loadPin));

        for (int i = 0; i < 10; i++) {
            sim.step();
        }

        assertEquals(800.0, core.getSecondaryVoltage(), 25.0);
        assertFalse(core.isDestroyed(), "800V secondary must be safe under default 800V rating");
    }

    @Test
    void runtimeRatioChangeUpdatesSecondaryVoltage() {
        Simulator sim = createSimulator();
        TransformerCore core = new TransformerCore(() -> 1.0);
        core.setRatioPreset(TransformerCore.RatioPreset.ISOLATION_1_1);
        core.attachToSimulator(sim);

        ElectricalLoad sourceLoad = new ElectricalLoad();
        sourceLoad.setSerialResistance(0.0125);
        VoltageSource source = new VoltageSource("src", sourceLoad, null);
        source.setVoltage(100.0);

        sim.addElectricalLoad(sourceLoad);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(new ElectricalConnection(sourceLoad, core.getPrimaryPortLoad()));

        sim.step();
        assertEquals(100.0, core.getSecondaryVoltage(), 1.0);

        core.setRatioPreset(TransformerCore.RatioPreset.STEP_UP_1_4);
        sim.step();
        assertEquals(400.0, core.getSecondaryVoltage(), 2.0);

        core.setRatioPreset(TransformerCore.RatioPreset.STEP_DOWN_2_1);
        sim.step();
        assertEquals(50.0, core.getSecondaryVoltage(), 1.0);
    }

    @Test
    void primaryOvervoltageTripsPrimaryWatchdogAndDestructs() {
        Simulator sim = createSimulator();
        TransformerCore core = new TransformerCore(() -> 1.0);
        AtomicInteger destructCount = new AtomicInteger();
        core.setDestructible(countingDestructible(destructCount));
        core.setRatioPreset(TransformerCore.RatioPreset.STEP_DOWN_16_1);
        core.attachToSimulator(sim);

        ElectricalLoad sourceLoad = new ElectricalLoad();
        sourceLoad.setSerialResistance(0.0125);
        VoltageSource source = new VoltageSource("src", sourceLoad, null);
        source.setVoltage(1500.0);

        sim.addElectricalLoad(sourceLoad);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(new ElectricalConnection(sourceLoad, core.getPrimaryPortLoad()));

        for (int i = 0; i < 40 && !core.isDestroyed(); i++) {
            sim.step();
        }

        assertTrue(core.isDestroyed());
        assertEquals(1, destructCount.get());
    }

    @Test
    void secondaryOvervoltageTripsSecondaryWatchdogAndDestructs() {
        Simulator sim = createSimulator();
        TransformerCore core = new TransformerCore(() -> 1.0);
        AtomicInteger destructCount = new AtomicInteger();
        core.setDestructible(countingDestructible(destructCount));
        core.setRatioPreset(TransformerCore.RatioPreset.STEP_UP_1_16);
        core.attachToSimulator(sim);

        ElectricalLoad sourceLoad = new ElectricalLoad();
        sourceLoad.setSerialResistance(0.0125);
        // 100V primary * 16 = 1600V secondary (> 1040V threshold), while primary 100V is safe
        VoltageSource source = new VoltageSource("src", sourceLoad, null);
        source.setVoltage(100.0);

        sim.addElectricalLoad(sourceLoad);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(new ElectricalConnection(sourceLoad, core.getPrimaryPortLoad()));

        for (int i = 0; i < 40 && !core.isDestroyed(); i++) {
            sim.step();
        }

        assertTrue(core.isDestroyed());
        assertEquals(1, destructCount.get());
    }

    @Test
    void sustainedOverloadHeatsWindingAndTripsThermalWatchdog() {
        Simulator sim = createSimulator();
        TransformerCore core = new TransformerCore(() -> 1.0);
        AtomicInteger destructCount = new AtomicInteger();
        core.setDestructible(countingDestructible(destructCount));
        core.setRatioPreset(TransformerCore.RatioPreset.ISOLATION_1_1);
        core.attachToSimulator(sim);

        ElectricalLoad sourceLoad = new ElectricalLoad();
        sourceLoad.setSerialResistance(0.0125);
        VoltageSource source = new VoltageSource("src", sourceLoad, null);
        source.setVoltage(100.0);

        // Heavy overload: ~100A through 0.05 ohm windings -> ~500W each -> ~1000W total heating
        ElectricalLoad loadPin = new ElectricalLoad();
        loadPin.setSerialResistance(0.0125);
        Resistor shortLoad = new Resistor(loadPin, null).setResistance(1.0);

        sim.addElectricalLoad(sourceLoad);
        sim.addElectricalLoad(loadPin);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(shortLoad);
        sim.addElectricalComponent(new ElectricalConnection(sourceLoad, core.getPrimaryPortLoad()));
        sim.addElectricalComponent(new ElectricalConnection(core.getSecondaryPortLoad(), loadPin));

        double initialTemp = core.getTemperatureCelsius();
        assertEquals(PhysicalConstant.ambientTemperatureCelsius, initialTemp, 1e-6);

        for (int i = 0; i < 400 && !core.isDestroyed(); i++) {
            sim.step();
        }

        assertTrue(core.getTemperatureCelsius() > initialTemp + 130.0);
        assertTrue(core.isDestroyed());
        assertEquals(1, destructCount.get());
    }

    @Test
    void stateSerializationAndDetachCleanup() {
        Simulator sim = createSimulator();
        TransformerCore core = new TransformerCore(() -> 1.0);
        core.setRatioPreset(TransformerCore.RatioPreset.STEP_UP_1_2);
        core.restoreRelativeTemperatureCelsius(42.5);
        core.attachToSimulator(sim);

        assertTrue(core.isAttached());
        assertEquals(2.0, core.getRatio(), 1e-9);
        assertEquals(42.5, core.getRelativeTemperatureCelsius(), 1e-9);
        assertEquals(PhysicalConstant.ambientTemperatureCelsius + 42.5, core.getTemperatureCelsius(), 1e-9);

        core.detachFromSimulator(sim);
        assertFalse(core.isAttached());
        assertFalse(sim.isRegistered(core.getPrimaryPortLoad()));
        assertFalse(sim.isRegistered(core.getSecondaryPortLoad()));
    }
}
