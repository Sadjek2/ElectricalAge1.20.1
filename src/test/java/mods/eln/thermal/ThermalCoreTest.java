package mods.eln.thermal;

import mods.eln.cooling.ThermalDissipatorCore;
import mods.eln.furnace.RegulatorSpec;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalConnection;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link ThermalCableCore} and {@link HeatFurnaceCore} on
 * {@link Simulator} with production oversampling ({@code overSampling = 50}).
 */
class ThermalCoreTest {

    private static Simulator newProductionSimulator() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        return sim;
    }

    @Test
    void heatFurnaceConductsThroughThermalCableChainToDissipatorMonotonically() {
        Simulator sim = newProductionSimulator();
        HeatFurnaceCore furnace = new HeatFurnaceCore(() -> 1.0);
        ThermalCableCore cable1 = new ThermalCableCore(() -> 1.0);
        ThermalCableCore cable2 = new ThermalCableCore(() -> 1.0);
        ThermalCableCore cable3 = new ThermalCableCore(() -> 1.0);
        ThermalDissipatorCore dissipator = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.PASSIVE, () -> 1.0);

        furnace.attachToSimulator(sim);
        cable1.attachToSimulator(sim);
        cable2.attachToSimulator(sim);
        cable3.attachToSimulator(sim);
        dissipator.attachToSimulator(sim);

        sim.addThermalConnection(new ThermalConnection(furnace.getThermalLoad(), cable1.getThermalLoad()));
        sim.addThermalConnection(new ThermalConnection(cable1.getThermalLoad(), cable2.getThermalLoad()));
        sim.addThermalConnection(new ThermalConnection(cable2.getThermalLoad(), cable3.getThermalLoad()));
        sim.addThermalConnection(new ThermalConnection(cable3.getThermalLoad(), dissipator.getThermalLoad()));

        furnace.setTakeFuel(true);
        furnace.setGain(0.5);
        assertTrue(furnace.feedFuelEnergyJ(HeatFurnaceCore.getFuelEnergyJ(1600)));

        double prevDissipatorTemp = dissipator.getThermalLoad().getTemperature();
        for (int tick = 0; tick < 200; tick++) {
            sim.step();
            double tF = furnace.getTemperatureRelC();
            double t1 = cable1.getTemperatureRelC();
            double t2 = cable2.getTemperatureRelC();
            double t3 = cable3.getTemperatureRelC();
            double tD = dissipator.getThermalLoad().getTemperature();

            assertTrue(Double.isFinite(tF) && Double.isFinite(t1) && Double.isFinite(tD),
                    "All temperatures must stay finite");
            assertTrue(tF >= t1 - 1e-6 && t1 >= t2 - 1e-6 && t2 >= t3 - 1e-6 && t3 >= tD - 1e-6,
                    "Temperature must decrease monotonically along the thermal chain (no Euler oscillation)");
            assertTrue(tD >= prevDissipatorTemp - 1e-6, "Dissipator temperature should rise monotonically");
            prevDissipatorTemp = tD;
        }

        assertTrue(furnace.getTemperatureRelC() > 40.0, "Furnace should heat up");
        assertTrue(dissipator.getThermalLoad().getTemperature() > 20.0, "Heat should reach dissipator through cables");
    }

    @Test
    void combustionChambersScaleNominalPowerAndClamp() {
        HeatFurnaceCore furnace = new HeatFurnaceCore(() -> 1.0);
        assertEquals(4000.0, furnace.getNominalPowerW(), 1e-6);

        furnace.setCombustionChamberCount(4);
        assertEquals(6000.0, furnace.getNominalPowerW(), 1e-6);

        furnace.setCombustionChamberCount(99);
        assertEquals(8, furnace.getCombustionChamberCount());
        assertEquals(8000.0, furnace.getNominalPowerW(), 1e-6);

        furnace.setCombustionChamberCount(-5);
        assertEquals(0, furnace.getCombustionChamberCount());
        assertEquals(4000.0, furnace.getNominalPowerW(), 1e-6);
    }

    @Test
    void thermalInsulationReducesLossesAndMeltsAboveLimit() {
        HeatFurnaceCore furnace = new HeatFurnaceCore(() -> 1.0);
        double baseRp = HeatFurnaceCore.BASE_THERMAL_RP;
        assertEquals(baseRp, furnace.getThermalLoad().Rp, 1e-9);

        assertFalse(furnace.applyThermalInsulation(0.5, 500.0));
        assertEquals(baseRp / 0.5, furnace.getThermalLoad().Rp, 1e-9);

        furnace.setTemperatureRelC(550.0);
        assertTrue(furnace.applyThermalInsulation(0.5, 500.0), "Insulation must melt above maxTempRelC");
        assertEquals(baseRp, furnace.getThermalLoad().Rp, 1e-9);
    }

    @Test
    void external5VSignalControlsTakeFuelAndGain() {
        Simulator sim = newProductionSimulator();
        HeatFurnaceCore furnace = new HeatFurnaceCore(() -> 1.0);
        furnace.attachToSimulator(sim);
        furnace.setControlExternal(true);

        VoltageSource signal = new VoltageSource("cmd", furnace.getElectricalCmdLoad(), null);
        sim.addElectricalComponent(signal);

        // Below 0.5 V (ratio < 0.1) -> takeFuel = false, gain = 0.1
        signal.setVoltage(0.2);
        sim.step();
        assertFalse(furnace.isTakeFuel());
        assertEquals(0.1, furnace.getGain(), 1e-3);

        // 3.5 V -> ratio = 0.7 -> takeFuel = true, gain = 0.7
        signal.setVoltage(3.5);
        sim.step();
        assertTrue(furnace.isTakeFuel());
        assertEquals(0.7, furnace.getGain(), 1e-2);

        // 5.0 V -> gain clamped to 1.0
        signal.setVoltage(5.0);
        sim.step();
        assertTrue(furnace.isTakeFuel());
        assertEquals(1.0, furnace.getGain(), 1e-2);
    }

    @Test
    void analogRegulatorHoldsTargetTemperature() {
        Simulator sim = newProductionSimulator();
        HeatFurnaceCore furnace = new HeatFurnaceCore(() -> 1.0);
        furnace.attachToSimulator(sim);
        furnace.setTakeFuel(true);
        furnace.setRegulatorSpec(RegulatorSpec.ANALOG);
        furnace.setTargetTempRelC(300.0);

        for (int tick = 0; tick < 1200; tick++) {
            if (furnace.canAcceptFuel()) {
                furnace.feedFuelEnergyJ(HeatFurnaceCore.COAL_ENERGY_REFERENCE_J);
            }
            sim.step();
        }

        assertEquals(300.0, furnace.getTemperatureRelC(), 15.0,
                "Analog PID regulator should stabilize temperature near 300 C rel");
    }

    @Test
    void watchdogsTriggerDestructionOnOverheat() {
        Simulator sim = newProductionSimulator();
        ThermalCableCore cable = new ThermalCableCore(() -> 1.0);
        HeatFurnaceCore furnace = new HeatFurnaceCore(() -> 1.0);

        AtomicBoolean cableDestroyed = new AtomicBoolean(false);
        AtomicBoolean furnaceDestroyed = new AtomicBoolean(false);
        cable.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                cableDestroyed.set(true);
            }

            @Override
            public String describe() {
                return "test-cable";
            }
        });
        furnace.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                furnaceDestroyed.set(true);
            }

            @Override
            public String describe() {
                return "test-furnace";
            }
        });

        cable.attachToSimulator(sim);
        furnace.attachToSimulator(sim);

        for (int i = 0; i < 600 && (!cableDestroyed.get() || !furnaceDestroyed.get()); i++) {
            cable.setTemperatureRelC(ThermalCableCore.WARM_LIMIT_REL_C + 200.0);
            furnace.setTemperatureRelC(HeatFurnaceCore.WARM_LIMIT_REL_C + 200.0);
            sim.step();
        }

        assertTrue(cableDestroyed.get(), "ThermalCable watchdog must trigger destruction on overheat");
        assertTrue(furnaceDestroyed.get(), "HeatFurnace watchdog must trigger destruction on overheat");
    }

    @Test
    void detachCleansUpSimulatorRegistrations() {
        Simulator sim = newProductionSimulator();
        HeatFurnaceCore furnace = new HeatFurnaceCore(() -> 1.0);
        ThermalCableCore cable = new ThermalCableCore(() -> 1.0);

        furnace.attachToSimulator(sim);
        cable.attachToSimulator(sim);
        assertTrue(sim.isRegistered(furnace.getElectricalCmdLoad()));

        furnace.detachFromSimulator(sim);
        cable.detachFromSimulator(sim);
        assertFalse(sim.isRegistered(furnace.getElectricalCmdLoad()));

        assertDoesNotThrow(sim::step);
    }
}
