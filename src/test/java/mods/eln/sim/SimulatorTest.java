package mods.eln.sim;

import mods.eln.sim.destruct.BipoleVoltageWatchdog;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ResistorPowerWatchdog;
import mods.eln.sim.heater.ElectricalLoadHeatThermalLoad;
import mods.eln.sim.heater.ResistorHeatThermalLoad;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.ResistorSwitch;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class SimulatorTest {

    @Test
    void electricalAndThermalCouplingHeatsAndConductsAcrossNodes() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        sim.init();

        ElectricalLoad e1 = new ElectricalLoad();
        ElectricalLoad e2 = new ElectricalLoad();
        e1.setSerialResistance(0.5);
        e2.setSerialResistance(0.5);
        sim.addElectricalLoad(e1);
        sim.addElectricalLoad(e2);

        VoltageSource src = new VoltageSource("src", e1, null).setVoltage(50.0);
        ElectricalConnection conn = new ElectricalConnection(e1, e2);
        Resistor load = new Resistor(e2, null).setResistance(9.0);
        sim.addElectricalComponent(src);
        sim.addElectricalComponent(conn);
        sim.addElectricalComponent(load);

        ThermalLoad t1 = new ThermalLoad(0.0, 2.0, 0.5, 10.0);
        ThermalLoad t2 = new ThermalLoad(0.0, 2.0, 0.5, 10.0);
        t1.setAsSlow();
        t2.setAsSlow();
        sim.addThermalLoad(t1);
        sim.addThermalLoad(t2);
        sim.addThermalConnection(new ThermalConnection(t1, t2));

        // Heat t1 from load resistor dissipation; t2 should warm via ThermalConnection
        sim.addThermalSlowProcess(new ResistorHeatThermalLoad(load, t1));
        sim.addThermalSlowProcess(new ElectricalLoadHeatThermalLoad(e1, t1).limitTemperatureRate(100.0));

        for (int i = 0; i < 40; i++) {
            sim.step();
        }

        // Total R = 0.5 + 0.5 + 9.0 = 10.0 Ohm -> I = 5A, V(e2) = 45V
        assertEquals(50.0, e1.getVoltage(), 1e-4);
        assertEquals(45.0, e2.getVoltage(), 1e-4);
        assertEquals(5.0, load.getCurrent(), 1e-4);
        assertTrue(t1.getTemperature() > 10.0, "Heated thermal node must warm up");
        assertTrue(t2.getTemperature() > 1.0, "Adjacent thermal node must warm via conduction");
    }

    @Test
    void diodeProcessConductsOnlyForwardBias() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        sim.init();

        ElectricalLoad anode = new ElectricalLoad();
        ElectricalLoad cathode = new ElectricalLoad();
        sim.addElectricalLoad(anode);
        sim.addElectricalLoad(cathode);

        VoltageSource src = new VoltageSource("src", anode, null).setVoltage(24.0);
        ResistorSwitch diodeSwitch = new ResistorSwitch("diode", anode, cathode);
        diodeSwitch.setResistance(0.1);
        Resistor load = new Resistor(cathode, null).setResistance(10.0);
        sim.addElectricalComponent(src);
        sim.addElectricalComponent(diodeSwitch);
        sim.addElectricalComponent(load);

        sim.addElectricalProcess(new DiodeProcess(diodeSwitch));

        // Forward bias: anode (+24V) -> cathode conducts
        sim.step();
        sim.step();
        assertTrue(cathode.getVoltage() > 23.0, "Forward-biased diode should conduct");

        // Reverse bias: anode (-24V) -> diode blocks
        src.setVoltage(-24.0);
        sim.step();
        sim.step();
        assertEquals(0.0, cathode.getVoltage(), 1e-3, "Reverse-biased diode should block current");
    }

    @Test
    void simulatorWatchdogsAndDestructionQueueTripOnOverload() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        sim.init();

        ElectricalLoad n1 = new ElectricalLoad();
        sim.addElectricalLoad(n1);
        sim.addElectricalComponent(new VoltageSource("src", n1, null).setVoltage(200.0));
        Resistor r = new Resistor(n1, null).setResistance(10.0); // 4000W
        sim.addElectricalComponent(r);

        AtomicBoolean bipoleDestroyed = new AtomicBoolean(false);
        AtomicBoolean powerDestroyed = new AtomicBoolean(false);

        BipoleVoltageWatchdog vWd = new BipoleVoltageWatchdog(r).setNominalVoltage(50.0);
        vWd.setDestroys(new IDestructible() {
            @Override
            public void destruct() {
                sim.addToDestructableSet(new IDestructible() {
                    @Override
                    public void destruct() {
                        bipoleDestroyed.set(true);
                    }

                    @Override
                    public String describe() {
                        return "bipole";
                    }
                });
            }

            @Override
            public String describe() {
                return "bipole";
            }
        });

        ResistorPowerWatchdog pWd = new ResistorPowerWatchdog(r).setMaximumPower(100.0);
        pWd.setDestroys(new IDestructible() {
            @Override
            public void destruct() {
                sim.addToDestructableSet(new IDestructible() {
                    @Override
                    public void destruct() {
                        powerDestroyed.set(true);
                    }

                    @Override
                    public String describe() {
                        return "power";
                    }
                });
            }

            @Override
            public String describe() {
                return "power";
            }
        });

        sim.addSlowProcess(vWd::process);
        sim.addSlowProcess(pWd::process);

        for (int i = 0; i < 15; i++) {
            sim.step();
        }

        assertTrue(bipoleDestroyed.get(), "BipoleVoltageWatchdog should trip at 200V on 50V rating");
        assertTrue(powerDestroyed.get(), "ResistorPowerWatchdog should trip at 4000W on 100W rating");
    }

    @Test
    void thermalResistorTransfersHeatBetweenThermalLoads() {
        ThermalLoad a = new ThermalLoad(100.0, 1e9, 1.0, 10.0);
        ThermalLoad b = new ThermalLoad(0.0, 1e9, 1.0, 10.0);
        ThermalResistor tr = new ThermalResistor(a, b);
        tr.setThermalResistance(2.0);

        tr.process(0.05);
        assertEquals(50.0, tr.getPower(), 1e-9);
        assertEquals(-50.0, a.PcTemp, 1e-9);
        assertEquals(50.0, b.PcTemp, 1e-9);
    }
}
