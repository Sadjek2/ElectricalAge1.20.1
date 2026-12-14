package mods.eln.fuse;

import mods.eln.blocks.SurfaceMountMath;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.AttachFace;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Independent QA unit tests for {@code mods.eln.fuse} covering:
 * <ul>
 *     <li>blow-time invariance across {@code overSampling=50} and {@code electricalPeriod=0.001};</li>
 *     <li>exact {@code <= I_max} vs {@code > I_max} boundary, reverse polarity, and cooling;</li>
 *     <li>floating-port {@code pullDown()} stability (no NaN);</li>
 *     <li>invalid inputs in {@code slowStep} and {@code restoreState};</li>
 *     <li>leak-free {@code detachFromSimulator} and callback semantics;</li>
 *     <li>6-sided {@link SurfaceMountMath} port mapping for {@code aLoad} / {@code bLoad};</li>
 *     <li>absence of client-only class references in {@code mods.eln.fuse.*} bytecode.</li>
 * </ul>
 */
class ElectricalFuseIndependentTest {

    @ParameterizedTest
    @EnumSource(FuseTier.class)
    void blowTimingIsInvariantAcrossOversamplingAndElectricalPeriod(FuseTier tier) {
        int ticksBaseline = simulateTicksToBlow(tier, 0.05, 1, 0.05);
        int ticksOversampled = simulateTicksToBlow(tier, 0.05, 50, 0.0025);
        int ticksFastElectrical = simulateTicksToBlow(tier, 0.001, 50, 0.0025);

        assertTrue(ticksBaseline > 1, "Fuse must not blow instantaneously on moderate overload");
        assertEquals(ticksBaseline, ticksOversampled,
                "Blow tick count must match between overSampling=1 and overSampling=50 for " + tier);
        assertEquals(ticksBaseline, ticksFastElectrical,
                "Blow tick count must match between electricalPeriod=0.05 and electricalPeriod=0.001 for " + tier);
    }

    private static int simulateTicksToBlow(
            FuseTier tier,
            double electricalPeriod,
            int overSampling,
            double thermalPeriod
    ) {
        Simulator sim = new Simulator(0.05, electricalPeriod, overSampling, thermalPeriod);
        sim.init();
        ElectricalFuseCore core = new ElectricalFuseCore();
        core.attachToSimulator(sim);
        core.installFuse(tier);

        // Target I = 2 * I_max -> excessFactor = 3.0 -> blows at blowTimeSeconds / 3.0
        double targetCurrent = 2.0 * tier.getMaxCurrentA();
        double totalPortAndFuseR = 2.0 * ElectricalFuseCore.PORT_SERIES_RESISTANCE_OHM + tier.getSeriesResistanceOhm();
        double sourceVoltage = tier.getNominalVoltageV();
        double loadR = Math.max(0.05, (sourceVoltage / targetCurrent) - totalPortAndFuseR);
        double actualV = targetCurrent * (totalPortAndFuseR + loadR);

        sim.addElectricalComponent(new VoltageSource("src", core.getALoad(), null).setVoltage(actualV));
        sim.addElectricalComponent(new Resistor(core.getBLoad(), null).setResistance(loadR));

        for (int tick = 1; tick <= 200; tick++) {
            sim.step();
            core.postSimulatorStep(0.05);
            if (core.isBlown()) {
                return tick;
            }
        }
        return -1;
    }

