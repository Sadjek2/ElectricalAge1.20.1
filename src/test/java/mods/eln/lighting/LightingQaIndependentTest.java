package mods.eln.lighting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LightingQaIndependentTest {
    private static final double EPS = 1e-6;

    @Test
    void allTechnologiesAndBulbSpecsComputeResistanceAndEdgeLightLevelsSafely() {
        assertEquals(6, LampTechnology.values().length);
        assertEquals(6, LampBulbSpec.values().length);

        for (LampTechnology tech : LampTechnology.values()) {
            assertTrue(tech.getNominalLifeHours() > 0.0);
            assertTrue(tech.getMinimalUFactor() > 0.0 && tech.getMinimalUFactor() < 1.0);
        }

        for (LampBulbSpec spec : LampBulbSpec.values()) {
            double expectedR = (spec.getNominalVoltage() * spec.getNominalVoltage()) / spec.getNominalPower();
            assertEquals(expectedR, spec.getResistance(), EPS, "Resistance mismatch for " + spec.getId());

            // Edge voltages for computeLightLevel
            assertEquals(0, spec.computeLightLevel(0.0));
            assertEquals(0, spec.computeLightLevel(-0.0));
            assertEquals(0, spec.computeLightLevel(Double.NaN));
            assertEquals(0, spec.computeLightLevel(Double.POSITIVE_INFINITY));
            assertEquals(0, spec.computeLightLevel(Double.NEGATIVE_INFINITY));

            // Negative polarity produces identical light level
            assertEquals(
                    spec.computeLightLevel(spec.getNominalVoltage()),
                    spec.computeLightLevel(-spec.getNominalVoltage())
            );

            // Clamped at 15 on extreme overvoltage
            assertEquals(15, spec.computeLightLevel(spec.getNominalVoltage() * 10.0));

            // Below minimal U factor produces 0 light
            double minV = spec.getNominalVoltage() * spec.getTechnology().getMinimalUFactor();
            assertEquals(0, spec.computeLightLevel(minV - 0.01));
            assertEquals(0, spec.computeLightLevel(minV));
            assertTrue(spec.computeLightLevel(spec.getNominalVoltage()) >= 14);
        }
    }

    @Test
    void stepLifeHoursHandlesEdgeInputsAndNominalAging() {
        LampBulbSpec bulb = LampBulbSpec.CARBON_50V;

        // Zero, negative, or NaN life stays 0.0
        assertEquals(0.0, bulb.stepLifeHours(0.0, 50.0, 1.0), EPS);
        assertEquals(0.0, bulb.stepLifeHours(-3.0, 50.0, 1.0), EPS);
        assertEquals(0.0, bulb.stepLifeHours(Double.NaN, 50.0, 1.0), EPS);

        // Non-positive or non-finite dt leaves life unchanged
        assertEquals(10.0, bulb.stepLifeHours(10.0, 50.0, 0.0), EPS);
        assertEquals(10.0, bulb.stepLifeHours(10.0, 50.0, -2.5), EPS);
        assertEquals(10.0, bulb.stepLifeHours(10.0, 50.0, Double.NaN), EPS);
        assertEquals(10.0, bulb.stepLifeHours(10.0, 50.0, Double.POSITIVE_INFINITY), EPS);

        // Non-finite voltage or below minimal voltage leaves life unchanged
        assertEquals(10.0, bulb.stepLifeHours(10.0, Double.NaN, 10.0), EPS);
        assertEquals(10.0, bulb.stepLifeHours(10.0, Double.POSITIVE_INFINITY, 10.0), EPS);
        assertEquals(10.0, bulb.stepLifeHours(10.0, 0.0, 10.0), EPS);
        assertEquals(10.0, bulb.stepLifeHours(10.0, 10.0, 10.0), EPS);

        // Nominal voltage for 3600 seconds loses exactly 1 hour
        assertEquals(11.0, bulb.stepLifeHours(12.0, 50.0, 3600.0), EPS);
        // Negative polarity ages at the same rate
        assertEquals(11.0, bulb.stepLifeHours(12.0, -50.0, 3600.0), EPS);
    }

    @Test
    void socketSwitchesBetweenWiredAndWirelessRejectsIncompatibleAndBurnsOut() {
        assertEquals(7, LampSocketVariant.values().length);

        // Technology filtering across additional variants
        assertFalse(LampSocketVariant.SCONCE.accepts(null));
        assertFalse(LampSocketVariant.SCONCE.accepts(LampBulbSpec.FARMING_50V));
        assertFalse(LampSocketVariant.SCONCE.accepts(LampBulbSpec.FLUORESCENT_50V));
        assertFalse(LampSocketVariant.SCONCE.accepts(LampBulbSpec.HALOGEN_200V));
        assertFalse(LampSocketVariant.ROBUST.accepts(LampBulbSpec.FLUORESCENT_50V));
        assertFalse(LampSocketVariant.FLUORESCENT.accepts(LampBulbSpec.INCANDESCENT_50V));
        assertFalse(LampSocketVariant.STREET_LIGHT.accepts(LampBulbSpec.CARBON_50V));

        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(1.0); // measurable voltage drop when current flows
        VoltageSource source = new VoltageSource("src", srcLoad, null);
        source.setVoltage(50.0);

        LampSocketCore socket = new LampSocketCore(LampSocketVariant.ROBUST, () -> 1.0);
        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(source);
        socket.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, socket.getElectricalLoad()));

        // Incompatible bulb or empty socket or zero life -> 0 light, high impedance
        assertEquals(new LampSocketCore.TickResult(0, 0.0, false),
                socket.step(null, 10.0, 50.0, 0.05, 0.0));
        assertEquals(new LampSocketCore.TickResult(0, 0.0, false),
                socket.step(LampBulbSpec.FLUORESCENT_50V, 10.0, 50.0, 0.05, 0.0));
        assertEquals(new LampSocketCore.TickResult(0, 0.0, false),
                socket.step(LampBulbSpec.INCANDESCENT_50V, 0.0, 50.0, 0.05, 0.0));

        // Wired mode: load draws current, causing voltage drop across 1 Ohm series resistor
        socket.setPoweredByLampSupply(false);
        socket.step(LampBulbSpec.INCANDESCENT_50V, 24.0, 0.0, 0.05, 0.0);
        for (int i = 0; i < 5; i++) {
            sim.step();
        }
        double wiredLoadVoltage = Math.abs(socket.getElectricalLoad().getVoltage());
        assertTrue(wiredLoadVoltage < 49.5, "Expected measurable voltage drop in wired mode, got " + wiredLoadVoltage);
        LampSocketCore.TickResult wiredRes = socket.step(LampBulbSpec.INCANDESCENT_50V, 24.0, 0.0, 0.05, 0.0);
        assertTrue(wiredRes.lightLevel() >= 13);

        // Switch to wireless mode: resistor becomes high impedance (no wired current, voltage ~50V),
        // while wirelessVoltageV = 0V turns light off
        socket.setPoweredByLampSupply(true);
        LampSocketCore.TickResult wirelessOff = socket.step(LampBulbSpec.INCANDESCENT_50V, 24.0, 0.0, 0.05, 0.0);
        assertEquals(0, wirelessOff.lightLevel());
        for (int i = 0; i < 5; i++) {
            sim.step();
        }
        double unloadedVoltage = Math.abs(socket.getElectricalLoad().getVoltage());
        assertTrue(unloadedVoltage > 49.99, "Expected high-impedance (no current) in wireless mode, got " + unloadedVoltage);

        // Wireless voltage powers the bulb
        LampSocketCore.TickResult wirelessOn = socket.step(LampBulbSpec.INCANDESCENT_50V, 24.0, 50.0, 0.05, 0.0);
        assertEquals(14, wirelessOn.lightLevel());

        // Switch back to wired mode restores load current and light
        socket.setPoweredByLampSupply(false);
        socket.step(LampBulbSpec.INCANDESCENT_50V, 24.0, 0.0, 0.05, 0.0);
        for (int i = 0; i < 5; i++) {
            sim.step();
        }
        LampSocketCore.TickResult wiredAgain = socket.step(LampBulbSpec.INCANDESCENT_50V, 24.0, 0.0, 0.05, 0.0);
        assertTrue(wiredAgain.lightLevel() >= 13);

        // Burnout when remaining life reaches 0
        LampSocketCore.TickResult burnout = socket.step(LampBulbSpec.INCANDESCENT_50V, 1e-6, 0.0, 1.0, 0.0);
        assertTrue(burnout.burnedOut());
        assertEquals(0, burnout.lightLevel());
        assertEquals(0.0, burnout.nextLifeHours(), EPS);
        assertEquals(0, socket.getCurrentLightLevel());
    }

    @Test
    void fluorescentStartupFlickerAndReset() {
        LampSocketCore socket = new LampSocketCore(LampSocketVariant.FLUORESCENT, () -> 1.0);
        socket.setPoweredByLampSupply(true);

        // startupSeconds = 4.0; dt = 1.0 at 50V -> warmup = 0.25 < flickerRandom(0.9) => flickers off
        LampSocketCore.TickResult flickerOff = socket.step(LampBulbSpec.FLUORESCENT_50V, 100.0, 50.0, 1.0, 0.9);
        assertEquals(0, flickerOff.lightLevel());

        // Accumulate remaining 3.0s to reach warmup = 1.0 -> lights up even with high random sample
        socket.step(LampBulbSpec.FLUORESCENT_50V, 100.0, 50.0, 1.0, 0.99);
        socket.step(LampBulbSpec.FLUORESCENT_50V, 100.0, 50.0, 1.0, 0.99);
        LampSocketCore.TickResult warmedUp = socket.step(LampBulbSpec.FLUORESCENT_50V, 100.0, 50.0, 1.0, 0.99);
        assertEquals(14, warmedUp.lightLevel());

        // Power loss resets warmup back to 0
        LampSocketCore.TickResult dark = socket.step(LampBulbSpec.FLUORESCENT_50V, 100.0, 0.0, 0.05, 0.0);
        assertEquals(0, dark.lightLevel());
        LampSocketCore.TickResult restartFlicker = socket.step(LampBulbSpec.FLUORESCENT_50V, 100.0, 50.0, 0.5, 0.9);
        assertEquals(0, restartFlicker.lightLevel());
    }

    @Test
    void lampSupplyChannelsTrimmingEnableDisableAndAccumulatorReset() {
        LampSupplyCore supply = new LampSupplyCore(() -> 1.0);

        // Default channel state and out-of-bounds safety
        assertEquals(LampSupplyCore.DEFAULT_CHANNEL_NAME, supply.getChannelName(0));
        assertTrue(supply.isChannelEnabled(0));
        assertEquals("", supply.getChannelName(1));
        assertFalse(supply.isChannelEnabled(1));
        assertEquals("", supply.getChannelName(-1));
        assertEquals("", supply.getChannelName(3));
        assertFalse(supply.isChannelEnabled(-1));
        assertFalse(supply.isChannelEnabled(3));

        // Blank, null, or missing channels are inactive even when channel 1/2 names are ""
        assertFalse(supply.isChannelActive(null));
        assertFalse(supply.isChannelActive(""));
        assertFalse(supply.isChannelActive("   "));
        assertFalse(supply.isChannelActive("Missing"));

        // Trimming and case sensitivity
        supply.setChannelName(1, "  Hallway_A  ");
        assertEquals("Hallway_A", supply.getChannelName(1));
        assertFalse(supply.isChannelActive("Hallway_A")); // disabled by default
        supply.setChannelEnabled(1, true);
        assertTrue(supply.isChannelActive("  Hallway_A  "));
        assertFalse(supply.isChannelActive("hallway_a")); // case-sensitive

        // Disabling channel 0 deactivates it
        supply.setChannelEnabled(0, false);
        assertFalse(supply.isChannelActive("Default channel"));

        // Invalid resistances are ignored and accumulator resets each stepSupply
        supply.addLoadResistance(0.0);
        supply.addLoadResistance(-10.0);
        supply.addLoadResistance(Double.NaN);
        supply.addLoadResistance(Double.POSITIVE_INFINITY);
        supply.stepSupply(0.05);
        assertEquals(0.0, supply.getLastTotalConductance(), EPS);

        supply.addLoadResistance(100.0);
        supply.stepSupply(0.05);
        assertEquals(0.01, supply.getLastTotalConductance(), EPS);

        // Next step with no new loads resets conductance to 0.0
        supply.stepSupply(0.05);
        assertEquals(0.0, supply.getLastTotalConductance(), EPS);
    }

    @Test
    void lampSupplyAndSocketWatchdogTriggersAbove312V() {
        // Below threshold (300V <= 240 * 1.3 = 312V): must NOT destruct
        AtomicInteger supplyDestructsSafe = new AtomicInteger();
        runSupplyWatchdogSimulation(300.0, countingDestructible(supplyDestructsSafe));
        assertEquals(0, supplyDestructsSafe.get());

        // Above threshold (350V > 312V): MUST destruct
        AtomicInteger supplyDestructsOver = new AtomicInteger();
        runSupplyWatchdogSimulation(350.0, countingDestructible(supplyDestructsOver));
        assertTrue(supplyDestructsOver.get() > 0);

        // Socket watchdog above threshold (350V > 312V): MUST destruct
        AtomicInteger socketDestructsOver = new AtomicInteger();
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.01);
        VoltageSource source = new VoltageSource("src", srcLoad, null);
        source.setVoltage(350.0);

        LampSocketCore socket = new LampSocketCore(LampSocketVariant.CLASSIC, () -> 1.0);
        socket.setDestructible(countingDestructible(socketDestructsOver));
        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(source);
        socket.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, socket.getElectricalLoad()));

        for (int i = 0; i < 600; i++) {
            sim.step();
        }
        assertTrue(socketDestructsOver.get() > 0);
    }

    private static void runSupplyWatchdogSimulation(double voltageV, IDestructible destructible) {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.01);
        VoltageSource source = new VoltageSource("src", srcLoad, null);
        source.setVoltage(voltageV);

        LampSupplyCore supply = new LampSupplyCore(() -> 1.0);
        supply.setDestructible(destructible);
        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(source);
        supply.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, supply.getElectricalLoad()));

        for (int i = 0; i < 600; i++) {
            sim.step();
        }
    }

    private static IDestructible countingDestructible(AtomicInteger counter) {
        return new IDestructible() {
            @Override
            public void destruct() {
                counter.incrementAndGet();
            }

            @Override
            public String describe() {
                return "qa-test-destructible";
            }
        };
    }

    @Test
    void lightingAssetsJsonAndObjFacesAreValid() throws IOException {
        List<String> blocks = List.of(
                "classic_lamp_socket", "flat_lamp_socket", "fluorescent_lamp_socket",
                "lamp_supply", "robust_lamp_socket", "sconce_lamp_socket",
                "simple_lamp_socket", "street_light"
        );
        List<String> bulbs = List.of(
                "carbon_lamp_50v", "farming_lamp_50v", "fluorescent_lamp_50v",
                "halogen_lamp_200v", "incandescent_lamp_50v", "led_lamp_50v"
        );

        for (String block : blocks) {
            assertValidJson(Path.of("src/main/resources/assets/eln/blockstates/" + block + ".json"));
            assertValidJson(Path.of("src/main/resources/assets/eln/models/block/" + block + ".json"));
            assertValidJson(Path.of("src/main/resources/assets/eln/models/item/" + block + ".json"));
            assertValidJson(Path.of("src/main/resources/data/eln/loot_tables/blocks/" + block + ".json"));
            assertTrue(Files.exists(Path.of("src/main/resources/assets/eln/models/block/" + block + ".mtl")));

            Path objPath = Path.of("src/main/resources/assets/eln/models/block/" + block + ".obj");
            assertTrue(Files.exists(objPath));
            List<String> lines = Files.readAllLines(objPath, StandardCharsets.UTF_8);
            int faceCount = 0;
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.startsWith("f ")) {
                    faceCount++;
                    String[] parts = trimmed.split("\\s+");
                    assertTrue(parts.length >= 4, "Degenerate OBJ face in " + objPath + ": " + trimmed);
                }
            }
            assertTrue(faceCount > 0, "Expected at least one face in " + objPath);
        }

        for (String bulb : bulbs) {
            assertValidJson(Path.of("src/main/resources/assets/eln/models/item/" + bulb + ".json"));
        }

        for (String lang : List.of("en_us.json", "ru_ru.json")) {
            JsonObject langObj = assertValidJson(Path.of("src/main/resources/assets/eln/lang/" + lang)).getAsJsonObject();
            for (String block : blocks) {
                assertNotNull(langObj.get("block.eln." + block), "Missing block lang key in " + lang + ": " + block);
            }
            for (String bulb : bulbs) {
                assertNotNull(langObj.get("item.eln." + bulb), "Missing item lang key in " + lang + ": " + bulb);
            }
        }
    }

    private static JsonElement assertValidJson(Path path) throws IOException {
        assertTrue(Files.exists(path), "Missing file: " + path);
        String content = Files.readString(path, StandardCharsets.UTF_8);
        return JsonParser.parseString(content);
    }
}
