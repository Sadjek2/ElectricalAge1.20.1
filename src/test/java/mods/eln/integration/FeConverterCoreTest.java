package mods.eln.integration;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FeConverterCoreTest {

    private static Simulator newSimulator() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        return sim;
    }

    @Test
    void elnToFeConvertsPowerWithConservationAndEfficiency() {
        Simulator sim = newSimulator();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.0125);
        VoltageSource src = new VoltageSource("test_src", srcLoad, null);
        src.setVoltage(200.0);

        FeConverterCore core = new FeConverterCore(
                FeConverterCore.DEFAULT_FE_PER_JOULE,
                FeConverterCore.DEFAULT_EFFICIENCY,
                FeConverterCore.DEFAULT_MAX_FE_STORAGE,
                FeConverterCore.DEFAULT_MAX_FE_IO_PER_TICK,
                () -> 0.5
        );
        core.setMode(FeConverterMode.ELN_TO_FE);

        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);
        core.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, core.getPortLoad()));

        // Run 20 ticks = 1.0 second at 200 V across 20 Ohm => ~2000 W => ~2000 J
        // With 90% efficiency and 2.5 FE/J => ~4500 FE stored
        for (int i = 0; i < 20; i++) {
            sim.step();
        }

        // init() + 20 steps = 1.05 s at ~200 V across 20 Ohm => ~2095 J -> ~4713 FE
        int stored = core.getEnergyStored();
        assertTrue(stored >= 4400 && stored <= 4800, "Expected ~4713 FE, got " + stored);
        assertTrue(core.getRelativeTemperatureC() > 0.0, "Conversion losses must heat ThermalLoad");
        assertTrue(core.canExtractFe());
        assertFalse(core.canReceiveFe());

        int extracted = core.extractEnergy(1000, false);
        assertEquals(1000, extracted);
        assertEquals(stored - 1000, core.getEnergyStored());
    }

    @Test
    void feToElnDrivesLoadAndCutsOffWhenEmpty() {
        Simulator sim = newSimulator();
        FeConverterCore core = new FeConverterCore(
                FeConverterCore.DEFAULT_FE_PER_JOULE,
                FeConverterCore.DEFAULT_EFFICIENCY,
                FeConverterCore.DEFAULT_MAX_FE_STORAGE,
                FeConverterCore.DEFAULT_MAX_FE_IO_PER_TICK,
                () -> 0.5
        );
        core.setMode(FeConverterMode.FE_TO_ELN);
        assertTrue(core.canReceiveFe());
        assertFalse(core.canExtractFe());

        int accepted = core.receiveEnergy(1000, false);
        assertEquals(1000, accepted);

        ElectricalLoad load = new ElectricalLoad();
        load.setSerialResistance(0.0125);
        Resistor rLoad = new Resistor(load, null).setResistance(40.0); // ~200^2 / 40 = 1000 W
        sim.addElectricalLoad(load);
        sim.addElectricalComponent(rLoad);
        core.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(core.getPortLoad(), load));

        sim.step();
        assertTrue(load.getVoltage() > 190.0, "Expected ~200 V under 40 Ohm load, got " + load.getVoltage());
        assertTrue(core.getEnergyStored() < 1000, "FE buffer must drain while powering ELN load");

        // Drain remaining FE
        for (int i = 0; i < 30; i++) {
            sim.step();
        }
        assertEquals(0, core.getEnergyStored());
        assertTrue(load.getVoltage() < 1.0, "Output voltage must drop to 0 V when FE buffer is empty");
    }

    @Test
    void overvoltageTriggersDestructionWatchdog() {
        Simulator sim = newSimulator();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.0125);
        VoltageSource src = new VoltageSource("hv_src", srcLoad, null);
        src.setVoltage(400.0); // 2x nominal 200 V

        FeConverterCore core = new FeConverterCore(
                FeConverterCore.DEFAULT_FE_PER_JOULE,
                FeConverterCore.DEFAULT_EFFICIENCY,
                FeConverterCore.DEFAULT_MAX_FE_STORAGE,
                FeConverterCore.DEFAULT_MAX_FE_IO_PER_TICK,
                () -> 0.5
        );
        AtomicBoolean destroyed = new AtomicBoolean(false);
        core.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                destroyed.set(true);
            }

            @Override
            public String describe() {
                return "test_fe_converter";
            }
        });

        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);
        core.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, core.getPortLoad()));

        for (int i = 0; i < 200 && !destroyed.get(); i++) {
            sim.step();
        }

        assertTrue(destroyed.get(), "Overvoltage must trigger VoltageWatchdog");
        assertTrue(core.isDestroyed());
    }
}
