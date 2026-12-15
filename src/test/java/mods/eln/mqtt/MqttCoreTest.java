package mods.eln.mqtt;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MqttCoreTest {
    private static final double EPS = 1e-2;

    @Test
    void packetCodecEncodesConnectPublishSubscribeAndDecodesPublish() throws IOException {
        byte[] connect = MqttPacketCodec.encodeConnect("eln-test", "user", "pass", 30);
        assertEquals(MqttPacketCodec.TYPE_CONNECT, (connect[0] >> 4) & 0x0F);

        byte[] subscribe = MqttPacketCodec.encodeSubscribe(7, "eln/#");
        assertEquals(MqttPacketCodec.TYPE_SUBSCRIBE, (subscribe[0] >> 4) & 0x0F);

        byte[] publish = MqttPacketCodec.encodePublish("eln/meters/m1/telemetry", "{\"power\":100}", false);
        assertEquals(MqttPacketCodec.TYPE_PUBLISH, (publish[0] >> 4) & 0x0F);

        DataInputStream in = new DataInputStream(new ByteArrayInputStream(publish));
        in.readUnsignedByte();
        int remLen = MqttPacketCodec.readRemainingLength(in);
        byte[] body = Arrays.copyOfRange(publish, publish.length - remLen, publish.length);
        MqttPacketCodec.InboundPublish decoded = MqttPacketCodec.decodePublish(body);
        assertEquals("eln/meters/m1/telemetry", decoded.topic());
        assertEquals("{\"power\":100}", decoded.payload());
    }

    @Test
    void energyMeterMeasuresPowerIntegratesEnergyAndHandlesCommands() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();

        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.01);
        VoltageSource src = new VoltageSource("src", srcLoad, null);
        src.setVoltage(200.0);
        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);

        ElectricalLoad loadTerminal = new ElectricalLoad();
        loadTerminal.setSerialResistance(0.01);
        Resistor loadRes = new Resistor(loadTerminal, null);
        loadRes.setResistance(40.0); // ~5 A, ~1000 W
        sim.addElectricalLoad(loadTerminal);
        sim.addElectricalComponent(loadRes);

        MqttEnergyMeterCore meter = new MqttEnergyMeterCore(() -> 1.0);
        meter.setMeterName("main/bus");
        assertEquals("main_bus", meter.getMeterName());
        meter.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, meter.getALoad()));
        sim.addElectricalComponent(new ElectricalConnection(meter.getBLoad(), loadTerminal));

        for (int i = 0; i < 20; i++) {
            sim.step();
            meter.step(0.05);
        }

        assertEquals(200.0, meter.getVoltageV(), 2.0);
        assertEquals(5.0, meter.getCurrentA(), 0.2);
        assertTrue(meter.getPowerW() > 950.0);
        assertTrue(meter.getEnergyWh() > 0.25);
        assertTrue(meter.buildTelemetryJson().contains("\"meter\":\"main_bus\""));

        meter.handleCommand("off");
        assertFalse(meter.isClosed());
        sim.step();
        meter.step(0.05);
        assertEquals(0.0, meter.getCurrentA(), EPS);

        meter.handleCommand("reset");
        assertEquals(0.0, meter.getEnergyWh(), EPS);
    }

    @Test
    void signalControllerDrivesOutputsAndReadsInputs() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();

        MqttSignalControllerCore ctrl = new MqttSignalControllerCore();
        ctrl.setControllerName("ctrl_1");
        ctrl.setPortMode(0, MqttSignalControllerCore.PortMode.OUTPUT);
        ctrl.setPortMode(1, MqttSignalControllerCore.PortMode.INPUT);
        ctrl.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(ctrl.getPortLoad(0), ctrl.getPortLoad(1)));

        ctrl.handlePortCommand(0, "3.75");
        assertEquals(3.75, ctrl.getOutputTarget(0), EPS);
        for (int i = 0; i < 3; i++) {
            sim.step();
        }
        ctrl.step();
        assertEquals(3.75, ctrl.getMeasuredVoltage(1), 0.1);
        assertTrue(ctrl.buildTelemetryJson().contains("\"controller\":\"ctrl_1\""));
    }
}
