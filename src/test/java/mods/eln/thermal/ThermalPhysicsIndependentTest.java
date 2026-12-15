package mods.eln.thermal;

import mods.eln.furnace.RegulatorSpec;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalConnection;
import mods.eln.sim.destruct.IDestructible;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent QA Physics tests for {@link ThermalCableCore} and {@link HeatFurnaceCore}
 * on the production {@link Simulator} configuration ({@code dt = 0.05 s, overSampling = 50}).
 */
class ThermalPhysicsIndependentTest {

    private static final double TICK_DT = 0.05;

    private static Simulator newProductionSimulator() {
        Simulator sim = new Simulator(TICK_DT, TICK_DT, 50, 0.0025);
        sim.init();
        return sim;
    }

    private static IDestructible countingDestructible(AtomicInteger counter, String name) {
        return new IDestructible() {
            @Override
            public void destruct() {
                counter.incrementAndGet();
            }

            @Override
            public String describe() {
                return name;
            }
        };
    }

    @Test
    void sixWayThermalCableJunctionRemainsStrictlyStableAndBounded() {
        Simulator sim = newProductionSimulator();
        ThermalCableCore center = new ThermalCableCore(() -> 1.0);
        ThermalCableCore[] neighbors = new ThermalCableCore[6];

        center.attachToSimulator(sim);
        for (int i = 0; i < 6; i++) {
            neighbors[i] = new ThermalCableCore(() -> 1.0);
            neighbors[i].attachToSimulator(sim);
            sim.addThermalConnection(new ThermalConnection(center.getThermalLoad(), neighbors[i].getThermalLoad()));
        }

        // 3 hot neighbors (+600 C rel), 3 cold neighbors (-100 C rel), center starts at 0 C rel
        final double hotInit = 600.0;
        final double coldInit = -100.0;
        for (int i = 0; i < 3; i++) {
            neighbors[i].setTemperatureRelC(hotInit);
        }
        for (int i = 3; i < 6; i++) {
            neighbors[i].setTemperatureRelC(coldInit);
        }

        for (int tick = 0; tick < 250; tick++) {
            sim.step();

            double tCenter = center.getTemperatureRelC();
            assertTrue(Double.isFinite(tCenter), "Center temperature must remain finite at tick " + tick);
            assertTrue(tCenter >= coldInit - 1e-6 && tCenter <= hotInit + 1e-6,
                    "Center temperature must stay within initial extrema bounds at tick " + tick + ": " + tCenter);

            for (int i = 0; i < 6; i++) {
                double tNeighbor = neighbors[i].getTemperatureRelC();
                assertTrue(Double.isFinite(tNeighbor), "Neighbor " + i + " temp must remain finite at tick " + tick);
                assertTrue(tNeighbor >= coldInit - 1e-6 && tNeighbor <= hotInit + 1e-6,
                        "Neighbor " + i + " temp out of bounds at tick " + tick + ": " + tNeighbor);
            }
        }

        // After 250 ticks (12.5 s), all 7 nodes should have equilibrated closely and decayed slightly toward ambient
        double tCenterFinal = center.getTemperatureRelC();
        assertTrue(tCenterFinal > 100.0 && tCenterFinal < 260.0,
                "Expected equilibrated positive temperature below 250 C mean, got " + tCenterFinal);
        for (int i = 0; i < 6; i++) {
            assertEquals(tCenterFinal, neighbors[i].getTemperatureRelC(), 2.0,
                    "All 6 neighbors should converge to center temperature");
        }
        assertFalse(center.isDestroyed(), "Junction within thermal limits must not trigger watchdog");
    }

