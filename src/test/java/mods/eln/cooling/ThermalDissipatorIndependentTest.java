package mods.eln.cooling;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalConnection;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.VoltageSource;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent QA test suite for {@link ThermalDissipatorCore} and directional thermal routing.
 * Covers edge cases, invalid inputs, steady-state thermal physics, oversampling invariance,
 * watchdog limits, and simulator lifecycle contracts.
 */
class ThermalDissipatorIndependentTest {

    private static Simulator createProdSimulator() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        return sim;
    }

    private static Simulator createFineElectricalSimulator() {
        Simulator sim = new Simulator(0.05, 0.001, 50, 0.0025);
        sim.init();
        return sim;
    }

    private static IDestructible countingDestructible(AtomicInteger counter) {
        return new IDestructible() {
            @Override
            public void destruct() {
                counter.incrementAndGet();
            }

            @Override
            public String describe() {
                return "IndependentTestDissipator";
            }
        };
    }

    @Test
    void coreHasNoMinecraftOrForgeDependencies() {
        Class<?> coreClass = ThermalDissipatorCore.class;
        for (Field field : coreClass.getDeclaredFields()) {
            String typeName = field.getType().getName();
            assertFalse(typeName.startsWith("net.minecraft.") || typeName.startsWith("net.minecraftforge."),
                    "Core field " + field.getName() + " must not depend on MC/Forge: " + typeName);
        }
        for (Constructor<?> ctor : coreClass.getDeclaredConstructors()) {
            for (Class<?> param : ctor.getParameterTypes()) {
                String typeName = param.getName();
                assertFalse(typeName.startsWith("net.minecraft.") || typeName.startsWith("net.minecraftforge."),
                        "Core constructor parameter must not depend on MC/Forge: " + typeName);
            }
        }
        for (Method method : coreClass.getDeclaredMethods()) {
            String returnType = method.getReturnType().getName();
            assertFalse(returnType.startsWith("net.minecraft.") || returnType.startsWith("net.minecraftforge."),
                    "Core method " + method.getName() + " return type must not depend on MC/Forge: " + returnType);
            for (Class<?> param : method.getParameterTypes()) {
                String typeName = param.getName();
                assertFalse(typeName.startsWith("net.minecraft.") || typeName.startsWith("net.minecraftforge."),
                        "Core method " + method.getName() + " param must not depend on MC/Forge: " + typeName);
            }
        }
    }

    @Test
    void invalidInputsAndNullHandlingAreSafe() {
        assertThrows(NullPointerException.class, () -> new ThermalDissipatorCore(null));

        ThermalDissipatorCore passive = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.PASSIVE, () -> 1.0);
        assertNull(passive.getElectricalLoad());
        assertNull(passive.getPowerResistor());
        assertEquals(0.0, passive.getVoltage(), 1e-12);
        assertEquals(0.0, passive.getCurrent(), 1e-12);
        assertEquals(0.0, passive.getElectricalPower(), 1e-12);
        assertEquals(0.0, passive.getPoweredFactor(), 1e-12);
        assertTrue(passive.getThermalLoad().isSlow(), "ThermalLoad must be slow for world thermal network");

        assertDoesNotThrow(() -> passive.attachToSimulator(null));
        assertDoesNotThrow(() -> passive.detachFromSimulator(null));

        passive.setTemperatureCelsius(42.5);
        passive.setTemperatureCelsius(Double.NaN);
        passive.setTemperatureCelsius(Double.POSITIVE_INFINITY);
        passive.setTemperatureCelsius(Double.NEGATIVE_INFINITY);
        assertEquals(42.5, passive.getTemperatureCelsius(), 1e-9,
                "Non-finite temperatures must be ignored");
    }

    @Test
    void attachIdempotencyAndSimulatorMigration() {
        Simulator sim1 = createProdSimulator();
        Simulator sim2 = createProdSimulator();
        ThermalDissipatorCore active = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.ACTIVE, () -> 1.0);

        assertTrue(active.getThermalLoad().isSlow(), "Active ThermalLoad must also be slow");

        active.attachToSimulator(sim1);
        active.attachToSimulator(sim1); // idempotent
        assertTrue(sim1.isRegistered(active.getElectricalLoad()));

        // Re-attaching to sim2 must detach from sim1 first
        active.attachToSimulator(sim2);
        assertFalse(sim1.isRegistered(active.getElectricalLoad()));
        assertTrue(sim2.isRegistered(active.getElectricalLoad()));

        active.detachFromSimulator(sim2);
        assertFalse(sim2.isRegistered(active.getElectricalLoad()));

        assertDoesNotThrow(() -> {
            for (int i = 0; i < 10; i++) {
                sim1.step();
                sim2.step();
            }
        });
    }

    @Test
    void passiveSteadyStateTemperatureMatchesTheoryAndIsInvariantAcrossSimulators() {
        double inputPowerW = 250.0;
        double expectedSteadyTempRelC = inputPowerW * ThermalDissipatorCore.PASSIVE_THERMAL_RP; // 30.0 C

        Simulator prodSim = createProdSimulator();
        ThermalDissipatorCore prodPassive = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.PASSIVE, () -> 1.0);
        prodPassive.attachToSimulator(prodSim);
        prodSim.addThermalSlowProcess(dt -> prodPassive.getThermalLoad().movePowerTo(inputPowerW));

        Simulator fineSim = createFineElectricalSimulator();
        ThermalDissipatorCore finePassive = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.PASSIVE, () -> 1.0);
        finePassive.attachToSimulator(fineSim);
        fineSim.addThermalSlowProcess(dt -> finePassive.getThermalLoad().movePowerTo(inputPowerW));

        // 2000 ticks = 100 s = 10 * tau
        for (int i = 0; i < 2000; i++) {
            prodSim.step();
            fineSim.step();
        }

        assertEquals(expectedSteadyTempRelC, prodPassive.getTemperatureCelsius(), 0.25,
                "Passive steady-state temperature should match P * Rp");
        assertEquals(prodPassive.getTemperatureCelsius(), finePassive.getTemperatureCelsius(), 1e-6,
                "Passive thermal dynamics must be invariant across electricalPeriod/overSampling");
        assertFalse(prodPassive.isDestroyed());
    }

    @Test
    void activeSteadyStateMatchesTheoryAt50VAndIsInvariantAcrossSimulators() {
        double inputPowerW = 1000.0;

        Simulator prodSim = createProdSimulator();
        ThermalDissipatorCore prodActive = attachPoweredActive(prodSim, 50.0, inputPowerW);

        Simulator fineSim = createFineElectricalSimulator();
        ThermalDissipatorCore fineActive = attachPoweredActive(fineSim, 50.0, inputPowerW);

        // 2000 ticks = 100 s = 10 * tau
        for (int i = 0; i < 2000; i++) {
            prodSim.step();
            fineSim.step();
        }

        double expectedSteady = inputPowerW * prodActive.getEffectiveRp();
        assertEquals(30.0, expectedSteady, 0.1,
                "At ~50V, 1000W should stabilize near 30C relative to ambient");
        assertEquals(expectedSteady, prodActive.getTemperatureCelsius(), 0.25);
        assertEquals(prodActive.getTemperatureCelsius(), fineActive.getTemperatureCelsius(), 1e-4,
                "Active cooling must be invariant between (0.05, 0.05, 50, 0.0025) and (0.05, 0.001, 50, 0.0025)");
        assertEquals(prodActive.getPoweredFactor(), fineActive.getPoweredFactor(), 1e-6);
        assertFalse(prodActive.isDestroyed());
    }

    @Test
    void activeWithoutPowerOverheatsAndTripsThermalWatchdogUnder1000W() {
        Simulator sim = createProdSimulator();
        AtomicInteger destructCount = new AtomicInteger(0);
        ThermalDissipatorCore unpowered = attachPoweredActive(sim, 0.0, 1000.0);
        unpowered.setDestructible(countingDestructible(destructCount));

        for (int i = 0; i < 3000 && !unpowered.isDestroyed(); i++) {
            sim.step();
        }

        assertTrue(unpowered.isDestroyed(),
                "Unpowered active dissipator under 1000W should exceed 130C warm limit and trip ThermalWatchdog");
        assertEquals(1, destructCount.get());
    }

    @Test
    void thermalWatchdogTripsOnExtremeColdAndDestructsOnlyOnce() {
        Simulator sim = createProdSimulator();
        AtomicInteger destructCount = new AtomicInteger(0);
        ThermalDissipatorCore passive = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.PASSIVE, () -> 1.0);
        passive.setDestructible(countingDestructible(destructCount));
        passive.attachToSimulator(sim);

        for (int i = 0; i < 400; i++) {
            passive.setTemperatureCelsius(-150.0);
            sim.step();
        }

        assertTrue(passive.isDestroyed(), "ThermalWatchdog must trip below PASSIVE_COOL_LIMIT_REL_C (-100C)");
        assertEquals(1, destructCount.get(), "destruct() must be invoked only once even if simulation continues");
    }

    @Test
    void voltageWatchdogSurvivesNominal50VAndTripsOnNegativeOvervoltage() {
        Simulator nominalSim = createProdSimulator();
        AtomicInteger nominalDestruct = new AtomicInteger(0);
        ThermalDissipatorCore nominal = attachPoweredActive(nominalSim, 50.0, 0.0);
        nominal.setDestructible(countingDestructible(nominalDestruct));

        for (int i = 0; i < 1000; i++) {
            nominalSim.step();
        }
        assertFalse(nominal.isDestroyed(), "Nominal 50V must not trip VoltageWatchdog");
        assertEquals(0, nominalDestruct.get());

        Simulator overSim = createProdSimulator();
        AtomicInteger overDestruct = new AtomicInteger(0);
        ThermalDissipatorCore reverseOver = attachPoweredActive(overSim, -100.0, 0.0);
        reverseOver.setDestructible(countingDestructible(overDestruct));

        for (int i = 0; i < 300; i++) {
            overSim.step();
        }
        assertTrue(reverseOver.isDestroyed(), "Reverse overvoltage (-100V) must trip VoltageWatchdog");
        assertEquals(1, overDestruct.get(), "destruct() must be invoked only once");
    }

    @Test
    void detachStopsProcessesAndAllowsCleanReattach() {
        Simulator sim = createProdSimulator();
        ThermalDissipatorCore active = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.ACTIVE, () -> 1.0);
        active.attachToSimulator(sim);
        active.setTemperatureCelsius(50.0);

        ElectricalLoad sourcePin = new ElectricalLoad();
        sourcePin.setSerialResistance(0.0125);
        VoltageSource source = new VoltageSource("detachSrc", sourcePin, null);
        source.setVoltage(50.0);
        ElectricalConnection eConn = new ElectricalConnection(sourcePin, active.getElectricalLoad());
        sim.addElectricalLoad(sourcePin);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(eConn);

        for (int i = 0; i < 10; i++) {
            sim.step();
        }
        double tempAtDetach = active.getTemperatureCelsius();
        double rpAtDetach = active.getEffectiveRp();

        sim.removeElectricalComponent(eConn);
        active.detachFromSimulator(sim);

        // Step simulator while detached; dissipator state must remain frozen
        for (int i = 0; i < 40; i++) {
            sim.step();
        }
        assertEquals(tempAtDetach, active.getTemperatureCelsius(), 1e-12);
        assertEquals(rpAtDetach, active.getEffectiveRp(), 1e-12);

        // Re-attach and verify thermal cooling resumes
        active.attachToSimulator(sim);
        for (int i = 0; i < 40; i++) {
            sim.step();
        }
        assertTrue(active.getTemperatureCelsius() < tempAtDetach,
                "After re-attaching, dissipator should resume cooling toward ambient");
    }

    @Test
    void acceptsThermalConnectionCoversAllOrientationsAndCountsExactFaces() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Set<Direction> passiveAccepted = EnumSet.noneOf(Direction.class);
            Set<Direction> activeAccepted = EnumSet.noneOf(Direction.class);

            for (Direction dir : Direction.values()) {
                if (ThermalDissipatorBlockEntity.acceptsThermalConnection(
                        ThermalDissipatorCore.Mode.PASSIVE, facing, dir)) {
                    passiveAccepted.add(dir);
                }
                if (ThermalDissipatorBlockEntity.acceptsThermalConnection(
                        ThermalDissipatorCore.Mode.ACTIVE, facing, dir)) {
                    activeAccepted.add(dir);
                }
            }

            assertEquals(EnumSet.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST),
                    passiveAccepted, "PASSIVE must accept all 4 horizontal faces for facing=" + facing);
            assertEquals(EnumSet.of(facing.getClockWise(), facing.getCounterClockWise()),
                    activeAccepted, "ACTIVE must accept only the 2 perpendicular horizontal faces for facing=" + facing);
        }
    }

    @Test
    void thermalConnectionBetweenDissipatorAndSlowCableLoadWorksWithoutException() {
        Simulator sim = createProdSimulator();
        ThermalDissipatorCore passive = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.PASSIVE, () -> 1.0);
        passive.attachToSimulator(sim);

        ThermalLoad cableLikeLoad = new ThermalLoad(80.0, 9.028, 0.0752, 3.323);
        cableLikeLoad.setAsSlow();
        sim.addThermalLoad(cableLikeLoad);

        ThermalConnection conn = new ThermalConnection(cableLikeLoad, passive.getThermalLoad());
        assertDoesNotThrow(() -> sim.addThermalConnection(conn));

        for (int i = 0; i < 40; i++) {
            sim.step();
        }
        assertTrue(passive.getTemperatureCelsius() > 0.0);
        assertTrue(cableLikeLoad.getTemperature() < 80.0);
    }

    private static ThermalDissipatorCore attachPoweredActive(Simulator sim, double voltageV, double heatInputW) {
        ThermalDissipatorCore core = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.ACTIVE, () -> 1.0);
        core.attachToSimulator(sim);

        ElectricalLoad sourcePin = new ElectricalLoad();
        sourcePin.setSerialResistance(0.0);
        VoltageSource source = new VoltageSource("src_" + voltageV, sourcePin, null);
        source.setVoltage(voltageV);
        ElectricalConnection eConn = new ElectricalConnection(sourcePin, core.getElectricalLoad());
        sim.addElectricalLoad(sourcePin);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(eConn);

        if (heatInputW != 0.0) {
            IProcess heatSource = dt -> core.getThermalLoad().movePowerTo(heatInputW);
            sim.addThermalSlowProcess(heatSource);
        }
        return core;
    }
}
