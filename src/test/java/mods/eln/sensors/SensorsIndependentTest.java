package mods.eln.sensors;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalConnection;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent QA test suite for the Sensors module (Stage 5, Issue #7).
 */
class SensorsIndependentTest {
    private static final Path RESOURCES = Path.of("src", "main", "resources");

    @Test
    void sensorMenuFloatPackingRoundTripsIncludingSignExtendedShortsAndNonFinite() {
        float[] samples = {
                0.0f, -0.0f, 1.0f, -1.0f, 5.0f, 20.5f, -273.15f,
                12345.678f, -98765.43f, 1e-6f, -1e-6f, Float.MAX_VALUE, -Float.MAX_VALUE
        };

        for (float value : samples) {
            int lo = SensorMenu.packLow(value);
            int hi = SensorMenu.packHigh(value);
            assertTrue(lo >= 0 && lo <= 0xFFFF, "packLow must fit in unsigned 16-bit");
            assertTrue(hi >= 0 && hi <= 0xFFFF, "packHigh must fit in unsigned 16-bit");

            // Direct round-trip
            assertEquals(value, SensorMenu.unpackFloat(lo, hi), 0.0f);

            // Simulate Minecraft ContainerData network sync (signed 16-bit short truncation & sign-extension)
            int signedLo = (short) lo;
            int signedHi = (short) hi;
            assertEquals(value, SensorMenu.unpackFloat(signedLo, signedHi), 0.0f);
        }

        // Non-finite values must unpack safely to 0.0f
        float[] nonFinite = {Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY};
        for (float nf : nonFinite) {
            int lo = (short) SensorMenu.packLow(nf);
            int hi = (short) SensorMenu.packHigh(nf);
            assertEquals(0.0f, SensorMenu.unpackFloat(lo, hi), 0.0f);
        }
    }

    @Test
    void sensorVariantMetadataMatchesSpecification() {
        assertEquals(6, SensorVariant.values().length);

        assertTrue(SensorVariant.VOLTAGE_SENSOR.isSinglePortOnly());
        assertTrue(SensorVariant.TEMPERATURE_SENSOR.isSinglePortOnly());
        assertFalse(SensorVariant.ELECTRICAL_SENSOR.isSinglePortOnly());
        assertFalse(SensorVariant.THERMAL_SENSOR.isSinglePortOnly());

        assertFalse(SensorVariant.LIGHT_SENSOR.isDayLightOnly());
        assertTrue(SensorVariant.DAYLIGHT_SENSOR.isDayLightOnly());

        assertTrue(SensorVariant.VOLTAGE_SENSOR.hasGui());
        assertTrue(SensorVariant.ELECTRICAL_SENSOR.hasGui());
        assertTrue(SensorVariant.TEMPERATURE_SENSOR.hasGui());
        assertTrue(SensorVariant.THERMAL_SENSOR.hasGui());
        assertFalse(SensorVariant.LIGHT_SENSOR.hasGui());
        assertFalse(SensorVariant.DAYLIGHT_SENSOR.hasGui());
    }

    @Test
    void thermalSensorPowerModeAndSinglePortConstraints() {
        // temperatureOnly sensor must stay in TEMPERATURE mode
        ThermalSensorCore tempOnly = new ThermalSensorCore(true);
        tempOnly.setMode(ThermalSensorCore.Mode.POWER);
        assertEquals(ThermalSensorCore.Mode.TEMPERATURE, tempOnly.getMode());
        tempOnly.setMode(null);
        assertEquals(ThermalSensorCore.Mode.TEMPERATURE, tempOnly.getMode());

        // Non-finite range updates must be ignored
        tempOnly.setRange(10.0, 90.0);
        tempOnly.setRange(Double.NaN, 100.0);
        tempOnly.setRange(0.0, Double.POSITIVE_INFINITY);
        assertEquals(10.0, tempOnly.getLowValue(), 1e-9);
        assertEquals(90.0, tempOnly.getHighValue(), 1e-9);

        // Full thermal sensor in POWER mode
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        ThermalSensorCore core = new ThermalSensorCore(false);
        core.setMode(ThermalSensorCore.Mode.POWER);
        core.setRange(0.0, 200.0);

        ThermalLoad hotSource = new ThermalLoad();
        hotSource.set(ThermalSensorCore.THERMAL_RS_K_PER_W, ThermalSensorCore.THERMAL_RP_K_PER_W, ThermalSensorCore.THERMAL_CAPACITY_J_PER_K);
        hotSource.setAsSlow();
        ThermalConnection conn = new ThermalConnection(hotSource, core.getThermalLoad());

        core.attachToSimulator(sim);
        sim.addThermalLoad(hotSource);
        sim.addThermalConnection(conn);

        for (int i = 0; i < 40; i++) {
            hotSource.movePowerTo(300.0);
            core.preSimulatorStep(0.05);
            sim.step();
            core.postSimulatorStep(0.05);
        }

        assertTrue(core.getMeasuredValue() > 0.0, "Conducted thermal power should be positive");
        assertTrue(core.getOutputVoltage() > 0.0 && core.getOutputVoltage() <= 5.0);

        // Detach and verify idempotent detach/reattach
        core.detachFromSimulator(sim);
        core.detachFromSimulator(sim);
        core.attachToSimulator(sim);
        assertDoesNotThrow(() -> {
            core.preSimulatorStep(0.05);
            sim.step();
            core.postSimulatorStep(0.05);
        });
    }

    @Test
    void lightSensorTimerAndDaylightEdgeCases() {
        LightSensorCore core = new LightSensorCore(true);

        // First call should sample immediately (initial accumulator == 0.2)
        assertTrue(core.shouldSampleLight(0.0));
        // Subsequent calls must accumulate 0.2 s
        assertFalse(core.shouldSampleLight(-0.5)); // negative dt ignored
        assertFalse(core.shouldSampleLight(0.05));
        assertFalse(core.shouldSampleLight(0.10));
        assertTrue(core.shouldSampleLight(0.05));
        assertFalse(core.shouldSampleLight(0.05));

        // Clamping of lightLevel to [0, 15]
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        core.attachToSimulator(sim);
        core.setLightLevel(99);
        assertEquals(15, core.getLightLevel());
        core.preSimulatorStep(0.05);
        sim.step();
        core.postSimulatorStep(0.05);
        assertEquals(5.0, core.getOutputVoltage(), 1e-4);

        core.setLightLevel(-5);
        assertEquals(0, core.getLightLevel());
        core.preSimulatorStep(0.05);
        sim.step();
        core.postSimulatorStep(0.05);
        assertEquals(0.0, core.getOutputVoltage(), 1e-4);

        // Daylight calculation edge cases
        assertEquals(0, LightSensorCore.computeDaylightLevel(-3, 0.0f));
        assertEquals(15, LightSensorCore.computeDaylightLevel(20, 0.0f));
        assertEquals(15, LightSensorCore.computeDaylightLevel(15, (float) (2.0 * Math.PI)));
        assertEquals(0, LightSensorCore.computeDaylightLevel(15, (float) Math.PI));
        int twilight = LightSensorCore.computeDaylightLevel(15, (float) (Math.PI / 2.0));
        assertTrue(twilight >= 0 && twilight < 15);
    }

    @Test
    void multiSensorCircuitWithSignalOutputLoad() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);

        ElectricalSensorCore shuntSensor = new ElectricalSensorCore(false);
        shuntSensor.setMode(ElectricalSensorCore.Mode.CURRENT);
        shuntSensor.setDirectionMode(ElectricalSensorCore.DirectionMode.A_TO_B);
        shuntSensor.setRange(0.0, 10.0); // 0..10 A -> 0..5 V

        ElectricalSensorCore voltageSensor = new ElectricalSensorCore(true);
        voltageSensor.setRange(0.0, 100.0); // 0..100 V -> 0..5 V
        voltageSensor.setDirectionMode(ElectricalSensorCore.DirectionMode.B_TO_A); // ignored on voltageOnly
        assertEquals(ElectricalSensorCore.DirectionMode.BOTH, voltageSensor.getDirectionMode());

        // 50 V source -> shuntSensor -> 10 Ohm load (~5 A), plus voltageSensor on shunt input
        VoltageSource mainSource = new VoltageSource("main", shuntSensor.getALoad(), null);
        mainSource.setVoltage(50.0);
        Resistor loadResistor = new Resistor(shuntSensor.getBLoad(), null);
        loadResistor.setResistance(10.0);

        // Connect voltageSensor's input to shuntSensor's aLoad via a negligible resistor
        Resistor tap = new Resistor(shuntSensor.getALoad(), voltageSensor.getALoad());
        tap.setResistance(0.001);

        // Attach a high-impedance receiver load (100 kOhm) to shuntSensor's analog output
        Resistor signalReceiver = new Resistor(shuntSensor.getOutputLoad(), null);
        signalReceiver.setResistance(100_000.0);

        shuntSensor.attachToSimulator(sim);
        voltageSensor.attachToSimulator(sim);
        sim.addElectricalComponent(mainSource);
        sim.addElectricalComponent(loadResistor);
        sim.addElectricalComponent(tap);
        sim.addElectricalComponent(signalReceiver);

        for (int i = 0; i < 4; i++) {
            shuntSensor.preSimulatorStep(0.05);
            voltageSensor.preSimulatorStep(0.05);
            sim.step();
            shuntSensor.postSimulatorStep(0.05);
            voltageSensor.postSimulatorStep(0.05);
        }

        assertEquals(5.0, shuntSensor.getMeasuredValue(), 0.05);
        assertEquals(2.5, shuntSensor.getOutputVoltage(), 0.05);
        assertEquals(50.0, voltageSensor.getMeasuredValue(), 0.1);
        assertEquals(2.5, voltageSensor.getOutputVoltage(), 0.05);

        shuntSensor.detachFromSimulator(sim);
        voltageSensor.detachFromSimulator(sim);
    }

    @Test
    void allSixSensorsHaveValidAssetsBlockstatesModelsLootAndTranslations() throws IOException {
        JsonObject enUs = JsonParser.parseString(
                Files.readString(RESOURCES.resolve("assets/eln/lang/en_us.json"), StandardCharsets.UTF_8)
        ).getAsJsonObject();
        JsonObject ruRu = JsonParser.parseString(
                Files.readString(RESOURCES.resolve("assets/eln/lang/ru_ru.json"), StandardCharsets.UTF_8)
        ).getAsJsonObject();

        List<String> sharedKeys = List.of(
                "tooltip.eln.sensor.signal_output",
                "gui.eln.sensor.voltage",
                "gui.eln.sensor.current",
                "gui.eln.sensor.power",
                "gui.eln.sensor.temperature",
                "gui.eln.sensor.low",
                "gui.eln.sensor.high",
                "gui.eln.sensor.apply"
        );
        for (String key : sharedKeys) {
            assertTrue(enUs.has(key), "en_us.json missing key: " + key);
            assertTrue(ruRu.has(key), "ru_ru.json missing key: " + key);
        }

        Pattern mapKdPattern = Pattern.compile("^map_Kd\\s+eln:block/(\\S+)$", Pattern.MULTILINE);
        Pattern mtllibPattern = Pattern.compile("^mtllib\\s+(\\S+)$", Pattern.MULTILINE);

        for (SensorVariant variant : SensorVariant.values()) {
            String name = variant.registryName();

            // 1. Blockstate JSON (must cover 12 surface-mount states + 4 floor cable-stub overlays)
            Path blockstatePath = RESOURCES.resolve("assets/eln/blockstates/" + name + ".json");
            assertTrue(Files.exists(blockstatePath), "Missing blockstate: " + blockstatePath);
            JsonObject blockstate = JsonParser.parseString(Files.readString(blockstatePath, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            assertTrue(blockstate.has("multipart"), "Blockstate should use multipart: " + name);
            assertEquals(16, blockstate.getAsJsonArray("multipart").size(),
                    "Expected 16 multipart entries (12 orientations + 4 cable stubs) in blockstate for " + name);
            int orientationCount = 0;
            int stubCount = 0;
            for (JsonElement el : blockstate.getAsJsonArray("multipart")) {
                String model = el.getAsJsonObject().getAsJsonObject("apply").get("model").getAsString();
                if (("eln:block/" + name).equals(model)) {
                    orientationCount++;
                } else if ("eln:block/copper_cable_stub".equals(model)) {
                    stubCount++;
                } else {
                    fail("Unexpected model in blockstate for " + name + ": " + model);
                }
            }
            assertEquals(12, orientationCount, "Expected 12 orientation entries in blockstate for " + name);
            assertEquals(4, stubCount, "Expected 4 cable stub entries in blockstate for " + name);

            // 2. Block model JSON
            Path blockModelPath = RESOURCES.resolve("assets/eln/models/block/" + name + ".json");
            assertTrue(Files.exists(blockModelPath), "Missing block model JSON: " + blockModelPath);
            JsonObject blockModel = JsonParser.parseString(Files.readString(blockModelPath, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            assertEquals("forge:obj", blockModel.get("loader").getAsString());
            assertEquals("eln:models/block/" + name + ".obj", blockModel.get("model").getAsString());

            // 3. OBJ & MTL & PNG texture integrity
            Path objPath = RESOURCES.resolve("assets/eln/models/block/" + name + ".obj");
            Path mtlPath = RESOURCES.resolve("assets/eln/models/block/" + name + ".mtl");
            assertTrue(Files.exists(objPath), "Missing OBJ: " + objPath);
            assertTrue(Files.exists(mtlPath), "Missing MTL: " + mtlPath);

            String objContent = Files.readString(objPath, StandardCharsets.UTF_8);
            Matcher mtlMatcher = mtllibPattern.matcher(objContent);
            assertTrue(mtlMatcher.find(), "OBJ missing mtllib directive: " + objPath);
            assertEquals(name + ".mtl", mtlMatcher.group(1), "OBJ mtllib mismatch in " + objPath);

            String mtlContent = Files.readString(mtlPath, StandardCharsets.UTF_8);
            Matcher texMatcher = mapKdPattern.matcher(mtlContent);
            assertTrue(texMatcher.find(), "MTL missing map_Kd eln:block/...: " + mtlPath);
            Path texPath = RESOURCES.resolve("assets/eln/textures/block/" + texMatcher.group(1) + ".png");
            assertTrue(Files.exists(texPath), "Missing texture PNG referenced by " + mtlPath + ": " + texPath);

            // 4. Item model JSON
            Path itemModelPath = RESOURCES.resolve("assets/eln/models/item/" + name + ".json");
            assertTrue(Files.exists(itemModelPath), "Missing item model JSON: " + itemModelPath);
            JsonObject itemModel = JsonParser.parseString(Files.readString(itemModelPath, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            assertEquals("eln:block/" + name, itemModel.get("parent").getAsString());

            // 5. Loot table JSON
            Path lootPath = RESOURCES.resolve("data/eln/loot_tables/blocks/" + name + ".json");
            assertTrue(Files.exists(lootPath), "Missing loot table: " + lootPath);
            JsonObject loot = JsonParser.parseString(Files.readString(lootPath, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            String dropName = loot.getAsJsonArray("pools").get(0).getAsJsonObject()
                    .getAsJsonArray("entries").get(0).getAsJsonObject()
                    .get("name").getAsString();
            assertEquals("eln:" + name, dropName);

            // 6. Translations
            assertTrue(enUs.has("block.eln." + name), "en_us.json missing block name: " + name);
            assertTrue(ruRu.has("block.eln." + name), "ru_ru.json missing block name: " + name);
            assertTrue(enUs.has("tooltip.eln." + name), "en_us.json missing tooltip: " + name);
            assertTrue(ruRu.has("tooltip.eln." + name), "ru_ru.json missing tooltip: " + name);
        }
    }
}