    @Test
    void fuelCombustionConservesEnergyAndNeverGoesNegative() {
        Simulator sim = newProductionSimulator();
        HeatFurnaceCore furnace = new HeatFurnaceCore(() -> 1.0);
        furnace.attachToSimulator(sim);

        // Insulate and use max combustion chambers for fast complete burn-out while exercising buffer -> active transfer
        assertFalse(furnace.applyThermalInsulation(0.5, 900.0));
        furnace.setCombustionChamberCount(HeatFurnaceCore.MAX_COMBUSTION_CHAMBERS);
        furnace.setTakeFuel(true);
        furnace.setGain(1.0);

        final double initialFuelJ = HeatFurnaceCore.COAL_ENERGY_REFERENCE_J; // 80,000 J (> 53,333.33 J active cap)
        assertTrue(furnace.feedFuelEnergyJ(initialFuelJ));
        assertTrue(furnace.getCombustibleBufferJ() > 0.0,
                "80 kJ coal should spill excess energy into combustibleBufferJ");

        double integratedEnergyJ = 0.0;
        int ticks = 0;
        final int maxTicks = 4000;

        while (ticks < maxTicks) {
            sim.step();
            ticks++;

            double powerW = furnace.getLastPowerW();
            double activeJ = furnace.getCombustibleEnergyJ();
            double bufferJ = furnace.getCombustibleBufferJ();

            assertTrue(Double.isFinite(powerW) && powerW >= 0.0,
                    "Power must be finite and non-negative at tick " + ticks);
            assertTrue(Double.isFinite(activeJ) && activeJ >= 0.0,
                    "Active fuel must be finite and non-negative at tick " + ticks);
            assertTrue(Double.isFinite(bufferJ) && bufferJ >= 0.0,
                    "Buffer fuel must be finite and non-negative at tick " + ticks);

            integratedEnergyJ += powerW * TICK_DT;

            double totalAccountedJ = integratedEnergyJ + activeJ + bufferJ;
            assertEquals(initialFuelJ, totalAccountedJ, 1e-4,
                    "Energy conservation violated at tick " + ticks);

            if (activeJ + bufferJ < 1e-2) {
                break;
            }
        }

        assertTrue(ticks < maxTicks, "Fuel should deplete within " + maxTicks + " ticks");
        assertEquals(initialFuelJ, integratedEnergyJ, 0.05,
                "Integrated combustion energy must match fed fuel energy");
        assertEquals(0.0, furnace.getCombustibleBufferJ(), 1e-9);
        assertFalse(furnace.isLit(), "Furnace should no longer be lit after fuel depletion");
    }

    @Test
    void onOffRegulatorsRespectHysteresisThresholdsWithoutDeadbandChatter() {
        verifyOnOffHysteresis(RegulatorSpec.ON_OFF_1, 300.0, 2.5);
        verifyOnOffHysteresis(RegulatorSpec.ON_OFF_10, 300.0, 25.0);
    }

    private void verifyOnOffHysteresis(RegulatorSpec spec, double targetC, double expectedHalfHystC) {
        Simulator sim = newProductionSimulator();
        HeatFurnaceCore furnace = new HeatFurnaceCore(() -> 1.0);
        furnace.attachToSimulator(sim);
        furnace.setRegulatorSpec(spec);
        furnace.setTargetTempRelC(targetC);

        double lowerThreshold = targetC - expectedHalfHystC;
        double upperThreshold = targetC + expectedHalfHystC;

        // 1. Below lower threshold -> switches to GAIN_MAX (1.0)
        furnace.setTemperatureRelC(lowerThreshold - 1.0);
        sim.step();
        assertEquals(HeatFurnaceCore.GAIN_MAX, furnace.getGain(), 1e-9,
                spec + " should switch to MAX gain below lower threshold");

        // 2. Inside deadband while rising -> must hold GAIN_MAX without chatter
        double[] deadbandPoints = {
                lowerThreshold + 0.5,
                targetC,
                upperThreshold - 0.5
        };
        for (double temp : deadbandPoints) {
            furnace.setTemperatureRelC(temp);
            sim.step();
            assertEquals(HeatFurnaceCore.GAIN_MAX, furnace.getGain(), 1e-9,
                    spec + " must hold MAX gain inside deadband at " + temp + " C");
        }

        // 3. Above upper threshold -> switches to GAIN_MIN (0.1)
        furnace.setTemperatureRelC(upperThreshold + 1.0);
        sim.step();
        assertEquals(HeatFurnaceCore.GAIN_MIN, furnace.getGain(), 1e-9,
                spec + " should switch to MIN gain above upper threshold");

        // 4. Inside deadband while falling -> must hold GAIN_MIN without chatter
        for (int i = deadbandPoints.length - 1; i >= 0; i--) {
            double temp = deadbandPoints[i];
            furnace.setTemperatureRelC(temp);
            sim.step();
            assertEquals(HeatFurnaceCore.GAIN_MIN, furnace.getGain(), 1e-9,
                    spec + " must hold MIN gain inside deadband at " + temp + " C");
        }

        // 5. Back below lower threshold -> switches back to GAIN_MAX
        furnace.setTemperatureRelC(lowerThreshold - 1.0);
        sim.step();
        assertEquals(HeatFurnaceCore.GAIN_MAX, furnace.getGain(), 1e-9,
                spec + " should switch back to MAX gain below lower threshold");
    }

