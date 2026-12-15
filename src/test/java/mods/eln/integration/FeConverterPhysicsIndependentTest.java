package mods.eln.integration;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import org.junit.jupiter.api.Test;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Independent QA physics & invariant tests for {@link FeConverterCore} and {@link FeConverterMode}.
 */
class FeConverterPhysicsIndependentTest {

    private static Simulator newSimulator() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        return sim;
    }

    private static void assertAllFinite(FeConverterCore core) {
        assertTrue(Double.isFinite(core.getStoredFeExact()), "storedFe must be finite");
        assertTrue(Double.isFinite(core.getPortVoltageV()), "portVoltage must be finite");
        assertTrue(Double.isFinite(core.getPortCurrentA()), "portCurrent must be finite");
        assertTrue(Double.isFinite(core.getLastPowerW()), "lastPowerW must be finite");
        assertTrue(Double.isFinite(core.getRelativeTemperatureC()), "relativeTemp must be finite");
        assertTrue(Double.isFinite(core.getTemperatureCelsius()), "absoluteTemp must be finite");
    }

    @Test
    void elnToFeConservesEnergyAcrossElectricalStorageAndThermalDomains() {
        Simulator sim = newSimulator();
        // Use a thermal load with huge Rp so ambient cooling is negligible during a 1s test
        // and compare electrical energy absorbed vs (stored FE / fePerJoule + thermal energy).
        FeConverterCore core = new FeConverterCore(2.5, 0.80, 100_000, 2_000, () -> 0.5);
        core.getThermalLoad().setRp(1e9);

        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.0125);
        VoltageSource src = new VoltageSource("src", srcLoad, null);
        src.setVoltage(200.0);

        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);
        core.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, core.getPortLoad()));

        double absorbedElectricalJ = 0.0;
        for (int i = 0; i < 20; i++) {
            sim.step();
            double vPort = core.getPortVoltageV();
            // In ELN_TO_FE, seriesResistor = 20.0 Ohm
            absorbedElectricalJ += (vPort * vPort / FeConverterCore.ELN_LOAD_RESISTANCE_OHM) * 0.05;
        }

        double storedEnergyJ = core.getStoredFeExact() / 2.5;
        double thermalEnergyJ = core.getRelativeTemperatureC() * core.getThermalLoad().heatCapacity;

        // With 80% efficiency, storedEnergyJ = 0.80 * absorbed, thermalEnergyJ = 0.20 * absorbed.
        // Note: sim.step() runs 1 extra electrical step during init/first tick alignment; check ratio & sum.
        assertTrue(storedEnergyJ > 0.0);
        assertTrue(thermalEnergyJ > 0.0);
        assertEquals(0.80 / 0.20, storedEnergyJ / thermalEnergyJ, 0.05,
                "Ratio of stored energy to thermal loss energy must match efficiency / (1 - efficiency)");
        assertEquals(absorbedElectricalJ, storedEnergyJ + thermalEnergyJ, absorbedElectricalJ * 0.10,
                "Total energy (stored + thermal) must match absorbed electrical energy");
        assertAllFinite(core);
    }

    @Test
    void feToElnConservesEnergyAcrossBufferLoadAndThermalLosses() {
        Simulator sim = newSimulator();
        FeConverterCore core = new FeConverterCore(2.5, 0.75, 100_000, 10_000, () -> 0.5);
        core.getThermalLoad().setRp(1e9);
        core.setMode(FeConverterMode.FE_TO_ELN);
        core.setStoredFe(50_000.0);

        ElectricalLoad load = new ElectricalLoad();
        load.setSerialResistance(0.0125);
        Resistor rLoad = new Resistor(load, null).setResistance(40.0);
        sim.addElectricalLoad(load);
        sim.addElectricalComponent(rLoad);
        core.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(core.getPortLoad(), load));

        double deliveredToLoadJ = 0.0;
        for (int i = 0; i < 20; i++) {
            sim.step();
            double vLoad = load.getVoltage();
            deliveredToLoadJ += (vLoad * vLoad / 40.0) * 0.05;
        }

        double consumedFeJ = (50_000.0 - core.getStoredFeExact()) / 2.5;
        double thermalLossJ = core.getRelativeTemperatureC() * core.getThermalLoad().heatCapacity;

        assertTrue(consumedFeJ > deliveredToLoadJ, "Consumed FE energy must exceed delivered load energy when efficiency < 1");
        assertTrue(thermalLossJ > 0.0, "Conversion and series resistor losses must heat ThermalLoad");
        assertEquals(consumedFeJ, deliveredToLoadJ + thermalLossJ, consumedFeJ * 0.10,
                "Consumed FE energy must equal delivered load energy + thermal losses");
        assertAllFinite(core);
    }

    @Test
    void unityEfficiencyProducesZeroLossInElnToFe() {
        Simulator sim = newSimulator();
        FeConverterCore core = new FeConverterCore(2.5, 1.0, 100_000, 2_000, () -> 0.5);
        core.getThermalLoad().setRp(1e9);

        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.0125);
        VoltageSource src = new VoltageSource("src", srcLoad, null);
        src.setVoltage(200.0);

        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);
        core.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, core.getPortLoad()));

        for (int i = 0; i < 20; i++) {
            sim.step();
        }

        assertEquals(0.0, core.getRelativeTemperatureC(), 1e-9,
                "Efficiency = 1.0 in ELN_TO_FE must produce zero thermal loss");
        assertAllFinite(core);
    }

    @Test
    void fullBufferStopsAbsorbingAndHeatingInElnToFe() {
        Simulator sim = newSimulator();
        FeConverterCore core = new FeConverterCore(2.5, 0.90, 1_000, 500, () -> 0.5);
        core.setStoredFe(1_000.0);

        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.0125);
        VoltageSource src = new VoltageSource("src", srcLoad, null);
        src.setVoltage(200.0);

        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);
        core.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, core.getPortLoad()));

        for (int i = 0; i < 10; i++) {
            sim.step();
        }

        assertEquals(1_000.0, core.getStoredFeExact(), 1e-9, "Full buffer must not overfill");
        assertEquals(0.0, core.getLastPowerW(), 1e-9, "Full buffer must not absorb power");
        assertEquals(0.0, core.getRelativeTemperatureC(), 1e-9, "Full buffer must not generate thermal losses");
        assertAllFinite(core);
    }

    @Test
    void subThresholdBufferRemainsInactiveAndNonNegativeInFeToEln() {
        Simulator sim = newSimulator();
        FeConverterCore core = new FeConverterCore();
        core.setMode(FeConverterMode.FE_TO_ELN);
        core.setStoredFe(5e-7); // below 1e-6 threshold

        ElectricalLoad load = new ElectricalLoad();
        load.setSerialResistance(0.0125);
        Resistor rLoad = new Resistor(load, null).setResistance(40.0);
        sim.addElectricalLoad(load);
        sim.addElectricalComponent(rLoad);
        core.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(core.getPortLoad(), load));

        for (int i = 0; i < 5; i++) {
            sim.step();
        }

        assertEquals(5e-7, core.getStoredFeExact(), 1e-12);
        assertTrue(core.getStoredFeExact() >= 0.0);
        assertEquals(0.0, core.getLastPowerW(), 1e-9);
        assertTrue(Math.abs(load.getVoltage()) < 1e-3);
        assertAllFinite(core);
    }

    @Test
    void onTheFlyModeSwitchingMaintainsStabilityAndReversesFlow() {
        Simulator sim = newSimulator();
        FeConverterCore core = new FeConverterCore();

        ElectricalLoad peerLoad = new ElectricalLoad();
        peerLoad.setSerialResistance(0.0125);
        Resistor peerResistor = new Resistor(peerLoad, null).setResistance(50.0);
        sim.addElectricalLoad(peerLoad);
        sim.addElectricalComponent(peerResistor);
        core.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(core.getPortLoad(), peerLoad));

        // Seed some FE and switch to FE_TO_ELN on the fly
        core.setMode(FeConverterMode.FE_TO_ELN);
        core.receiveEnergy(2000, false);
        for (int i = 0; i < 5; i++) {
            sim.step();
        }
        assertTrue(peerLoad.getVoltage() > 190.0, "FE_TO_ELN must energize peer load after mode switch");
        double feAfterDischarge = core.getStoredFeExact();
        assertTrue(feAfterDischarge < 2000.0);

        // Switch back to ELN_TO_FE on the fly (no source on peer -> voltage collapses, no NaN)
        core.setMode(FeConverterMode.ELN_TO_FE);
        for (int i = 0; i < 5; i++) {
            sim.step();
        }
        assertTrue(peerLoad.getVoltage() < 1.0, "Switching to ELN_TO_FE without external source must de-energize bus");
        assertEquals(feAfterDischarge, core.getStoredFeExact(), 1e-6);
        assertAllFinite(core);
    }

    @Test
    void zeroDtAndExtremeOrInvalidInputsNeverProduceNaNOrInfinity() {
        // Zero callPeriod simulator exercises dtTick = 0.0 in stepThermalLosses and stepSlow
        Simulator zeroDtSim = new Simulator(0.0, 0.05, 50, 0.0025);
        zeroDtSim.init();
        FeConverterCore core = new FeConverterCore();
        core.attachToSimulator(zeroDtSim);
        core.setMode(FeConverterMode.FE_TO_ELN);
        core.receiveEnergy(1000, false);
        for (int i = 0; i < 5; i++) {
            zeroDtSim.step();
        }
        assertAllFinite(core);

        // Extreme / negative / non-finite API calls
        assertEquals(0, core.receiveEnergy(-500, false));
        assertEquals(0, core.receiveEnergy(0, false));
        assertEquals(core.getMaxFeIoPerTick(), core.receiveEnergy(Integer.MAX_VALUE, false));

        core.setMode(FeConverterMode.ELN_TO_FE);
        assertEquals(0, core.extractEnergy(-500, false));
        assertEquals(0, core.extractEnergy(0, false));
        assertEquals(core.getMaxFeIoPerTick(), core.extractEnergy(Integer.MAX_VALUE, false));

        core.setStoredFe(Double.NaN);
        assertEquals(0.0, core.getStoredFeExact(), 1e-12);
        core.setStoredFe(Double.POSITIVE_INFINITY);
        assertEquals(0.0, core.getStoredFeExact(), 1e-12);
        core.setStoredFe(-1e9);
        assertEquals(0.0, core.getStoredFeExact(), 1e-12);
        core.setStoredFe(1e12);
        assertEquals(core.getMaxEnergyStored(), core.getStoredFeExact(), 1e-12);

        double prevTemp = core.getRelativeTemperatureC();
        core.setRelativeTemperatureC(Double.NaN);
        core.setRelativeTemperatureC(Double.POSITIVE_INFINITY);
        core.setRelativeTemperatureC(Double.NEGATIVE_INFINITY);
        assertEquals(prevTemp, core.getRelativeTemperatureC(), 1e-12);
        assertEquals(PhysicalConstant.ambientTemperatureCelsius + prevTemp, core.getTemperatureCelsius(), 1e-12);

        // Invalid constructor arguments
        assertThrows(IllegalArgumentException.class, () -> new FeConverterCore(0.0, 0.9, 1000, 100, null));
        assertThrows(IllegalArgumentException.class, () -> new FeConverterCore(Double.NaN, 0.9, 1000, 100, null));
        assertThrows(IllegalArgumentException.class, () -> new FeConverterCore(2.5, 0.0, 1000, 100, null));
        assertThrows(IllegalArgumentException.class, () -> new FeConverterCore(2.5, 1.01, 1000, 100, null));
        assertThrows(IllegalArgumentException.class, () -> new FeConverterCore(2.5, 0.9, 0, 100, null));
        assertThrows(IllegalArgumentException.class, () -> new FeConverterCore(2.5, 0.9, 1000, 0, null));
    }

    @Test
    void thermalWatchdogTripsOnOverheatAndUndercoolAndIsolatesConverter() {
        // 1. Overheat above THERMAL_WARM_LIMIT_REL_C (80 C)
        Simulator simHot = newSimulator();
        FeConverterCore hotCore = new FeConverterCore(2.5, 0.9, 100_000, 2_000, () -> 1.0);
        AtomicInteger hotDestructCount = new AtomicInteger(0);
        hotCore.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                hotDestructCount.incrementAndGet();
            }

            @Override
            public String describe() {
                return "hot_converter";
            }
        });
        hotCore.setMode(FeConverterMode.FE_TO_ELN);
        hotCore.setStoredFe(50_000.0);
        hotCore.attachToSimulator(simHot);
        // Set temperature high enough to sustain > 80 C despite Rp=15 cooling
        hotCore.setRelativeTemperatureC(200.0);

        for (int i = 0; i < 60 && !hotCore.isDestroyed(); i++) {
            simHot.step();
        }
        assertTrue(hotCore.isDestroyed(), "Sustained overheat must trip ThermalWatchdog");
        assertEquals(1, hotDestructCount.get(), "destruct() must be called exactly once");
        assertFalse(hotCore.canReceiveFe());
        assertFalse(hotCore.canExtractFe());
        assertEquals(0, hotCore.receiveEnergy(100, false));
        assertEquals(0.0, hotCore.getLastPowerW(), 1e-9);

        // 2. Undercool below THERMAL_COOL_LIMIT_REL_C (-100 C)
        Simulator simCold = newSimulator();
        FeConverterCore coldCore = new FeConverterCore(2.5, 0.9, 100_000, 2_000, () -> 1.0);
        AtomicInteger coldDestructCount = new AtomicInteger(0);
        coldCore.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                coldDestructCount.incrementAndGet();
            }

            @Override
            public String describe() {
                return "cold_converter";
            }
        });
        coldCore.attachToSimulator(simCold);
        coldCore.setRelativeTemperatureC(-250.0);

        for (int i = 0; i < 60 && !coldCore.isDestroyed(); i++) {
            simCold.step();
        }
        assertTrue(coldCore.isDestroyed(), "Sustained undercool must trip ThermalWatchdog");
        assertEquals(1, coldDestructCount.get());
    }

    @Test
    void negativeOvervoltageTripsVoltageWatchdog() {
        Simulator sim = newSimulator();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.0125);
        VoltageSource src = new VoltageSource("neg_hv", srcLoad, null);
        src.setVoltage(-400.0); // Exceeds -1.3 * 200 = -260 V

        FeConverterCore core = new FeConverterCore(2.5, 0.9, 100_000, 2_000, () -> 1.0);
        AtomicInteger destructCount = new AtomicInteger(0);
        core.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                destructCount.incrementAndGet();
            }

            @Override
            public String describe() {
                return "neg_hv_converter";
            }
        });

        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);
        core.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, core.getPortLoad()));

        for (int i = 0; i < 100 && !core.isDestroyed(); i++) {
            sim.step();
        }

        assertTrue(core.isDestroyed(), "Negative overvoltage (-400 V) must trip VoltageWatchdog");
        assertEquals(1, destructCount.get());
    }

    @Test
    void slowThermalLoadCoolsTowardAmbientWhenIdle() {
        Simulator sim = newSimulator();
        FeConverterCore core = new FeConverterCore();
        core.attachToSimulator(sim);
        core.setRelativeTemperatureC(50.0); // Below 80 C watchdog limit

        ThermalLoad thermal = core.getThermalLoad();
        assertTrue(thermal.isSlow(), "Converter ThermalLoad must be registered as slow");

        double initialTemp = core.getRelativeTemperatureC();
        for (int i = 0; i < 40; i++) {
            sim.step();
        }
        double cooledTemp = core.getRelativeTemperatureC();
        assertTrue(cooledTemp < initialTemp && cooledTemp > 0.0,
                "Idle ThermalLoad must cool exponentially toward ambient without overshooting");
        assertFalse(core.isDestroyed(), "Temperature below 80 C must not trip ThermalWatchdog");
    }

    @Test
    void feConverterModeRoundTripsIdsAndToggles() {
        assertEquals(FeConverterMode.ELN_TO_FE, FeConverterMode.fromId(0));
        assertEquals(FeConverterMode.FE_TO_ELN, FeConverterMode.fromId(1));
        assertEquals(FeConverterMode.ELN_TO_FE, FeConverterMode.fromId(-99));
        assertEquals(FeConverterMode.FE_TO_ELN, FeConverterMode.ELN_TO_FE.toggled());
        assertEquals(FeConverterMode.ELN_TO_FE, FeConverterMode.FE_TO_ELN.toggled());
    }
}
