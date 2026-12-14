package mods.eln.transformer;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent QA tests for the Voltage Transformer module:
 * physics invariants, bidirectional power flow, thermal stability,
 * invalid inputs, lifecycle/reattach safety, and client/server class isolation.
 */
class TransformerIndependentTest {
    private static final double CALL_PERIOD = 0.05;
    private static final double ELECTRICAL_PERIOD = 0.05;
    private static final int OVERSAMPLING = 50;
    private static final double THERMAL_PERIOD = 0.0025;

    private static Simulator createSimulator() {
        Simulator sim = new Simulator(CALL_PERIOD, ELECTRICAL_PERIOD, OVERSAMPLING, THERMAL_PERIOD);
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
                return "IndependentTestTransformer";
            }
        };
    }

    @Test
    void powerConservationInStepUpAndStepDown() {
        for (TransformerCore.RatioPreset preset : List.of(
                TransformerCore.RatioPreset.STEP_UP_1_4,
                TransformerCore.RatioPreset.STEP_DOWN_4_1
        )) {
            Simulator sim = createSimulator();
            TransformerCore core = new TransformerCore(() -> 1.0);
            core.setRatioPreset(preset);
            core.attachToSimulator(sim);

            double sourceVoltage = preset == TransformerCore.RatioPreset.STEP_UP_1_4 ? 50.0 : 200.0;
            double loadResistance = preset == TransformerCore.RatioPreset.STEP_UP_1_4 ? 50.0 : 12.5;

            ElectricalLoad sourceLoad = new ElectricalLoad();
            sourceLoad.setSerialResistance(0.0125);
            VoltageSource source = new VoltageSource("src", sourceLoad, null);
            source.setVoltage(sourceVoltage);

            ElectricalLoad loadPin = new ElectricalLoad();
            loadPin.setSerialResistance(0.0125);
            Resistor loadResistor = new Resistor(loadPin, null).setResistance(loadResistance);

            sim.addElectricalLoad(sourceLoad);
            sim.addElectricalLoad(loadPin);
            sim.addElectricalComponent(source);
            sim.addElectricalComponent(loadResistor);
            sim.addElectricalComponent(new ElectricalConnection(sourceLoad, core.getPrimaryPortLoad()));
            sim.addElectricalComponent(new ElectricalConnection(core.getSecondaryPortLoad(), loadPin));

            for (int i = 0; i < 5; i++) {
                sim.step();
            }

            double vp = core.getPrimaryVoltage();
            double vs = core.getSecondaryVoltage();
            double ip = Math.abs(core.getPrimaryCurrent());
            double is = Math.abs(core.getSecondaryCurrent());

            double pIn = vp * ip;
            double pOut = vs * is;
            double pLossWindings = (ip * ip + is * is) * TransformerCore.WINDING_RESISTANCE_OHM;

            assertTrue(pIn > 0.0, "Input power must be positive for " + preset);
            assertTrue(pOut > 0.0, "Output power must be positive for " + preset);
            assertEquals(pIn, pOut + pLossWindings, 1e-2,
                    "Power balance P_in = P_out + P_loss_windings must hold for " + preset);
            assertFalse(core.isDestroyed());
        }
    }

    @Test
    void bidirectionalPowerTransferSecondaryToPrimary() {
        Simulator sim = createSimulator();
        TransformerCore core = new TransformerCore(() -> 1.0);
        // ratio = V_sec / V_pri = 0.25 -> driving 200V on secondary gives ~800V on primary
        core.setRatioPreset(TransformerCore.RatioPreset.STEP_DOWN_4_1);
        core.attachToSimulator(sim);

        ElectricalLoad secondarySourceLoad = new ElectricalLoad();
        secondarySourceLoad.setSerialResistance(0.0125);
        VoltageSource secondarySource = new VoltageSource("secSrc", secondarySourceLoad, null);
        secondarySource.setVoltage(200.0);

        ElectricalLoad primaryLoadPin = new ElectricalLoad();
        primaryLoadPin.setSerialResistance(0.0125);
        Resistor primaryLoad = new Resistor(primaryLoadPin, null).setResistance(800.0);

        sim.addElectricalLoad(secondarySourceLoad);
        sim.addElectricalLoad(primaryLoadPin);
        sim.addElectricalComponent(secondarySource);
        sim.addElectricalComponent(primaryLoad);
        sim.addElectricalComponent(new ElectricalConnection(secondarySourceLoad, core.getSecondaryPortLoad()));
        sim.addElectricalComponent(new ElectricalConnection(core.getPrimaryPortLoad(), primaryLoadPin));

        for (int i = 0; i < 5; i++) {
            sim.step();
        }

        assertEquals(200.0, core.getSecondaryVoltage(), 1.0);
        assertEquals(800.0, core.getPrimaryVoltage(), 15.0);

        double vp = core.getPrimaryVoltage();
        double vs = core.getSecondaryVoltage();
        double ip = Math.abs(core.getPrimaryCurrent());
        double is = Math.abs(core.getSecondaryCurrent());
        double pInSec = vs * is;
        double pOutPri = vp * ip;
        double pLoss = (ip * ip + is * is) * TransformerCore.WINDING_RESISTANCE_OHM;
        assertEquals(pInSec, pOutPri + pLoss, 1e-2);
        assertFalse(core.isDestroyed());
    }

    @Test
    void openCircuitNoLoadDrawsNegligibleCurrentAndDoesNotHeat() {
        Simulator sim = createSimulator();
        TransformerCore core = new TransformerCore(() -> 1.0);
        core.setRatioPreset(TransformerCore.RatioPreset.STEP_UP_1_4);
        core.attachToSimulator(sim);

        ElectricalLoad sourceLoad = new ElectricalLoad();
        sourceLoad.setSerialResistance(0.0125);
        VoltageSource source = new VoltageSource("src", sourceLoad, null);
        source.setVoltage(100.0);

        sim.addElectricalLoad(sourceLoad);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(new ElectricalConnection(sourceLoad, core.getPrimaryPortLoad()));

        for (int i = 0; i < 20; i++) {
            sim.step();
        }

        assertEquals(100.0, core.getPrimaryVoltage(), 1e-3);
        assertEquals(400.0, core.getSecondaryVoltage(), 1e-2);
        assertTrue(Math.abs(core.getPrimaryCurrent()) < 1e-4, "No-load primary current must be negligible");
        assertTrue(Math.abs(core.getSecondaryCurrent()) < 1e-4, "No-load secondary current must be negligible");
        assertEquals(PhysicalConstant.ambientTemperatureCelsius, core.getTemperatureCelsius(), 1e-4);
        assertFalse(core.isDestroyed());
    }

    @Test
    void thermalParametersSatisfySimulatorStabilityCheck() {
        Simulator sim = createSimulator();
        assertTrue(sim.checkThermalLoad(
                TransformerCore.THERMAL_RS_K_PER_W,
                TransformerCore.THERMAL_RP_K_PER_W,
                TransformerCore.THERMAL_CAPACITY_J_PER_K
        ));
    }

    @Test
    void invalidInputsAreSafelyIgnored() {
        TransformerCore core = new TransformerCore(() -> 1.0);
        double initialRatio = core.getRatio();

        core.setRatio(0.0);
        assertEquals(initialRatio, core.getRatio(), 1e-12);
        core.setRatio(-4.0);
        assertEquals(initialRatio, core.getRatio(), 1e-12);
        core.setRatio(Double.NaN);
        assertEquals(initialRatio, core.getRatio(), 1e-12);
        core.setRatio(Double.POSITIVE_INFINITY);
        assertEquals(initialRatio, core.getRatio(), 1e-12);
        core.setRatio(Double.NEGATIVE_INFINITY);
        assertEquals(initialRatio, core.getRatio(), 1e-12);
        core.setRatioPreset(null);
        assertEquals(initialRatio, core.getRatio(), 1e-12);

        double initialPriNom = core.getPrimaryNominalVoltage();
        core.setPrimaryNominalVoltage(0.0);
        core.setPrimaryNominalVoltage(-50.0);
        core.setPrimaryNominalVoltage(Double.NaN);
        core.setPrimaryNominalVoltage(Double.POSITIVE_INFINITY);
        assertEquals(initialPriNom, core.getPrimaryNominalVoltage(), 1e-12);

        double initialSecNom = core.getSecondaryNominalVoltage();
        core.setSecondaryNominalVoltage(0.0);
        core.setSecondaryNominalVoltage(-50.0);
        core.setSecondaryNominalVoltage(Double.NaN);
        core.setSecondaryNominalVoltage(Double.NEGATIVE_INFINITY);
        assertEquals(initialSecNom, core.getSecondaryNominalVoltage(), 1e-12);

        double initialTemp = core.getRelativeTemperatureCelsius();
        core.restoreRelativeTemperatureCelsius(Double.NaN);
        core.restoreRelativeTemperatureCelsius(Double.POSITIVE_INFINITY);
        assertEquals(initialTemp, core.getRelativeTemperatureCelsius(), 1e-12);

        assertEquals(TransformerCore.RatioPreset.STEP_DOWN_4_1, TransformerCore.RatioPreset.fromRatio(Double.NaN));
    }

    @Test
    void repeatedAttachDetachAndCrossSimulatorReattachHaveNoLeaks() {
        Simulator sim1 = createSimulator();
        Simulator sim2 = createSimulator();
        TransformerCore core = new TransformerCore(() -> 1.0);
        core.setRatioPreset(TransformerCore.RatioPreset.STEP_UP_1_2);

        // Null-safe no-ops
        core.attachToSimulator(null);
        core.detachFromSimulator(null);
        assertFalse(core.isAttached());

        // Attach and idempotent re-attach
        core.attachToSimulator(sim1);
        core.attachToSimulator(sim1);
        assertTrue(core.isAttached());
        assertTrue(sim1.isRegistered(core.getPrimaryPortLoad()));
        assertTrue(sim1.isRegistered(core.getSecondaryPortLoad()));

        // Moving directly to sim2 must cleanly detach from sim1
        core.attachToSimulator(sim2);
        assertFalse(sim1.isRegistered(core.getPrimaryPortLoad()));
        assertFalse(sim1.isRegistered(core.getSecondaryPortLoad()));
        assertTrue(sim2.isRegistered(core.getPrimaryPortLoad()));
        assertTrue(sim2.isRegistered(core.getSecondaryPortLoad()));

        // Step sim1 after detach to ensure no dangling processes/components crash
        sim1.step();

        // Connect source on sim2 and verify transformer works after reattach
        ElectricalLoad sourceLoad = new ElectricalLoad();
        sourceLoad.setSerialResistance(0.0125);
        VoltageSource source = new VoltageSource("src", sourceLoad, null);
        source.setVoltage(50.0);
        sim2.addElectricalLoad(sourceLoad);
        sim2.addElectricalComponent(source);
        sim2.addElectricalComponent(new ElectricalConnection(sourceLoad, core.getPrimaryPortLoad()));

        sim2.step();
        assertEquals(100.0, core.getSecondaryVoltage(), 1.0);

        core.detachFromSimulator(sim2);
        assertFalse(core.isAttached());
        assertFalse(sim2.isRegistered(core.getPrimaryPortLoad()));
        assertFalse(sim2.isRegistered(core.getSecondaryPortLoad()));
        sim2.step();
    }

    @Test
    void independentWatchdogsRespectCustomNominalVoltagesAndDestructOnce() {
        // Case 1: primary overvoltage only
        Simulator sim1 = createSimulator();
        TransformerCore core1 = new TransformerCore(() -> 1.0);
        AtomicInteger count1 = new AtomicInteger();
        core1.setDestructible(countingDestructible(count1));
        core1.setPrimaryNominalVoltage(100.0); // trip > 130V
        core1.setSecondaryNominalVoltage(800.0);
        core1.setRatioPreset(TransformerCore.RatioPreset.STEP_DOWN_16_1);
        core1.attachToSimulator(sim1);

        ElectricalLoad srcLoad1 = new ElectricalLoad();
        srcLoad1.setSerialResistance(0.0125);
        VoltageSource src1 = new VoltageSource("src1", srcLoad1, null);
        src1.setVoltage(160.0); // primary 160V (>130V), secondary 10V (safe)
        sim1.addElectricalLoad(srcLoad1);
        sim1.addElectricalComponent(src1);
        sim1.addElectricalComponent(new ElectricalConnection(srcLoad1, core1.getPrimaryPortLoad()));

        for (int i = 0; i < 50; i++) {
            sim1.step();
        }
        assertTrue(core1.isDestroyed());
        assertEquals(1, count1.get(), "destruct() must fire exactly once even if stepped further");

        // Case 2: secondary overvoltage only
        Simulator sim2 = createSimulator();
        TransformerCore core2 = new TransformerCore(() -> 1.0);
        AtomicInteger count2 = new AtomicInteger();
        core2.setDestructible(countingDestructible(count2));
        core2.setPrimaryNominalVoltage(800.0);
        core2.setSecondaryNominalVoltage(100.0); // trip > 130V
        core2.setRatioPreset(TransformerCore.RatioPreset.STEP_UP_1_4);
        core2.attachToSimulator(sim2);

        ElectricalLoad srcLoad2 = new ElectricalLoad();
        srcLoad2.setSerialResistance(0.0125);
        VoltageSource src2 = new VoltageSource("src2", srcLoad2, null);
        src2.setVoltage(50.0); // primary 50V (safe), secondary 200V (>130V)
        sim2.addElectricalLoad(srcLoad2);
        sim2.addElectricalComponent(src2);
        sim2.addElectricalComponent(new ElectricalConnection(srcLoad2, core2.getPrimaryPortLoad()));

        for (int i = 0; i < 50; i++) {
            sim2.step();
        }
        assertTrue(core2.isDestroyed());
        assertEquals(1, count2.get(), "destruct() must fire exactly once even if stepped further");
    }

    @Test
    void serverAndCommonClassesDoNotReferenceClientClasses() throws IOException {
        List<String> serverSafeClasses = List.of(
                "mods/eln/transformer/TransformerCore.class",
                "mods/eln/transformer/TransformerBlock.class",
                "mods/eln/transformer/TransformerBlockEntity.class",
                "mods/eln/transformer/TransformerMenu.class",
                "mods/eln/transformer/TransformerNetwork.class",
                "mods/eln/transformer/UpdateTransformerPacket.class",
                "mods/eln/transformer/TransformerRegistries.class"
        );
        ClassLoader cl = TransformerIndependentTest.class.getClassLoader();
        for (String classResource : serverSafeClasses) {
            try (InputStream is = cl.getResourceAsStream(classResource)) {
                assertNotNull(is, "Compiled class not found: " + classResource);
                String raw = new String(is.readAllBytes(), StandardCharsets.ISO_8859_1);
                assertFalse(raw.contains("net/minecraft/client/"),
                        classResource + " must not reference net.minecraft.client.*");
                assertFalse(raw.contains("mods/eln/transformer/TransformerScreen"),
                        classResource + " must not reference TransformerScreen");
            }
        }
    }
}