    @Test
    void cryogenicColdLimitsTriggerWatchdogDestruction() {
        Simulator sim = newProductionSimulator();
        ThermalCableCore safeCable = new ThermalCableCore(() -> 1.0);
        HeatFurnaceCore safeFurnace = new HeatFurnaceCore(() -> 1.0);
        ThermalCableCore coldCable = new ThermalCableCore(() -> 1.0);
        HeatFurnaceCore coldFurnace = new HeatFurnaceCore(() -> 1.0);

        AtomicInteger safeCableHits = new AtomicInteger();
        AtomicInteger safeFurnaceHits = new AtomicInteger();
        AtomicInteger coldCableHits = new AtomicInteger();
        AtomicInteger coldFurnaceHits = new AtomicInteger();

        safeCable.setDestructible(countingDestructible(safeCableHits, "safe-cable"));
        safeFurnace.setDestructible(countingDestructible(safeFurnaceHits, "safe-furnace"));
        coldCable.setDestructible(countingDestructible(coldCableHits, "cold-cable"));
        coldFurnace.setDestructible(countingDestructible(coldFurnaceHits, "cold-furnace"));

        safeCable.attachToSimulator(sim);
        safeFurnace.attachToSimulator(sim);
        coldCable.attachToSimulator(sim);
        coldFurnace.attachToSimulator(sim);

        for (int tick = 0; tick < 300; tick++) {
            // Just inside cool limits -> must never destruct
            safeCable.setTemperatureRelC(ThermalCableCore.COOL_LIMIT_REL_C + 1.0);
            safeFurnace.setTemperatureRelC(HeatFurnaceCore.COOL_LIMIT_REL_C + 1.0);

            // 100 C below cool limits -> must destruct
            coldCable.setTemperatureRelC(ThermalCableCore.COOL_LIMIT_REL_C - 100.0);
            coldFurnace.setTemperatureRelC(HeatFurnaceCore.COOL_LIMIT_REL_C - 100.0);

            sim.step();
        }

        assertFalse(safeCable.isDestroyed(), "Cable at -199 C rel must stay intact");
        assertFalse(safeFurnace.isDestroyed(), "Furnace at -99 C rel must stay intact");
        assertEquals(0, safeCableHits.get());
        assertEquals(0, safeFurnaceHits.get());

        assertTrue(coldCable.isDestroyed(), "Cable below -200 C rel must trigger cryogenic destruction");
        assertTrue(coldFurnace.isDestroyed(), "Furnace below -100 C rel must trigger cryogenic destruction");
        assertEquals(1, coldCableHits.get(), "Cable destructible should fire exactly once");
        assertEquals(1, coldFurnaceHits.get(), "Furnace destructible should fire exactly once");
    }

