package mods.eln.thermal;

import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent QA Physics verification for {@link HeatTurbineTier}, {@link HeatTurbineCore},
 * and {@link ThermalHeatExchangerCore} on production {@link Simulator} ({@code overSampling = 50}).
 */
class TurbineExchangerPhysicsIndependentTest {

    private static Simulator newProductionSimulator() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        return sim;
    }

    private static IDestructible flagDestructible(AtomicBoolean flag, String label) {
        return new IDestructible() {
            @Override
            public void destruct() {
                flag.set(true);
            }

            @Override
            public String describe() {
                return label;
            }
        };
    }

    @Test
    void turbineZeroAndNegativeDeltaTProducesZeroOutputAndNeverCoolsWarmSide() {
        for (HeatTurbineTier tier : HeatTurbineTier.values()) {
            Simulator sim = newProductionSimulator();
            HeatTurbineCore turbine = new HeatTurbineCore(tier, () -> 1.0);
            turbine.attachToSimulator(sim);
            sim.addElectricalComponent(new Resistor(turbine.getInputLoad(), null).setResistance(5.0));

            // Case 1: zero deltaT at ambient (0 C rel)
            turbine.setWarmTempRelC(0.0);
            turbine.setCoolTempRelC(0.0);
            for (int i = 0; i < 20; i++) {
                sim.step();
                assertEquals(0.0, turbine.getOutputVoltageV(), 1e-9, tier + " zero ΔT voltage");
                assertEquals(0.0, turbine.getLastElectricalPowerW(), 1e-9, tier + " zero ΔT power");
                assertEquals(0.0, turbine.getLastThermalTransferW(), 1e-9, tier + " zero ΔT thermal transfer");
                assertEquals(0.0, turbine.getWarmTempRelC(), 1e-9, tier + " warmLoad must not cool at ambient");
            }

            // Case 2: negative deltaT (coolTemp > warmTemp, warm at ambient 0 C rel)
            turbine.setWarmTempRelC(0.0);
            turbine.setCoolTempRelC(200.0);
            for (int i = 0; i < 20; i++) {
                sim.step();
                assertEquals(0.0, turbine.getOutputVoltageV(), 1e-9, tier + " negative ΔT voltage");
                assertEquals(0.0, turbine.getLastElectricalPowerW(), 1e-9, tier + " negative ΔT power");
                assertEquals(0.0, turbine.getLastThermalTransferW(), 1e-9, tier + " negative ΔT thermal transfer");
                assertTrue(turbine.getWarmTempRelC() >= -1e-9,
                        tier + " warmLoad must never cool below ambient when coolTemp > warmTemp, got "
                                + turbine.getWarmTempRelC());
            }

            // Case 3: negative deltaT with warmTemp > 0 and coolTemp > warmTemp (no turbine thermal extraction)
            turbine.setWarmTempRelC(100.0);
            turbine.setCoolTempRelC(250.0);
            sim.step();
            assertEquals(0.0, turbine.getOutputVoltageV(), 1e-9, tier + " elevated negative ΔT voltage");
            assertEquals(0.0, turbine.getLastElectricalPowerW(), 1e-9, tier + " elevated negative ΔT power");
            assertEquals(0.0, turbine.getLastThermalTransferW(), 1e-9, tier + " elevated negative ΔT thermal transfer");
        }
    }

    @Test
    void turbineVoltageWatchdogTriggersOnExternalOvervoltageWhenActive() {
        for (HeatTurbineTier tier : HeatTurbineTier.values()) {
            Simulator sim = newProductionSimulator();
            HeatTurbineCore turbine = new HeatTurbineCore(tier, () -> 1.0);
            AtomicBoolean destroyed = new AtomicBoolean(false);
            turbine.setDestructible(flagDestructible(destroyed, "overvolt-" + tier.name()));
            turbine.attachToSimulator(sim);

            // External high-voltage bus connected to turbine inputLoad (2.5x nominalU)
            VoltageSource externalBus = new VoltageSource("ext_hv", turbine.getInputLoad(), null);
            externalBus.setVoltage(tier.nominalVoltageV() * 2.5);
            sim.addElectricalComponent(externalBus);

            // Keep temperature moderate (well below warmLimitRelC) so only VoltageWatchdog can trip
            for (int tick = 0; tick < 400 && !destroyed.get(); tick++) {
                turbine.setWarmTempRelC(100.0);
                turbine.setCoolTempRelC(0.0);
                sim.step();
            }

            assertTrue(turbine.isDestroyed(), tier + " VoltageWatchdog must set destroyed=true on overvoltage");
            assertTrue(destroyed.get(), tier + " VoltageWatchdog must invoke destructible on overvoltage");
        }
    }

    @Test
    void turbineVoltageWatchdogAlsoTriggersOnExternalOvervoltageWhenCold() {
        Simulator sim = newProductionSimulator();
        HeatTurbineCore turbine = new HeatTurbineCore(HeatTurbineTier.LV_50V, () -> 1.0);
        AtomicBoolean destroyed = new AtomicBoolean(false);
        turbine.setDestructible(flagDestructible(destroyed, "cold-overvolt"));
        turbine.attachToSimulator(sim);

        // External 150V bus connected to a cold (deltaT = 0) 50V turbine
        VoltageSource externalBus = new VoltageSource("ext_hv_cold", turbine.getInputLoad(), null);
        externalBus.setVoltage(150.0);
        sim.addElectricalComponent(externalBus);

        for (int tick = 0; tick < 400 && !destroyed.get(); tick++) {
            turbine.setWarmTempRelC(0.0);
            turbine.setCoolTempRelC(0.0);
            sim.step();
        }

        assertTrue(turbine.isDestroyed(),
                "Cold turbine connected to 150V bus must still trip VoltageWatchdog (positiveLoad voltage="
                        + turbine.getOutputVoltageV() + " V)");
    }

    @Test
    void carnotEfficiencyFormulaAndFloorAtAmbientHighDeltaTAndInvalidKelvin() {
        double ambientK = PhysicalConstant.zeroCelsiusInKelvin + PhysicalConstant.ambientTemperatureCelsius;

        // Ambient (0 C rel on both sides) -> floored at 0.05
        assertEquals(HeatTurbineCore.MIN_CARNOT_EFFICIENCY,
                HeatTurbineCore.computeCarnotEfficiency(0.0, 0.0), 1e-12);

        // Small ΔT where raw Carnot < 0.05 -> floored at 0.05
        assertEquals(HeatTurbineCore.MIN_CARNOT_EFFICIENCY,
                HeatTurbineCore.computeCarnotEfficiency(5.0, 0.0), 1e-12);

        // High ΔT: exact |1 - T_cool_K / T_warm_K|
        double expected250 = Math.abs(1.0 - ambientK / (250.0 + ambientK));
        assertEquals(expected250, HeatTurbineCore.computeCarnotEfficiency(250.0, 0.0), 1e-12);

        double expected500vs100 = Math.abs(1.0 - (100.0 + ambientK) / (500.0 + ambientK));
        assertEquals(expected500vs100, HeatTurbineCore.computeCarnotEfficiency(500.0, 100.0), 1e-12);

        // Inverted ΔT: |1 - T_cool_K / T_warm_K|
        double expectedInverted = Math.abs(1.0 - (250.0 + ambientK) / ambientK);
        assertEquals(expectedInverted, HeatTurbineCore.computeCarnotEfficiency(0.0, 250.0), 1e-12);

        // Near-zero and invalid Kelvin inputs -> floor 0.05
        assertEquals(HeatTurbineCore.MIN_CARNOT_EFFICIENCY,
                HeatTurbineCore.computeCarnotEfficiency(-300.0, 0.0), 1e-12);
        assertEquals(HeatTurbineCore.MIN_CARNOT_EFFICIENCY,
                HeatTurbineCore.computeCarnotEfficiency(100.0, -300.0), 1e-12);
        assertEquals(HeatTurbineCore.MIN_CARNOT_EFFICIENCY,
                HeatTurbineCore.computeCarnotEfficiency(-ambientK, 0.0), 1e-12);
        assertEquals(HeatTurbineCore.MIN_CARNOT_EFFICIENCY,
                HeatTurbineCore.computeCarnotEfficiency(Double.NaN, 0.0), 1e-12);
        assertEquals(HeatTurbineCore.MIN_CARNOT_EFFICIENCY,
                HeatTurbineCore.computeCarnotEfficiency(100.0, Double.NaN), 1e-12);
        assertEquals(HeatTurbineCore.MIN_CARNOT_EFFICIENCY,
                HeatTurbineCore.computeCarnotEfficiency(Double.POSITIVE_INFINITY, 0.0), 1e-12);
        assertEquals(HeatTurbineCore.MIN_CARNOT_EFFICIENCY,
                HeatTurbineCore.computeCarnotEfficiency(100.0, Double.NEGATIVE_INFINITY), 1e-12);
    }

    @Test
    void exchangerBackPressureFluidMismatchAndSimulateMode() {
        Simulator sim = newProductionSimulator();
        var steamPair = new ThermalHeatExchangerCore.ThermalFluidPair(
                "minecraft:water", "eln:steam", -200.0, 10, 10.0, 80.0, null
        );
        ThermalHeatExchangerCore exchanger = new ThermalHeatExchangerCore(List.of(steamPair), () -> 1.0);
        exchanger.attachToSimulator(sim);

        // simulate=true on fillInput must not mutate tank state
        assertEquals(500, exchanger.fillInput("minecraft:water", 500, true));
        assertEquals(0, exchanger.getInputMb());
        assertNull(exchanger.getInputFluidId());

        // Unsupported fluid rejected
        assertEquals(0, exchanger.fillInput("minecraft:milk", 500, false));
        assertEquals(0, exchanger.getInputMb());

        // Actual fill + mismatched input fluid rejected
        assertEquals(500, exchanger.fillInput("minecraft:water", 500, false));
        assertEquals(0, exchanger.fillInput("minecraft:lava", 100, false));
        assertEquals("minecraft:water", exchanger.getInputFluidId());
        assertEquals(500, exchanger.getInputMb());

        // Full output tank blocks further input consumption
        exchanger.setOutputTankState("eln:steam", ThermalHeatExchangerCore.TANK_CAPACITY_MB);
        exchanger.setTemperatureRelC(300.0);
        sim.step();
        assertEquals(500, exchanger.getInputMb(), "Full output tank must block input consumption");
        assertEquals(0, exchanger.getLastInputMbPerTick());
        assertEquals(0, exchanger.getLastOutputMbPerTick());
        assertEquals(0.0, exchanger.getLastThermalPowerW(), 1e-9);

        // Partial free output space clamps input consumption to fit ratio (freeOut=25 -> max 2 mB input -> 20 mB steam)
        exchanger.setOutputTankState("eln:steam", ThermalHeatExchangerCore.TANK_CAPACITY_MB - 25);
        exchanger.setTemperatureRelC(300.0);
        sim.step();
        assertEquals(498, exchanger.getInputMb(), "Back-pressure must clamp input to floor(freeOut/ratio)");
        assertEquals(ThermalHeatExchangerCore.TANK_CAPACITY_MB - 5, exchanger.getOutputMb());
        assertEquals(2, exchanger.getLastInputMbPerTick());
        assertEquals(20, exchanger.getLastOutputMbPerTick());

        // simulate=true on drainOutput must not mutate tank state
        int beforeDrain = exchanger.getOutputMb();
        assertEquals(100, exchanger.drainOutput(100, true));
        assertEquals(beforeDrain, exchanger.getOutputMb());
        assertEquals("eln:steam", exchanger.getOutputFluidId());

        // Mismatched fluid in output tank blocks conversion
        exchanger.setOutputTankState("eln:other_gas", 100);
        exchanger.setTemperatureRelC(300.0);
        int inputBeforeMismatch = exchanger.getInputMb();
        sim.step();
        assertEquals(inputBeforeMismatch, exchanger.getInputMb(),
                "Mismatched fluid in output tank must block conversion");
        assertEquals("eln:other_gas", exchanger.getOutputFluidId());
        assertEquals(100, exchanger.getOutputMb());
    }

    @Test
    void exchangerWaterCoolingOvershootGuardDoesNotDriveBelow80C() {
        Simulator sim = newProductionSimulator();
        ThermalHeatExchangerCore exchanger = new ThermalHeatExchangerCore(
                ThermalHeatExchangerCore.defaultPairs(), () -> 1.0
        );
        exchanger.attachToSimulator(sim);
        exchanger.fillInput(ThermalHeatExchangerCore.FLUID_WATER, 1000, false);

        // Rapid cooling from 250 C rel; check temperature on the exact tick water cooling finishes
        exchanger.setTemperatureRelC(250.0);
        double tempAfterLastCoolingTick = 250.0;
        for (int tick = 0; tick < 30; tick++) {
            sim.step();
            if (exchanger.getLastInputMbPerTick() > 0) {
                tempAfterLastCoolingTick = exchanger.getTemperatureRelC();
            } else {
                break;
            }
        }
        assertTrue(tempAfterLastCoolingTick >= 80.0 - 0.15,
                "Water cooling overshoot guard must not drive temperature below 80 C rel (ignoring ~0.08 C ambient Rp loss), got "
                        + tempAfterLastCoolingTick);

        // Edge case: starting just above 80 C rel (80.1 C) with high-enthalpy coolant
        var cryoCoolant = new ThermalHeatExchangerCore.ThermalFluidPair(
                "eln:super_coolant", null, -25000.0, 10, 1.0, 80.0, null
        );
        ThermalHeatExchangerCore highEnthalpy = new ThermalHeatExchangerCore(List.of(cryoCoolant), () -> 1.0);
        highEnthalpy.attachToSimulator(sim);
        highEnthalpy.fillInput("eln:super_coolant", 100, false);
        highEnthalpy.setTemperatureRelC(80.1);
        sim.step();
        assertTrue(highEnthalpy.getTemperatureRelC() >= 79.0,
                "High-enthalpy cooling guard must prevent catastrophic overshoot below minTempRelC, got "
                        + highEnthalpy.getTemperatureRelC());
    }

    @Test
    void exchangerCryogenicWatchdogTriggersBelowMinus100C() {
        Simulator sim = newProductionSimulator();
        ThermalHeatExchangerCore exchanger = new ThermalHeatExchangerCore(
                ThermalHeatExchangerCore.defaultPairs(), () -> 1.0
        );
        AtomicBoolean destroyed = new AtomicBoolean(false);
        exchanger.setDestructible(flagDestructible(destroyed, "cryo-exchanger"));
        exchanger.attachToSimulator(sim);

        // Within cryogenic limit (-95 C rel > -100 C rel): must NOT destroy
        for (int tick = 0; tick < 100; tick++) {
            exchanger.setTemperatureRelC(-95.0);
            sim.step();
        }
        assertFalse(exchanger.isDestroyed(), "Exchanger at -95 C rel must stay intact");
        assertFalse(destroyed.get());

        // Below cryogenic limit (-150 C rel < -100 C rel): MUST destroy
        for (int tick = 0; tick < 600 && !destroyed.get(); tick++) {
            exchanger.setTemperatureRelC(-150.0);
            sim.step();
        }
        assertTrue(exchanger.isDestroyed(), "Cryogenic watchdog must set destroyed=true below -100 C rel");
        assertTrue(destroyed.get(), "Cryogenic watchdog must invoke destructible below -100 C rel");
    }

    @Test
    void defensiveGuardsIgnoreNonFiniteInputsAndHandleRepeatedAttachDetach() {
        // Tier lookup guards
        for (HeatTurbineTier tier : HeatTurbineTier.values()) {
            assertEquals(0.0, tier.lookupTargetVoltage(Double.NaN), 1e-12);
            assertEquals(0.0, tier.lookupTargetVoltage(Double.POSITIVE_INFINITY), 1e-12);
            assertEquals(0.0, tier.lookupTargetVoltage(Double.NEGATIVE_INFINITY), 1e-12);
            assertEquals(0.0, tier.lookupTargetVoltage(0.0), 1e-12);
            assertEquals(0.0, tier.lookupTargetVoltage(-50.0), 1e-12);

            assertEquals(0.0, tier.lookupInputThermalPowerBeforeCarnot(Double.NaN), 1e-12);
            assertEquals(0.0, tier.lookupInputThermalPowerBeforeCarnot(Double.POSITIVE_INFINITY), 1e-12);
            assertEquals(0.0, tier.lookupInputThermalPowerBeforeCarnot(Double.NEGATIVE_INFINITY), 1e-12);
            assertEquals(0.0, tier.lookupInputThermalPowerBeforeCarnot(0.0), 1e-12);
            assertEquals(0.0, tier.lookupInputThermalPowerBeforeCarnot(-100.0), 1e-12);
        }

        // Non-finite temperature setters must preserve previous finite values
        HeatTurbineCore turbine = new HeatTurbineCore(HeatTurbineTier.LV_50V, () -> 1.0);
        turbine.setWarmTempRelC(123.0);
        turbine.setCoolTempRelC(45.0);
        turbine.setWarmTempRelC(Double.NaN);
        turbine.setWarmTempRelC(Double.POSITIVE_INFINITY);
        turbine.setWarmTempRelC(Double.NEGATIVE_INFINITY);
        turbine.setCoolTempRelC(Double.NaN);
        turbine.setCoolTempRelC(Double.POSITIVE_INFINITY);
        turbine.setCoolTempRelC(Double.NEGATIVE_INFINITY);
        assertEquals(123.0, turbine.getWarmTempRelC(), 1e-12);
        assertEquals(45.0, turbine.getCoolTempRelC(), 1e-12);

        ThermalHeatExchangerCore exchanger = new ThermalHeatExchangerCore();
        exchanger.setTemperatureRelC(222.0);
        exchanger.setTemperatureRelC(Double.NaN);
        exchanger.setTemperatureRelC(Double.POSITIVE_INFINITY);
        exchanger.setTemperatureRelC(Double.NEGATIVE_INFINITY);
        assertEquals(222.0, exchanger.getTemperatureRelC(), 1e-12);

        // Repeated attach/detach and simulator migration
        Simulator sim1 = newProductionSimulator();
        Simulator sim2 = newProductionSimulator();

        assertDoesNotThrow(() -> turbine.attachToSimulator(null));
        assertDoesNotThrow(() -> turbine.detachFromSimulator(null));
        assertDoesNotThrow(() -> exchanger.attachToSimulator(null));
        assertDoesNotThrow(() -> exchanger.detachFromSimulator(null));

        turbine.attachToSimulator(sim1);
        turbine.attachToSimulator(sim1); // idempotent
        exchanger.attachToSimulator(sim1);
        exchanger.attachToSimulator(sim1); // idempotent
        assertDoesNotThrow(sim1::step);

        // Migrate directly to sim2
        turbine.attachToSimulator(sim2);
        exchanger.attachToSimulator(sim2);
        assertFalse(sim1.isRegistered(turbine.getInputLoad()));
        assertTrue(sim2.isRegistered(turbine.getInputLoad()));
        assertFalse(sim1.isRegistered(exchanger.getElectricalControlLoad()));
        assertTrue(sim2.isRegistered(exchanger.getElectricalControlLoad()));
        assertDoesNotThrow(sim1::step);
        assertDoesNotThrow(sim2::step);

        // Repeated detach
        turbine.detachFromSimulator(sim2);
        turbine.detachFromSimulator(sim2);
        turbine.detachFromSimulator(null);
        exchanger.detachFromSimulator(sim2);
        exchanger.detachFromSimulator(sim2);
        exchanger.detachFromSimulator(null);
        assertFalse(sim2.isRegistered(turbine.getInputLoad()));
        assertFalse(sim2.isRegistered(exchanger.getElectricalControlLoad()));
        assertDoesNotThrow(sim2::step);
    }
}
