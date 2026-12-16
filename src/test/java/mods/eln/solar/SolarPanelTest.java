package mods.eln.solar;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SolarPanelTest {
    private static final double DT = 0.05;

    @Test
    void solarAlphaAndDayNightCycle() {
        // Noon: celestialAngle = 0 -> solarAlpha = PI/2
        assertEquals(Math.PI / 2.0, SolarPanelCore.computeSolarAlpha(0.0), 1.0e-9);
        // Sunset: celestialAngle = PI/2 -> solarAlpha = PI
        assertEquals(Math.PI, SolarPanelCore.computeSolarAlpha(Math.PI / 2.0), 1.0e-9);
        // Midnight: celestialAngle = PI -> solarAlpha = 3*PI/2
        assertEquals(Math.PI * 1.5, SolarPanelCore.computeSolarAlpha(Math.PI), 1.0e-9);
        // Sunrise: celestialAngle = 3*PI/2 -> solarAlpha = 0
        assertEquals(0.0, SolarPanelCore.computeSolarAlpha(Math.PI * 1.5), 1.0e-9);

        SolarPanelCore core = new SolarPanelCore(SolarPanelTier.SMALL);
        core.updateSolar(Math.PI / 2.0, false, false, 1.0);
        assertEquals(SolarPanelTier.SMALL.electricalPmax, core.getPower(), 1.0e-6);

        // Nighttime (>= PI) produces 0 W
        core.updateSolar(Math.PI, false, false, 1.0);
        assertEquals(0.0, core.getPower(), 1.0e-9);
        core.updateSolar(Math.PI * 1.5, false, false, 1.0);
        assertEquals(0.0, core.getPower(), 1.0e-9);
    }

    @Test
    void rainThunderAndSkyObstructionReducePower() {
        SolarPanelCore core = new SolarPanelCore(SolarPanelTier.SMALL);
        double noon = Math.PI / 2.0;

        core.updateSolar(noon, true, false, 1.0);
        assertEquals(65.0 * 0.5, core.getPower(), 1.0e-6);

        core.updateSolar(noon, true, true, 1.0);
        assertEquals(65.0 * 0.25, core.getPower(), 1.0e-6);

        core.updateSolar(noon, false, false, 0.5);
        assertEquals(65.0 * 0.5, core.getPower(), 1.0e-6);

        core.updateSolar(noon, false, false, 0.0);
        assertEquals(0.0, core.getPower(), 1.0e-9);
    }

    @Test
    void solarTrackerAutoAimsAndClampsToTierLimits() {
        SolarPanelCore fixed = new SolarPanelCore(SolarPanelTier.SMALL);
        SolarPanelCore rotating = new SolarPanelCore(SolarPanelTier.SMALL_ROTATING);
        rotating.setHasTracker(true);

        // Morning sun at 45 deg (PI/4): fixed horizontal loses cos(45 deg), rotating aims at PI/4 -> 100%
        double morning = Math.PI / 4.0;
        fixed.updateSolar(morning, false, false, 1.0);
        rotating.updateSolar(morning, false, false, 1.0);

        assertEquals(Math.PI / 4.0, rotating.getPanelAlpha(), 1.0e-6);
        assertEquals(65.0, rotating.getPower(), 1.0e-6);
        assertEquals(65.0 * Math.cos(Math.PI / 4.0), fixed.getPower(), 1.0e-6);
        assertTrue(rotating.getPower() > fixed.getPower());

        // Very low sun at 10 deg: SMALL_ROTATING clamps to alphaMin = PI/4 (45 deg)
        double veryLow = Math.toRadians(10.0);
        rotating.updateSolar(veryLow, false, false, 1.0);
        assertEquals(SolarPanelTier.SMALL_ROTATING.alphaMin, rotating.getPanelAlpha(), 1.0e-6);
    }

    @Test
    void deliversPowerThroughSimulatorAndPowerSourceBipole() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        SolarPanelCore core = new SolarPanelCore(SolarPanelTier.SMALL);
        core.attachToSimulator(sim);
        core.updateSolar(Math.PI / 2.0, false, false, 1.0);

        // Connect a 2.0 ohm load between positiveLoad and negativeLoad (negativeLoad grounded via low resistor)
        ElectricalLoad loadPos = new ElectricalLoad();
        ElectricalLoad loadNeg = new ElectricalLoad();
        loadPos.setSerialResistance(0.01);
        loadNeg.setSerialResistance(0.01);
        Resistor loadResistor = new Resistor(loadPos, loadNeg);
        loadResistor.setResistance(2.0);
        Resistor groundTie = new Resistor(loadNeg, null);
        groundTie.setResistance(0.001);

        sim.addElectricalLoad(loadPos);
        sim.addElectricalLoad(loadNeg);
        sim.addElectricalComponent(loadResistor);
        sim.addElectricalComponent(groundTie);
        sim.addElectricalComponent(new ElectricalConnection(core.getPositiveLoad(), loadPos));
        sim.addElectricalComponent(new ElectricalConnection(core.getNegativeLoad(), loadNeg));

        for (int i = 0; i < 5; i++) {
            sim.step();
        }

        double voltage = core.getVoltage();
        double current = core.getCurrent();
        double deliveredPower = loadResistor.getPower();

        assertTrue(voltage > 10.0 && voltage <= SolarPanelTier.SMALL.electricalUmax + 1.0e-3,
                "Expected voltage in valid range, got " + voltage);
        assertTrue(current > 1.0, "Expected positive current into load, got " + current);
        assertEquals(65.0, deliveredPower, 2.0);

        // Nighttime drops delivered power to ~0 W
        core.updateSolar(Math.PI * 1.25, false, false, 1.0);
        for (int i = 0; i < 5; i++) {
            sim.step();
        }
        assertEquals(0.0, loadResistor.getPower(), 1.0e-4);

        core.detachFromSimulator(sim);
        sim.stop();
    }

    @Test
    void big2x3PanelTierSpecsAndTimerStep() {
        SolarPanelCore big = new SolarPanelCore(SolarPanelTier.BIG_2X3_ROTATING);
        assertEquals(118.0, big.getTier().electricalUmax, 1.0e-6);
        assertEquals(520.0, big.getTier().electricalPmax, 1.0e-6);
        assertTrue(big.getTier().multiblock);
        assertTrue(big.getTier().canRotate);

        // First step fires immediately (timeCounter starts at 0), then waits 0.1..0.2 s
        assertTrue(big.stepTimer(0.05, 0.5));
        assertFalse(big.stepTimer(0.05, 0.5));
        assertTrue(big.stepTimer(0.10, 0.5));
    }

    @Test
    void allFourTiersMatch1710Specs() {
        double lvSolarU = 59.0;
        double basePower = 65.0;
        double dropFactor = 0.01;

        assertEquals(lvSolarU / 4.0, SolarPanelTier.SMALL.electricalUmax, 1.0e-9);
        assertEquals(basePower, SolarPanelTier.SMALL.electricalPmax, 1.0e-9);
        assertEquals(Math.PI / 2.0, SolarPanelTier.SMALL.alphaMin, 1.0e-9);
        assertEquals(Math.PI / 2.0, SolarPanelTier.SMALL.alphaMax, 1.0e-9);
        assertFalse(SolarPanelTier.SMALL.canRotate);
        assertFalse(SolarPanelTier.SMALL.multiblock);

        assertEquals(lvSolarU / 4.0, SolarPanelTier.SMALL_ROTATING.electricalUmax, 1.0e-9);
        assertEquals(basePower, SolarPanelTier.SMALL_ROTATING.electricalPmax, 1.0e-9);
        assertEquals(Math.PI / 4.0, SolarPanelTier.SMALL_ROTATING.alphaMin, 1.0e-9);
        assertEquals(Math.PI * 3.0 / 4.0, SolarPanelTier.SMALL_ROTATING.alphaMax, 1.0e-9);
        assertTrue(SolarPanelTier.SMALL_ROTATING.canRotate);
        assertFalse(SolarPanelTier.SMALL_ROTATING.multiblock);

        assertEquals(lvSolarU * 2.0, SolarPanelTier.BIG_2X3.electricalUmax, 1.0e-9);
        assertEquals(basePower * 8.0, SolarPanelTier.BIG_2X3.electricalPmax, 1.0e-9);
        assertEquals(Math.PI / 2.0, SolarPanelTier.BIG_2X3.alphaMin, 1.0e-9);
        assertEquals(Math.PI / 2.0, SolarPanelTier.BIG_2X3.alphaMax, 1.0e-9);
        assertFalse(SolarPanelTier.BIG_2X3.canRotate);
        assertTrue(SolarPanelTier.BIG_2X3.multiblock);

        assertEquals(lvSolarU * 2.0, SolarPanelTier.BIG_2X3_ROTATING.electricalUmax, 1.0e-9);
        assertEquals(basePower * 8.0, SolarPanelTier.BIG_2X3_ROTATING.electricalPmax, 1.0e-9);
        assertEquals(Math.PI * 3.0 / 8.0, SolarPanelTier.BIG_2X3_ROTATING.alphaMin, 1.0e-9);
        assertEquals(Math.PI * 5.0 / 8.0, SolarPanelTier.BIG_2X3_ROTATING.alphaMax, 1.0e-9);
        assertTrue(SolarPanelTier.BIG_2X3_ROTATING.canRotate);
        assertTrue(SolarPanelTier.BIG_2X3_ROTATING.multiblock);

        for (SolarPanelTier tier : SolarPanelTier.values()) {
            double expectedRs = tier.electricalUmax * tier.electricalUmax * dropFactor / tier.electricalPmax / 2.0;
            double expectedImax = tier.electricalPmax / tier.electricalUmax * 1.5;
            assertEquals(expectedRs, tier.serialResistance, 1.0e-12);
            assertEquals(expectedImax, tier.maxCurrent, 1.0e-12);
        }
    }

    @Test
    void manualPanelAlphaClampsAndHandlesReverseAngle() {
        SolarPanelCore rotating = new SolarPanelCore(SolarPanelTier.SMALL_ROTATING);
        rotating.setHasTracker(false);

        // Clamping below alphaMin and above alphaMax
        rotating.setPanelAlpha(0.0);
        assertEquals(SolarPanelTier.SMALL_ROTATING.alphaMin, rotating.getPanelAlpha(), 1.0e-9);

        rotating.setPanelAlpha(Math.PI);
        assertEquals(SolarPanelTier.SMALL_ROTATING.alphaMax, rotating.getPanelAlpha(), 1.0e-9);

        // Panel tilted toward west (3*PI/4 = 135 deg) while sun is low in east (0.1 rad -> cos < 0)
        rotating.setPanelAlpha(SolarPanelTier.SMALL_ROTATING.alphaMax);
        rotating.updateSolar(0.1, false, false, 1.0);
        assertEquals(0.0, rotating.getPower(), 1.0e-9);
    }

    @Test
    void powerSourceRespectsOpenCircuitVoltageAndShortCircuitCurrent() {
        // Open-circuit (high impedance load): voltage must stay <= electricalUmax
        Simulator ocSim = new Simulator(DT, DT, 1, DT);
        ocSim.init();
        SolarPanelCore ocCore = new SolarPanelCore(SolarPanelTier.SMALL);
        ocCore.attachToSimulator(ocSim);
        ocCore.updateSolar(Math.PI / 2.0, false, false, 1.0);

        ElectricalLoad ocLoad = new ElectricalLoad();
        ocLoad.setSerialResistance(0.01);
        Resistor openR = new Resistor(ocLoad, null);
        openR.setResistance(1.0e6);
        Resistor negTie = new Resistor(ocCore.getNegativeLoad(), null);
        negTie.setResistance(0.001);
        ocSim.addElectricalLoad(ocLoad);
        ocSim.addElectricalComponent(openR);
        ocSim.addElectricalComponent(negTie);
        ocSim.addElectricalComponent(new ElectricalConnection(ocCore.getPositiveLoad(), ocLoad));

        for (int i = 0; i < 5; i++) {
            ocSim.step();
        }
        assertTrue(ocCore.getVoltage() <= SolarPanelTier.SMALL.electricalUmax + 1.0e-3,
                "Open-circuit voltage exceeded Umax: " + ocCore.getVoltage());
        assertTrue(ocCore.getVoltage() > 0.0);
        ocCore.detachFromSimulator(ocSim);
        ocSim.stop();

        // Near short-circuit (very low load resistance): current must stay <= maxCurrent
        Simulator scSim = new Simulator(DT, DT, 1, DT);
        scSim.init();
        SolarPanelCore scCore = new SolarPanelCore(SolarPanelTier.SMALL);
        scCore.attachToSimulator(scSim);
        scCore.updateSolar(Math.PI / 2.0, false, false, 1.0);

        ElectricalLoad scPos = new ElectricalLoad();
        ElectricalLoad scNeg = new ElectricalLoad();
        scPos.setSerialResistance(0.01);
        scNeg.setSerialResistance(0.01);
        Resistor shortR = new Resistor(scPos, scNeg);
        shortR.setResistance(0.05);
        Resistor scGround = new Resistor(scNeg, null);
        scGround.setResistance(0.001);
        scSim.addElectricalLoad(scPos);
        scSim.addElectricalLoad(scNeg);
        scSim.addElectricalComponent(shortR);
        scSim.addElectricalComponent(scGround);
        scSim.addElectricalComponent(new ElectricalConnection(scCore.getPositiveLoad(), scPos));
        scSim.addElectricalComponent(new ElectricalConnection(scCore.getNegativeLoad(), scNeg));

        for (int i = 0; i < 5; i++) {
            scSim.step();
        }
        assertTrue(scCore.getCurrent() <= SolarPanelTier.SMALL.maxCurrent + 1.0e-3,
                "Short-circuit current exceeded maxCurrent: " + scCore.getCurrent());
        assertTrue(scCore.getCurrent() > 0.0);
        scCore.detachFromSimulator(scSim);
        scSim.stop();
    }

    @Test
    void detachFromSimulatorLeavesNoDanglingProcesses() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        SolarPanelCore core = new SolarPanelCore(SolarPanelTier.SMALL_ROTATING);
        core.attachToSimulator(sim);
        core.updateSolar(Math.PI / 2.0, false, false, 1.0);
        sim.step();

        core.detachFromSimulator(sim);
        assertDoesNotThrow(() -> {
            for (int i = 0; i < 5; i++) {
                sim.step();
            }
        });
        sim.stop();
    }
}