    @Test
    void defensiveGuardsRejectInvalidInputsAndClampRanges() {
        HeatFurnaceCore furnace = new HeatFurnaceCore(() -> 1.0);
        ThermalCableCore cable = new ThermalCableCore(() -> 1.0);

        // Fuel guards
        furnace.setTakeFuel(true);
        assertEquals(0.0, HeatFurnaceCore.getFuelEnergyJ(0), 1e-9);
        assertEquals(0.0, HeatFurnaceCore.getFuelEnergyJ(-100), 1e-9);
        assertFalse(furnace.feedFuelEnergyJ(0.0));
        assertFalse(furnace.feedFuelEnergyJ(-1000.0));
        assertFalse(furnace.feedFuelEnergyJ(Double.NaN));
        assertFalse(furnace.feedFuelEnergyJ(Double.POSITIVE_INFINITY));
        assertFalse(furnace.feedFuelEnergyJ(Double.NEGATIVE_INFINITY));
        assertEquals(0.0, furnace.getCombustibleEnergyJ(), 1e-9);
        assertEquals(0.0, furnace.getCombustibleBufferJ(), 1e-9);

        furnace.setCombustibleEnergyJ(Double.NaN);
        furnace.setCombustibleEnergyJ(Double.POSITIVE_INFINITY);
        furnace.setCombustibleEnergyJ(-50.0);
        assertEquals(0.0, furnace.getCombustibleEnergyJ(), 1e-9);
        furnace.setCombustibleEnergyJ(HeatFurnaceCore.NOMINAL_COMBUSTIBLE_ENERGY_J * 5.0);
        assertEquals(HeatFurnaceCore.NOMINAL_COMBUSTIBLE_ENERGY_J, furnace.getCombustibleEnergyJ(), 1e-9);

        furnace.setCombustibleBufferJ(Double.NaN);
        furnace.setCombustibleBufferJ(Double.NEGATIVE_INFINITY);
        furnace.setCombustibleBufferJ(-10.0);
        assertEquals(0.0, furnace.getCombustibleBufferJ(), 1e-9);

        // setGain clamping [0.1, 1.0] & non-finite rejection
        furnace.setGain(0.55);
        assertEquals(0.55, furnace.getGain(), 1e-9);
        furnace.setGain(Double.NaN);
        furnace.setGain(Double.POSITIVE_INFINITY);
        furnace.setGain(Double.NEGATIVE_INFINITY);
        assertEquals(0.55, furnace.getGain(), 1e-9, "Non-finite gain must be ignored");
        furnace.setGain(-2.0);
        assertEquals(HeatFurnaceCore.GAIN_MIN, furnace.getGain(), 1e-9);
        furnace.setGain(5.0);
        assertEquals(HeatFurnaceCore.GAIN_MAX, furnace.getGain(), 1e-9);

        // setTargetTempRelC clamping [0, 750] & non-finite rejection
        furnace.setTargetTempRelC(420.0);
        assertEquals(420.0, furnace.getTargetTempRelC(), 1e-9);
        furnace.setTargetTempRelC(Double.NaN);
        furnace.setTargetTempRelC(Double.POSITIVE_INFINITY);
        furnace.setTargetTempRelC(Double.NEGATIVE_INFINITY);
        assertEquals(420.0, furnace.getTargetTempRelC(), 1e-9, "Non-finite target temp must be ignored");
        furnace.setTargetTempRelC(-100.0);
        assertEquals(HeatFurnaceCore.MIN_TARGET_TEMP_REL_C, furnace.getTargetTempRelC(), 1e-9);
        furnace.setTargetTempRelC(1500.0);
        assertEquals(HeatFurnaceCore.MAX_TARGET_TEMP_REL_C, furnace.getTargetTempRelC(), 1e-9);

        // setTemperatureRelC non-finite rejection
        furnace.setTemperatureRelC(123.0);
        furnace.setTemperatureRelC(Double.NaN);
        furnace.setTemperatureRelC(Double.POSITIVE_INFINITY);
        assertEquals(123.0, furnace.getTemperatureRelC(), 1e-9);

        cable.setTemperatureRelC(77.0);
        cable.setTemperatureRelC(Double.NaN);
        cable.setTemperatureRelC(Double.NEGATIVE_INFINITY);
        assertEquals(77.0, cable.getTemperatureRelC(), 1e-9);

        // applyThermalInsulation invalid conductionFactor guards
        double baseRp = HeatFurnaceCore.BASE_THERMAL_RP;
        assertFalse(furnace.applyThermalInsulation(0.5, 500.0));
        assertEquals(baseRp / 0.5, furnace.getThermalLoad().Rp, 1e-9);

        for (double invalidFactor : new double[]{0.0, -0.5, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 1.0, 1.5}) {
            assertFalse(furnace.applyThermalInsulation(invalidFactor, 500.0),
                    "Invalid conductionFactor " + invalidFactor + " must return false");
            assertEquals(baseRp, furnace.getThermalLoad().Rp, 1e-9,
                    "Invalid conductionFactor " + invalidFactor + " must reset Rp to BASE_THERMAL_RP");
        }
    }