    @Test
    void boundaryCurrentAtOrBelowMaxDoesNotBlowAndJustAboveMaxBlows() {
        // Case 1: |I| <= I_max (9.998 A <= 10.0 A for FUSE_10A_50V, accounting for 1e9 Ohm pullDown) -> must NOT blow
        Simulator simExact = new Simulator(0.05, 0.05, 50, 0.0025);
        simExact.init();
        ElectricalFuseCore exactCore = new ElectricalFuseCore();
        exactCore.attachToSimulator(simExact);
        exactCore.installFuse(FuseTier.FUSE_10A_50V);

        // Circuit R = 0.025 (fuse) + 4.976 (load) = 5.001 Ohm; V = 50 V -> I ~= 9.998 A < 10.0 A
        simExact.addElectricalComponent(new VoltageSource("src", exactCore.getALoad(), null).setVoltage(50.0));
        simExact.addElectricalComponent(new Resistor(exactCore.getBLoad(), null).setResistance(4.976));

        for (int i = 0; i < 300; i++) {
            simExact.step();
            exactCore.postSimulatorStep(0.05);
        }
        assertFalse(exactCore.isBlown(), "Fuse must not blow at exact I == I_max");
        assertTrue(exactCore.isConducting());
        assertEquals(0.0, exactCore.getOverloadIntegral(), 1e-9);

        // Case 2: |I| = 11.0 A (> 10.0 A) -> excessFactor = 1.21 - 1 = 0.21
        // Expected ticks: ceil(2.0 / (0.21 * 0.05)) = ceil(190.476) = 191
        Simulator simOver = new Simulator(0.05, 0.05, 50, 0.0025);
        simOver.init();
        ElectricalFuseCore overCore = new ElectricalFuseCore();
        overCore.attachToSimulator(simOver);
        overCore.installFuse(FuseTier.FUSE_10A_50V);

        // Circuit R = 5.0 Ohm; V = 55.0 V -> I = 11.0 A
        simOver.addElectricalComponent(new VoltageSource("src", overCore.getALoad(), null).setVoltage(55.0));
        simOver.addElectricalComponent(new Resistor(overCore.getBLoad(), null).setResistance(4.975));

        int blowTick = -1;
        for (int tick = 1; tick <= 250; tick++) {
            simOver.step();
            overCore.postSimulatorStep(0.05);
            if (overCore.isBlown()) {
                blowTick = tick;
                break;
            }
        }
        assertEquals(191, blowTick, "1.1x overcurrent should blow at expected integral threshold");
    }

    @Test
    void reversePolarityOvercurrentBlowsSymmetrically() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        ElectricalFuseCore core = new ElectricalFuseCore();
        core.attachToSimulator(sim);
        core.installFuse(FuseTier.FUSE_10A_50V);

        // Source on bLoad, ground resistor on aLoad -> negative current on aLoad (-20 A)
        sim.addElectricalComponent(new VoltageSource("src", core.getBLoad(), null).setVoltage(50.0));
        sim.addElectricalComponent(new Resistor(core.getALoad(), null).setResistance(2.475));

