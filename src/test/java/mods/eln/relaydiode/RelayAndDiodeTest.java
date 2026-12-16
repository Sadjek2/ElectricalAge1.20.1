package mods.eln.relaydiode;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.ResistorSwitch;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class RelayAndDiodeTest {

    private static final double DT = 0.05;

    private static mods.eln.sim.destruct.IDestructible destructible(Runnable action) {
        return new mods.eln.sim.destruct.IDestructible() {
            @Override
            public void destruct() {
                action.run();
            }

            @Override
            public String describe() {
                return "TestDestructible";
            }
        };
    }

    @Test
    void diodeConductsForwardAndBlocksReverse() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        DiodeCore diode = new DiodeCore(DiodeTier.DIODE_10A);
        diode.attachToSimulator(sim, destructible(() -> {}));

        ElectricalLoad srcNode = new ElectricalLoad();
        srcNode.setSerialResistance(0.0);
        ElectricalLoad loadNode = new ElectricalLoad();
        loadNode.setSerialResistance(0.0);
        sim.addElectricalLoad(srcNode);
        sim.addElectricalLoad(loadNode);

        VoltageSource source = new VoltageSource("src", srcNode, null).setVoltage(50.0);
        Resistor load = new Resistor(loadNode, null).setResistance(10.0);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(load);
        sim.addElectricalComponent(new ElectricalConnection(srcNode, diode.getAnodeLoad()));
        sim.addElectricalComponent(new ElectricalConnection(diode.getCathodeLoad(), loadNode));

        // Tick 1: DiodeProcess sees forward voltage and closes switch for subsequent ticks
        for (int i = 0; i < 4; i++) {
            sim.step();
            diode.postSimulatorStep(DT);
        }

        assertTrue(diode.isConducting(), "Forward-biased diode should conduct");
        assertTrue(diode.getCathodeVoltage() > 45.0, "Cathode should be near source voltage");
        assertTrue(load.getCurrent() > 4.5, "Load current should flow in forward bias");

        // Reverse bias: -50V on anode
        source.setVoltage(-50.0);
        for (int i = 0; i < 4; i++) {
            sim.step();
            diode.postSimulatorStep(DT);
        }

        assertFalse(diode.isConducting(), "Reverse-biased diode should block");
        assertEquals(0.0, diode.getCathodeVoltage(), 1e-3, "Cathode voltage should drop to 0 in reverse bias");
        assertEquals(0.0, load.getCurrent(), 1e-3, "No reverse current should flow");
    }

    @Test
    void diodeHeatsAndTriggersThermalWatchdog() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        AtomicBoolean destroyed = new AtomicBoolean(false);
        DiodeCore diode = new DiodeCore(DiodeTier.DIODE_10A);
        diode.attachToSimulator(sim, destructible(() -> destroyed.set(true)));

        ElectricalLoad srcNode = new ElectricalLoad();
        srcNode.setSerialResistance(0.0);
        ElectricalLoad loadNode = new ElectricalLoad();
        loadNode.setSerialResistance(0.0);
        sim.addElectricalLoad(srcNode);
        sim.addElectricalLoad(loadNode);

        VoltageSource source = new VoltageSource("src", srcNode, null).setVoltage(50.0);
        // Heavy overload: ~80A through 0.1 Ohm diode -> ~640W dissipation
        Resistor load = new Resistor(loadNode, null).setResistance(0.5);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(load);
        sim.addElectricalComponent(new ElectricalConnection(srcNode, diode.getAnodeLoad()));
        sim.addElectricalComponent(new ElectricalConnection(diode.getCathodeLoad(), loadNode));

        double initialTemp = diode.getTemperatureC();
        assertEquals(PhysicalConstant.ambientTemperatureCelsius, initialTemp, 1e-6);

        for (int i = 0; i < 1000 && !destroyed.get(); i++) {
            sim.step();
            diode.postSimulatorStep(DT);
        }

        assertTrue(diode.getTemperatureC() > 150.0, "Diode temperature should exceed 150C limit");
        assertTrue(destroyed.get(), "ThermalWatchdog should trigger destruction on overheat");
    }

    @Test
    void relayGateHysteresisSwitchesWithDefaultOutputNoAndNc() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        ElectricalRelayCore relay = new ElectricalRelayCore(ElectricalRelayTier.LV_50V);
        relay.attachToSimulator(sim, destructible(() -> {}));

        ElectricalLoad powerSrcNode = new ElectricalLoad();
        powerSrcNode.setSerialResistance(0.0);
        ElectricalLoad loadNode = new ElectricalLoad();
        loadNode.setSerialResistance(0.0);
        ElectricalLoad gateSrcNode = new ElectricalLoad();
        gateSrcNode.setSerialResistance(0.0);

        sim.addElectricalLoad(powerSrcNode);
        sim.addElectricalLoad(loadNode);
        sim.addElectricalLoad(gateSrcNode);

        VoltageSource powerSrc = new VoltageSource("power", powerSrcNode, null).setVoltage(50.0);
        Resistor load = new Resistor(loadNode, null).setResistance(10.0);
        VoltageSource gateSrc = new VoltageSource("gate", gateSrcNode, null).setVoltage(0.0);

        sim.addElectricalComponent(powerSrc);
        sim.addElectricalComponent(load);
        sim.addElectricalComponent(gateSrc);
        sim.addElectricalComponent(new ElectricalConnection(powerSrcNode, relay.getALoad()));
        sim.addElectricalComponent(new ElectricalConnection(relay.getBLoad(), loadNode));
        sim.addElectricalComponent(new ElectricalConnection(gateSrcNode, relay.getGateLoad()));

        // NO mode (defaultOutput = false): 0V -> open
        sim.step();
        relay.postSimulatorStep(DT);
        assertFalse(relay.isSwitchState());
        assertEquals(0.0, load.getCurrent(), 1e-3);

        // 2.5V is inside Schmitt trigger hysteresis band (1.5V..3.5V) -> stays open
        gateSrc.setVoltage(2.5);
        sim.step();
        relay.postSimulatorStep(DT);
        assertFalse(relay.isSwitchState());

        // 4.0V > 3.5V -> closes
        gateSrc.setVoltage(4.0);
        sim.step();
        relay.postSimulatorStep(DT);
        assertTrue(relay.isSwitchState());
        sim.step();
        relay.postSimulatorStep(DT);
        assertTrue(load.getCurrent() > 4.5, "Closed relay should pass current to load");

        // 2.5V > 1.5V -> stays closed due to hysteresis
        gateSrc.setVoltage(2.5);
        sim.step();
        relay.postSimulatorStep(DT);
        assertTrue(relay.isSwitchState());

        // 1.0V < 1.5V -> opens
        gateSrc.setVoltage(1.0);
        sim.step();
        relay.postSimulatorStep(DT);
        assertFalse(relay.isSwitchState());

        // NC mode (defaultOutput = true): 1.0V (gate LOW) -> closed; 4.0V (gate HIGH) -> open
        relay.toggleDefaultOutput();
        assertTrue(relay.isDefaultOutput());
        assertTrue(relay.isSwitchState());

        gateSrc.setVoltage(4.0);
        sim.step();
        relay.postSimulatorStep(DT);
        assertFalse(relay.isSwitchState());
    }

    @Test
    void relayVoltageWatchdogsProtectBothTerminals() {
        // Test A-side overvoltage while relay is open
        Simulator simA = new Simulator(DT, DT, 1, DT);
        simA.init();
        AtomicBoolean destroyedA = new AtomicBoolean(false);
        ElectricalRelayCore relayA = new ElectricalRelayCore(ElectricalRelayTier.LV_50V);
        relayA.attachToSimulator(simA, destructible(() -> destroyedA.set(true)));

        ElectricalLoad srcA = new ElectricalLoad();
        srcA.setSerialResistance(0.0);
        simA.addElectricalLoad(srcA);
        simA.addElectricalComponent(new VoltageSource("hvA", srcA, null).setVoltage(85.0));
        simA.addElectricalComponent(new ElectricalConnection(srcA, relayA.getALoad()));

        for (int i = 0; i < 400 && !destroyedA.get(); i++) {
            simA.step();
            relayA.postSimulatorStep(DT);
        }
        assertTrue(destroyedA.get(), "VoltageWatchdogA should trigger on A-terminal overvoltage");

        // Test B-side overvoltage while A-side is 0V and relay is open
        Simulator simB = new Simulator(DT, DT, 1, DT);
        simB.init();
        AtomicBoolean destroyedB = new AtomicBoolean(false);
        ElectricalRelayCore relayB = new ElectricalRelayCore(ElectricalRelayTier.LV_50V);
        relayB.attachToSimulator(simB, destructible(() -> destroyedB.set(true)));

        ElectricalLoad srcB = new ElectricalLoad();
        srcB.setSerialResistance(0.0);
        simB.addElectricalLoad(srcB);
        simB.addElectricalComponent(new VoltageSource("hvB", srcB, null).setVoltage(85.0));
        simB.addElectricalComponent(new ElectricalConnection(srcB, relayB.getBLoad()));

        for (int i = 0; i < 400 && !destroyedB.get(); i++) {
            simB.step();
            relayB.postSimulatorStep(DT);
        }
        assertTrue(destroyedB.get(), "VoltageWatchdogB should trigger on B-terminal overvoltage");
    }

    @Test
    void diodeHeatThermalLoadSkipsPowerOnResistanceChange() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        ElectricalLoad a = new ElectricalLoad();
        ElectricalLoad b = new ElectricalLoad();
        a.setSerialResistance(0.0);
        b.setSerialResistance(0.0);
        sim.addElectricalLoad(a);
        sim.addElectricalLoad(b);

        VoltageSource src = new VoltageSource("src", a, null).setVoltage(10.0);
        ResistorSwitch sw = new ResistorSwitch("sw", a, b);
        sw.setResistance(1.0);
        sw.setState(false); // initially high impedance
        Resistor load = new Resistor(b, null).setResistance(1.0);
        sim.addElectricalComponent(src);
        sim.addElectricalComponent(sw);
        sim.addElectricalComponent(load);

        ThermalLoad thermal = new ThermalLoad(0.0, 10.0, 100.0, 5.0);
        thermal.setAsSlow();
        sim.addThermalLoad(thermal);

        DiodeHeatThermalLoad heater = new DiodeHeatThermalLoad(sw, thermal);

        // Step once with high impedance (only 1e-7 W leakage through 1e9 Ohm)
        sim.step();
        heater.process(DT);
        assertEquals(0.0, thermal.PcTemp, 1e-5);

        // Switch state to conducting: resistance changes, so the first heater.process() must skip power transfer
        sw.setState(true);
        sim.step();
        assertTrue(sw.getPower() > 1.0);
        heater.process(DT);
        assertEquals(0.0, thermal.PcTemp, 1e-9, "Switching tick must skip power transfer to avoid thermal spike");

        // Next tick with unchanged resistance transfers power normally
        sim.step();
        heater.process(DT);
        assertTrue(thermal.PcTemp > 1.0, "Steady resistance tick should transfer Joule heating power");
    }

    @Test
    void diodeRectifiesAlternatingSignal() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        DiodeCore diode = new DiodeCore(DiodeTier.DIODE_10A);
        diode.attachToSimulator(sim, destructible(() -> {}));

        ElectricalLoad srcNode = new ElectricalLoad();
        srcNode.setSerialResistance(0.0);
        ElectricalLoad loadNode = new ElectricalLoad();
        loadNode.setSerialResistance(0.0);
        sim.addElectricalLoad(srcNode);
        sim.addElectricalLoad(loadNode);

        VoltageSource acSource = new VoltageSource("ac", srcNode, null).setVoltage(20.0);
        Resistor load = new Resistor(loadNode, null).setResistance(10.0);
        sim.addElectricalComponent(acSource);
        sim.addElectricalComponent(load);
        sim.addElectricalComponent(new ElectricalConnection(srcNode, diode.getAnodeLoad()));
        sim.addElectricalComponent(new ElectricalConnection(diode.getCathodeLoad(), loadNode));

        // Positive half-cycle (+20V)
        for (int i = 0; i < 4; i++) {
            sim.step();
            diode.postSimulatorStep(DT);
        }
        assertTrue(diode.getCathodeVoltage() > 18.0, "Positive half-cycle should pass to cathode");

        // Negative half-cycle (-20V)
        acSource.setVoltage(-20.0);
        for (int i = 0; i < 4; i++) {
            sim.step();
            diode.postSimulatorStep(DT);
        }
        assertEquals(0.0, diode.getCathodeVoltage(), 1e-3, "Negative half-cycle should be blocked");

        // Second positive half-cycle (+20V)
        acSource.setVoltage(20.0);
        for (int i = 0; i < 4; i++) {
            sim.step();
            diode.postSimulatorStep(DT);
        }
        assertTrue(diode.getCathodeVoltage() > 18.0, "Second positive half-cycle should conduct again");
    }

    @Test
    void floatingPortsProduceNoNaN() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        DiodeCore diode = new DiodeCore(DiodeTier.DIODE_10A);
        diode.attachToSimulator(sim, destructible(() -> {}));

        ElectricalRelayCore relay = new ElectricalRelayCore(ElectricalRelayTier.LV_50V);
        relay.attachToSimulator(sim, destructible(() -> {}));

        for (int i = 0; i < 10; i++) {
            sim.step();
            diode.postSimulatorStep(DT);
            relay.postSimulatorStep(DT);
        }

        assertTrue(Double.isFinite(diode.getAnodeVoltage()));
        assertTrue(Double.isFinite(diode.getCathodeVoltage()));
        assertTrue(Double.isFinite(diode.getCurrent()));
        assertTrue(Double.isFinite(diode.getTemperatureC()));

        assertTrue(Double.isFinite(relay.getAVoltage()));
        assertTrue(Double.isFinite(relay.getBVoltage()));
        assertTrue(Double.isFinite(relay.getGateVoltage()));
        assertTrue(Double.isFinite(relay.getCurrent()));
    }

    @Test
    void stateRoundTripAcrossSimulatorReattach() {
        Simulator sim1 = new Simulator(DT, DT, 1, DT);
        sim1.init();

        DiodeCore diode = new DiodeCore(DiodeTier.DIODE_25A);
        diode.attachToSimulator(sim1, destructible(() -> {}));
        diode.setTemperatureC(75.5);
        diode.setConducting(true);

        ElectricalRelayCore relay = new ElectricalRelayCore(ElectricalRelayTier.LV_50V);
        relay.attachToSimulator(sim1, destructible(() -> {}));
        relay.loadState(true, true, false); // NC mode, gate low -> closed

        // Detach and reattach to a fresh Simulator (simulating chunk unload / reload)
        diode.detachFromSimulator(sim1);
        relay.detachFromSimulator(sim1);

        Simulator sim2 = new Simulator(DT, DT, 1, DT);
        sim2.init();
        diode.attachToSimulator(sim2, destructible(() -> {}));
        relay.attachToSimulator(sim2, destructible(() -> {}));

        assertEquals(75.5, diode.getTemperatureC(), 1e-6);
        assertEquals(55.5, diode.getThermalLoad().getTemperature(), 1e-6);
        assertTrue(diode.isConducting());
        assertTrue(diode.getResistorSwitch().getState());

        assertTrue(relay.isDefaultOutput());
        assertFalse(relay.isGateState());
        assertTrue(relay.isSwitchState());
        assertEquals(ElectricalRelayTier.LV_50V.seriesResistance, relay.getSwitchResistor().getResistance(), 1e-9);
    }

    @Test
    void signalRelayVoltageWatchdogTriggersAboveSixPointFiveVolts() {
        // 5.0V nominal: should remain intact indefinitely
        Simulator simOk = new Simulator(DT, DT, 1, DT);
        simOk.init();
        AtomicBoolean destroyedOk = new AtomicBoolean(false);
        ElectricalRelayCore relayOk = new ElectricalRelayCore(ElectricalRelayTier.SIGNAL);
        relayOk.attachToSimulator(simOk, destructible(() -> destroyedOk.set(true)));

        ElectricalLoad srcOk = new ElectricalLoad();
        srcOk.setSerialResistance(0.0);
        simOk.addElectricalLoad(srcOk);
        simOk.addElectricalComponent(new VoltageSource("ok5v", srcOk, null).setVoltage(5.0));
        simOk.addElectricalComponent(new ElectricalConnection(srcOk, relayOk.getALoad()));

        for (int i = 0; i < 200; i++) {
            simOk.step();
            relayOk.postSimulatorStep(DT);
        }
        assertFalse(destroyedOk.get(), "Signal relay at 5V nominal must not trigger VoltageWatchdog");

        // > 6.5V (e.g. 12V): must trigger VoltageWatchdog
        Simulator simOver = new Simulator(DT, DT, 1, DT);
        simOver.init();
        AtomicBoolean destroyedOver = new AtomicBoolean(false);
        ElectricalRelayCore relayOver = new ElectricalRelayCore(ElectricalRelayTier.SIGNAL);
        relayOver.attachToSimulator(simOver, destructible(() -> destroyedOver.set(true)));

        ElectricalLoad srcOver = new ElectricalLoad();
        srcOver.setSerialResistance(0.0);
        simOver.addElectricalLoad(srcOver);
        simOver.addElectricalComponent(new VoltageSource("ov12v", srcOver, null).setVoltage(12.0));
        simOver.addElectricalComponent(new ElectricalConnection(srcOver, relayOver.getALoad()));

        for (int i = 0; i < 200 && !destroyedOver.get(); i++) {
            simOver.step();
            relayOver.postSimulatorStep(DT);
        }
        assertTrue(destroyedOver.get(), "Signal relay above 6.5V must trigger VoltageWatchdog");
    }
}