    @Test
    void repeatedAttachDetachAndExternalControlWithFloatingCmdPort() {
        Simulator sim1 = newProductionSimulator();
        Simulator sim2 = newProductionSimulator();
        HeatFurnaceCore furnace = new HeatFurnaceCore(() -> 1.0);
        ThermalCableCore cable = new ThermalCableCore(() -> 1.0);

        // Null-safe attach/detach before registration
        assertDoesNotThrow(() -> furnace.attachToSimulator(null));
        assertDoesNotThrow(() -> furnace.detachFromSimulator(null));
        assertDoesNotThrow(() -> cable.attachToSimulator(null));
        assertDoesNotThrow(() -> cable.detachFromSimulator(null));

        // Repeated attach to same simulator must be idempotent (no duplicate thermal step)
        furnace.attachToSimulator(sim1);
        furnace.attachToSimulator(sim1);
        cable.attachToSimulator(sim1);
        cable.attachToSimulator(sim1);

        furnace.setTakeFuel(true);
        furnace.setGain(1.0);
        assertTrue(furnace.feedFuelEnergyJ(10_000.0));
        double expectedSingleStepBurn = furnace.computeCurrentPowerW() * TICK_DT;
        sim1.step();
        assertEquals(10_000.0 - expectedSingleStepBurn, furnace.getCombustibleEnergyJ(), 1e-6,
                "Repeated attachToSimulator must not duplicate thermal process execution");

        // Re-attaching to a second simulator detaches from sim1 cleanly
        furnace.attachToSimulator(sim2);
        cable.attachToSimulator(sim2);
        assertFalse(sim1.isRegistered(furnace.getElectricalCmdLoad()));
        assertTrue(sim2.isRegistered(furnace.getElectricalCmdLoad()));
        assertDoesNotThrow(sim1::step);

        // ControlExternal toggling resets targetTempRelC and handles floating cmd port without MNA singularity
        furnace.setTargetTempRelC(450.0);
        assertEquals(450.0, furnace.getTargetTempRelC(), 1e-9);

        furnace.setControlExternal(true);
        assertEquals(0.0, furnace.getTargetTempRelC(), 1e-9,
                "Enabling external control must reset targetTempRelC to 0");

        for (int tick = 0; tick < 20; tick++) {
            assertDoesNotThrow(sim2::step);
            double cmdV = furnace.getElectricalCmdLoad().getVoltage();
            assertTrue(Double.isFinite(cmdV), "Floating external cmd port must remain finite (no MNA singularity)");
            assertEquals(0.0, cmdV, 1e-6, "Pull-down resistor must hold floating cmd port at 0 V");
            assertFalse(furnace.isTakeFuel(), "0 V external signal must disable takeFuel");
            assertEquals(HeatFurnaceCore.GAIN_MIN, furnace.getGain(), 1e-9,
                    "0 V external signal must clamp gain to GAIN_MIN");
        }

        // Disabling external control returns control to manual mode
        furnace.setControlExternal(false);
        furnace.setGain(0.75);
        furnace.setTakeFuel(true);
        sim2.step();
        assertTrue(furnace.isTakeFuel());
        assertEquals(0.75, furnace.getGain(), 1e-9);

        // Repeated detach is safe
        furnace.detachFromSimulator(sim2);
        furnace.detachFromSimulator(sim2);
        cable.detachFromSimulator(sim2);
        cable.detachFromSimulator(null);
        assertFalse(sim2.isRegistered(furnace.getElectricalCmdLoad()));
        assertDoesNotThrow(sim2::step);
    }
}