        int blowTick = -1;
        for (int tick = 1; tick <= 50; tick++) {
            sim.step();
            core.postSimulatorStep(0.05);
            if (core.isBlown()) {
                blowTick = tick;
                break;
            }
        }
        assertEquals(14, blowTick, "Reverse current of -20 A must blow in 14 ticks (2.0 / (3.0 * 0.05))");
        assertTrue(core.isBlown());
        assertFalse(core.isConducting());
    }

    @Test
    void overloadIntegralCoolsDownWhenCurrentDropsBelowMax() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        sim.init();
        ElectricalFuseCore core = new ElectricalFuseCore();
        core.attachToSimulator(sim);
        core.installFuse(FuseTier.FUSE_10A_50V);

        VoltageSource src = new VoltageSource("src", core.getALoad(), null).setVoltage(100.0);
        Resistor load = new Resistor(core.getBLoad(), null).setResistance(4.975); // Circuit R = 5.0 Ohm -> 20 A
        sim.addElectricalComponent(src);
        sim.addElectricalComponent(load);

        // 5 ticks at 20 A -> excessFactor = 3.0 -> integral = 5 * 3.0 * 0.05 = 0.75 < 2.0
        for (int i = 0; i < 5; i++) {
            sim.step();
            core.postSimulatorStep(0.05);
        }
        assertFalse(core.isBlown());
        assertEquals(0.75, core.getOverloadIntegral(), 1e-6);

        // Drop voltage to 25 V -> 5 A (< 10 A) for 20 ticks (1.0 s) -> cools by 0.5 -> 0.25
        src.setVoltage(25.0);
        for (int i = 0; i < 20; i++) {
            sim.step();
            core.postSimulatorStep(0.05);
        }
        assertEquals(0.25, core.getOverloadIntegral(), 1e-6);

        // Cool for another 20 ticks -> clamped at 0.0, never negative
        for (int i = 0; i < 20; i++) {
            sim.step();
            core.postSimulatorStep(0.05);
        }
        assertEquals(0.0, core.getOverloadIntegral(), 1e-9);
    }

    @Test
    void floatingPortsRemainFiniteViaPullDown() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        ElectricalFuseCore core = new ElectricalFuseCore();
        core.attachToSimulator(sim);

        // Both ports floating, empty holder
        for (int i = 0; i < 10; i++) {
            sim.step();
            core.postSimulatorStep(0.05);
        }
        assertTrue(Double.isFinite(core.getAVoltage()));
        assertTrue(Double.isFinite(core.getBVoltage()));
        assertTrue(Double.isFinite(core.getCurrent()));

        // One port driven, other floating, intact fuse installed
        core.installFuse(FuseTier.FUSE_25A_200V);
        sim.addElectricalComponent(new VoltageSource("src", core.getALoad(), null).setVoltage(200.0));
        for (int i = 0; i < 10; i++) {
            sim.step();
            core.postSimulatorStep(0.05);
        }
        assertTrue(Double.isFinite(core.getAVoltage()));
        assertTrue(Double.isFinite(core.getBVoltage()));
        assertEquals(200.0, core.getBVoltage(), 0.1);
        assertFalse(core.isBlown());
    }

    @Test
    void invalidInputsAndRestoreStateAreSanitized() {
        ElectricalFuseCore core = new ElectricalFuseCore();
        AtomicInteger notifications = new AtomicInteger();
        core.setOnStateChanged(notifications::incrementAndGet);

        // restoreState must NOT trigger onStateChanged and must sanitize NaN / negative / blown-without-tier
        core.restoreState(null, true, -5.0, Double.NaN, Double.POSITIVE_INFINITY);
        assertNull(core.getInstalledTier());
        assertFalse(core.isBlown(), "Empty holder cannot be blown");
        assertEquals(0.0, core.getOverloadIntegral(), 1e-9);
        assertEquals(0.0, core.getAVoltage(), 1e-9);
        assertEquals(0.0, core.getBVoltage(), 1e-9);
        assertEquals(0, notifications.get());

        // Valid tier with NaN integral & finite voltages
        core.restoreState(FuseTier.FUSE_25A_200V, false, Double.NaN, -12.5, 12.5);
        assertEquals(FuseTier.FUSE_25A_200V, core.getInstalledTier());
        assertFalse(core.isBlown());
        assertTrue(core.isConducting());
        assertEquals(0.0, core.getOverloadIntegral(), 1e-9);
        assertEquals(-12.5, core.getAVoltage(), 1e-9);
        assertEquals(12.5, core.getBVoltage(), 1e-9);

        // slowStep with invalid dt must be a no-op
        core.slowStep(0.0);
        core.slowStep(-0.05);
        core.slowStep(Double.NaN);
        core.slowStep(Double.POSITIVE_INFINITY);
        assertFalse(core.isBlown());
        assertEquals(0.0, core.getOverloadIntegral(), 1e-9);

        // FuseTier.fromId edge cases
        assertNull(FuseTier.fromId(null));
        assertNull(FuseTier.fromId(""));
        assertNull(FuseTier.fromId("10A_50V"));
        assertEquals(FuseTier.FUSE_10A_50V, FuseTier.fromId("10a_50v"));
    }

    @Test
    void detachFromSimulatorRemovesAllLoadsAndProcessesWithoutLeaks() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        ElectricalFuseCore core = new ElectricalFuseCore();
        core.attachToSimulator(sim);

        var aLoad = core.getALoad();
        var bLoad = core.getBLoad();
        assertNotNull(aLoad);
        assertNotNull(bLoad);
        assertTrue(sim.isRegistered(aLoad));
        assertTrue(sim.isRegistered(bLoad));

        core.detachFromSimulator(sim);
        assertFalse(sim.isRegistered(aLoad), "aLoad must be unregistered on detach");
        assertFalse(sim.isRegistered(bLoad), "bLoad must be unregistered on detach");
        assertNull(core.getALoad());
        assertNull(core.getBLoad());

        // Idempotent detach & stepping simulator afterward must not throw
        assertDoesNotThrow(() -> core.detachFromSimulator(sim));
        assertDoesNotThrow(sim::step);
    }

    @Test
    void stateChangeCallbackFiresOncePerTransition() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        sim.init();
        ElectricalFuseCore core = new ElectricalFuseCore();
        AtomicInteger notifications = new AtomicInteger();
        core.setOnStateChanged(notifications::incrementAndGet);
        core.attachToSimulator(sim);

        core.installFuse(FuseTier.FUSE_10A_50V);
        assertEquals(1, notifications.get());

        sim.addElectricalComponent(new VoltageSource("src", core.getALoad(), null).setVoltage(50.0));
        sim.addElectricalComponent(new Resistor(core.getBLoad(), null).setResistance(2.45));

        for (int i = 0; i < 30; i++) {
            sim.step();
        }
        assertTrue(core.isBlown());
        assertEquals(2, notifications.get(), "Blowing must fire onStateChanged exactly once");

        core.removeFuse();
        assertEquals(3, notifications.get());
    }

    @Test
    void sixSidedMountPortMappingAlwaysExposesOppositeABPorts() {
        Direction[] horizontals = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (AttachFace face : AttachFace.values()) {
            for (Direction facing : horizontals) {
                Direction aPort = SurfaceMountMath.getPortDirection(face, facing, SurfaceMountMath.LocalDir.FORWARD);
                Direction bPort = SurfaceMountMath.getPortDirection(face, facing, SurfaceMountMath.LocalDir.BACK);
                Direction left = SurfaceMountMath.getPortDirection(face, facing, SurfaceMountMath.LocalDir.LEFT);
                Direction right = SurfaceMountMath.getPortDirection(face, facing, SurfaceMountMath.LocalDir.RIGHT);

                assertEquals(aPort.getOpposite(), bPort,
                        "aLoad and bLoad ports must be opposite for " + face + "/" + facing);
                assertEquals(left.getOpposite(), right);
                assertTrue(aPort != left && aPort != right);
            }
        }

        // Spot-check specific orientations
        assertEquals(Direction.NORTH, SurfaceMountMath.getPortDirection(AttachFace.FLOOR, Direction.NORTH, SurfaceMountMath.LocalDir.FORWARD));
        assertEquals(Direction.SOUTH, SurfaceMountMath.getPortDirection(AttachFace.FLOOR, Direction.NORTH, SurfaceMountMath.LocalDir.BACK));
        assertEquals(Direction.SOUTH, SurfaceMountMath.getPortDirection(AttachFace.CEILING, Direction.NORTH, SurfaceMountMath.LocalDir.FORWARD));
        assertEquals(Direction.NORTH, SurfaceMountMath.getPortDirection(AttachFace.CEILING, Direction.NORTH, SurfaceMountMath.LocalDir.BACK));
        assertEquals(Direction.UP, SurfaceMountMath.getPortDirection(AttachFace.WALL, Direction.EAST, SurfaceMountMath.LocalDir.FORWARD));
        assertEquals(Direction.DOWN, SurfaceMountMath.getPortDirection(AttachFace.WALL, Direction.EAST, SurfaceMountMath.LocalDir.BACK));
    }

    @Test
    void fuseModuleBytecodeContainsNoClientOnlyReferences() throws IOException {
        List<String> fuseClasses = List.of(
                "mods/eln/fuse/FuseTier.class",
                "mods/eln/fuse/ElectricalFuseCore.class",
                "mods/eln/fuse/ElectricalFuseItem.class",
                "mods/eln/fuse/BlownElectricalFuseItem.class",
                "mods/eln/fuse/ElectricalFuseHolderBlock.class",
                "mods/eln/fuse/ElectricalFuseHolderBlock$FuseHolderState.class",
                "mods/eln/fuse/ElectricalFuseHolderBlockEntity.class",
                "mods/eln/fuse/FuseRegistries.class"
        );
        List<String> forbiddenPrefixes = List.of(
                "net/minecraft/client/",
                "net/minecraftforge/client/",
                "com/mojang/blaze3d/",
                "org/lwjgl/"
        );

        ClassLoader cl = ElectricalFuseCore.class.getClassLoader();
        for (String classResource : fuseClasses) {
            try (InputStream is = cl.getResourceAsStream(classResource)) {
                assertNotNull(is, "Missing compiled class resource: " + classResource);
                String raw = new String(is.readAllBytes(), StandardCharsets.ISO_8859_1);
                for (String forbidden : forbiddenPrefixes) {
                    assertFalse(raw.contains(forbidden),
                            "Client-only reference '" + forbidden + "' found in " + classResource);
                }
            }
        }
    }
}
