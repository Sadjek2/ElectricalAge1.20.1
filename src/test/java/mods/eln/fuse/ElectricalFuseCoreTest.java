package mods.eln.fuse;

import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ElectricalFuseCoreTest {

    @Test
    void conductsNormallyBelowMaxCurrent() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        sim.init();
        ElectricalFuseCore core = new ElectricalFuseCore();
        core.attachToSimulator(sim);
        core.installFuse(FuseTier.FUSE_10A_50V);

        // 50 V / (0.025 + 6.225) Ohm = 8.0 A < 10.0 A
        VoltageSource source = new VoltageSource("src", core.getALoad(), null).setVoltage(50.0);
        Resistor load = new Resistor(core.getBLoad(), null).setResistance(6.225);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(load);

        for (int i = 0; i < 200; i++) {
            sim.step();
            core.postSimulatorStep(0.05);
        }

        assertFalse(core.isBlown(), "Fuse must not blow below maxCurrentA");
        assertTrue(core.isConducting());
        assertEquals(0.0, core.getOverloadIntegral(), 1e-9);
        assertEquals(8.0, Math.abs(core.getCurrent()), 0.05);
        assertEquals(50.0 * (6.225 / 6.25), core.getBVoltage(), 0.2);
    }

    @Test
    void blowsOnOvercurrentAndOpensCircuitWithoutExplosion() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        sim.init();
        ElectricalFuseCore core = new ElectricalFuseCore();
        core.attachToSimulator(sim);
        core.installFuse(FuseTier.FUSE_10A_50V);

        // 50 V / (0.025 + 2.475) Ohm = 20.0 A > 10.0 A (excessFactor = 3.0 -> blows in ~0.67 s = 14 ticks)
        VoltageSource source = new VoltageSource("src", core.getALoad(), null).setVoltage(50.0);
        Resistor load = new Resistor(core.getBLoad(), null).setResistance(2.475);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(load);

        int ticksToBlow = -1;
        for (int i = 1; i <= 100; i++) {
            sim.step();
            core.postSimulatorStep(0.05);
            if (core.isBlown()) {
                ticksToBlow = i;
                break;
            }
        }

        assertTrue(ticksToBlow > 0 && ticksToBlow < 100, "Fuse should blow on 2x overcurrent");
        assertTrue(core.isBlown());
        assertFalse(core.isConducting());
        assertEquals(FuseTier.FUSE_10A_50V, core.getInstalledTier());

        // Step once more after blowing -> open circuit (highImpedance), B voltage drops near 0
        sim.step();
        core.postSimulatorStep(0.05);
        assertTrue(core.getBVoltage() < 0.01, "Blown fuse must open circuit via highImpedance");
        assertTrue(Math.abs(core.getCurrent()) < 0.01);
    }

    @Test
    void replacingBlownFuseRestoresConductivity() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        sim.init();
        ElectricalFuseCore core = new ElectricalFuseCore();
        core.attachToSimulator(sim);
        core.installFuse(FuseTier.FUSE_10A_50V);

        VoltageSource source = new VoltageSource("src", core.getALoad(), null).setVoltage(50.0);
        Resistor load = new Resistor(core.getBLoad(), null).setResistance(2.475);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(load);

        for (int i = 0; i < 40 && !core.isBlown(); i++) {
            sim.step();
        }
        assertTrue(core.isBlown());

        // Remove blown fuse -> still open
        core.removeFuse();
        assertNull(core.getInstalledTier());
        assertFalse(core.isBlown());
        assertFalse(core.isConducting());
        sim.step();
        core.postSimulatorStep(0.05);
        assertTrue(core.getBVoltage() < 0.01);

        // Reduce load current to 5 A and install a fresh fuse -> conducts again
        load.setResistance(9.975);
        core.installFuse(FuseTier.FUSE_10A_50V);
        sim.step();
        core.postSimulatorStep(0.05);

        assertFalse(core.isBlown());
        assertTrue(core.isConducting());
        assertEquals(50.0 * (9.975 / 10.0), core.getBVoltage(), 0.2);
        assertEquals(5.0, Math.abs(core.getCurrent()), 0.05);
    }

    @Test
    void blowTimingIsInvariantToElectricalOversampling() {
        int ticksAt1x = runUntilBlow(1, 0.05);
        int ticksAt50x = runUntilBlow(50, 0.0025);

        assertTrue(ticksAt1x > 0);
        assertEquals(ticksAt1x, ticksAt50x,
                "Fuse blow tick count must be invariant between overSampling=1 and overSampling=50");
    }

    private static int runUntilBlow(int overSampling, double thermalPeriod) {
        Simulator sim = new Simulator(0.05, 0.05, overSampling, thermalPeriod);
        sim.init();
        ElectricalFuseCore core = new ElectricalFuseCore();
        core.attachToSimulator(sim);
        core.installFuse(FuseTier.FUSE_20A_50V);

        // 50 V / (0.025 + 1.225) = 40 A = 2x I_max -> excessFactor = 3.0 -> blows at 2.0 / 3.0 = 0.667 s (14 ticks)
        VoltageSource source = new VoltageSource("src", core.getALoad(), null).setVoltage(50.0);
        Resistor load = new Resistor(core.getBLoad(), null).setResistance(1.225);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(load);

        for (int tick = 1; tick <= 100; tick++) {
            sim.step();
            if (core.isBlown()) {
                return tick;
            }
        }
        return -1;
    }

    @Test
    void tierLookupAndStateRestoreWorkDeterministically() {
        assertEquals(FuseTier.FUSE_25A_200V, FuseTier.fromId("25a_200v"));
        assertNull(FuseTier.fromId("unknown"));
        assertNull(FuseTier.fromId(null));

        ElectricalFuseCore core = new ElectricalFuseCore();
        core.restoreState(FuseTier.FUSE_40A_800V, true, 1.25, 100.0, 0.0);
        assertEquals(FuseTier.FUSE_40A_800V, core.getInstalledTier());
        assertTrue(core.isBlown());
        assertFalse(core.isConducting());
        assertEquals(1.25, core.getOverloadIntegral(), 1e-9);
    }
}
