package mods.eln.passives;

import mods.eln.cable.SpecialCableCore;
import mods.eln.cable.SpecialCableTier;
import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PassivesAndCablesTest {
    private static final double EPS = 1e-2;

    @Test
    void groundCableBondsNodeToGroundAndCurrentCableTripsOnOvercurrent() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();

        SpecialCableCore ground = new SpecialCableCore(SpecialCableTier.GROUND, () -> 1.0);
        ground.attachToSimulator(sim);

        SpecialCableCore currentCable = new SpecialCableCore(SpecialCableTier.CURRENT_LOW, () -> 1.0);
        currentCable.attachToSimulator(sim);

        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.01);
        VoltageSource src = new VoltageSource("src", srcLoad, null);
        src.setVoltage(40.0); // < 50V, but shorted to ground -> huge current > 10A
        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);

        sim.addElectricalComponent(new ElectricalConnection(srcLoad, currentCable.getElectricalLoad()));
        sim.addElectricalComponent(new ElectricalConnection(currentCable.getElectricalLoad(), ground.getElectricalLoad()));

        for (int i = 0; i < 35; i++) {
            sim.step();
        }
        assertTrue(currentCable.isDestroyed(), "10A current cable should trip/destroy under sustained overcurrent");
    }

    @Test
    void rheostatAndThermistorModulateResistance() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();

        PassiveDeviceCore rheostat = new PassiveDeviceCore(PassiveDeviceType.RHEOSTAT, () -> 1.0);
        PassiveDeviceCore ctrlSrc = new PassiveDeviceCore(PassiveDeviceType.CREATIVE_VOLTAGE_SOURCE);
        ctrlSrc.setParam(5.0);
        rheostat.attachToSimulator(sim);
        ctrlSrc.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(ctrlSrc.getPrimaryLoad(), rheostat.getControlLoad()));

        for (int i = 0; i < 3; i++) {
            sim.step();
        }
        rheostat.step();
        assertEquals(500.0, rheostat.getParam(), 2.0);

        PassiveDeviceCore thermistor = new PassiveDeviceCore(PassiveDeviceType.THERMISTOR, () -> 1.0);
        thermistor.attachToSimulator(sim);
        thermistor.getThermalLoad().temperatureCelsius = 100.0;
        thermistor.step();
        assertEquals(200.0, thermistor.getParam(), 1.0);
    }

    @Test
    void relayAndCurrentRelayAndInductorOperateInMna() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();

        PassiveDeviceCore vSrc = new PassiveDeviceCore(PassiveDeviceType.CREATIVE_VOLTAGE_SOURCE);
        vSrc.setParam(200.0);
        PassiveDeviceCore relay = new PassiveDeviceCore(PassiveDeviceType.RELAY_MV, () -> 1.0);
        PassiveDeviceCore inductor = new PassiveDeviceCore(PassiveDeviceType.POWER_INDUCTOR, () -> 1.0);
        PassiveDeviceCore currentRelay = new PassiveDeviceCore(PassiveDeviceType.CURRENT_RELAY, () -> 1.0);
        currentRelay.setParam(5.0);

        ElectricalLoad loadTerminal = new ElectricalLoad();
        loadTerminal.setSerialResistance(0.01);
        Resistor rLoad = new Resistor(loadTerminal, null);
        rLoad.setResistance(20.0); // 200V / 20 Ohm = 10 A >= 5 A threshold
        sim.addElectricalLoad(loadTerminal);
        sim.addElectricalComponent(rLoad);

        vSrc.attachToSimulator(sim);
        relay.attachToSimulator(sim);
        inductor.attachToSimulator(sim);
        currentRelay.attachToSimulator(sim);

        sim.addElectricalComponent(new ElectricalConnection(vSrc.getPrimaryLoad(), relay.getPrimaryLoad()));
        sim.addElectricalComponent(new ElectricalConnection(relay.getSecondaryLoad(), inductor.getPrimaryLoad()));
        sim.addElectricalComponent(new ElectricalConnection(inductor.getSecondaryLoad(), currentRelay.getPrimaryLoad()));
        sim.addElectricalComponent(new ElectricalConnection(currentRelay.getSecondaryLoad(), loadTerminal));

        // Relay open -> currentRelay not tripped
        for (int i = 0; i < 5; i++) {
            sim.step();
            relay.step();
            currentRelay.step();
        }
        assertFalse(relay.isStateActive());
        assertFalse(currentRelay.isStateActive());

        // Drive relay control >= 2.5V -> closes circuit -> current >= 5A -> currentRelay outputs 5V
        PassiveDeviceCore sigSrc = new PassiveDeviceCore(PassiveDeviceType.CREATIVE_VOLTAGE_SOURCE);
        sigSrc.setParam(5.0);
        sigSrc.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(sigSrc.getPrimaryLoad(), relay.getControlLoad()));

        for (int i = 0; i < 10; i++) {
            sim.step();
            relay.step();
            currentRelay.step();
        }
        assertTrue(relay.isStateActive());
        assertTrue(currentRelay.isStateActive());
        assertEquals(5.0, currentRelay.getControlLoad().getVoltage(), 0.2);
    }

    @Test
    void creativeCurrentSourceDrivesConfiguredCurrent() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();

        PassiveDeviceCore iSrc = new PassiveDeviceCore(PassiveDeviceType.CREATIVE_CURRENT_SOURCE);
        iSrc.setParam(5.0);
        iSrc.attachToSimulator(sim);

        ElectricalLoad loadTerminal = new ElectricalLoad();
        loadTerminal.setSerialResistance(0.01);
        Resistor r = new Resistor(loadTerminal, null);
        r.setResistance(10.0);
        sim.addElectricalLoad(loadTerminal);
        sim.addElectricalComponent(r);
        sim.addElectricalComponent(new ElectricalConnection(iSrc.getPrimaryLoad(), loadTerminal));

        for (int i = 0; i < 3; i++) {
            sim.step();
        }
        assertEquals(50.0, Math.abs(loadTerminal.getVoltage()), 1.0);
    }
}
