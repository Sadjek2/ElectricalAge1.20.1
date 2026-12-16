package mods.eln.fluid;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent QA verification tests for the Fluid subsystem (Issue #11).
 * Covers boundary, adversarial, conservation, and asset/localization invariants
 * without duplicating {@link FluidCoreTest}.
 */
class FluidIndependentTest {

    // -------------------------------------------------------------------------
    // 1. FuelRegistry boundary & adversarial tests
    // -------------------------------------------------------------------------

    @Test
    void fuelRegistryEnergyScalingAcrossAllCategories() {
        double factor = FuelRegistry.getHeatValueFactor();
        assertEquals(FuelRegistry.DEFAULT_HEAT_VALUE_FACTOR, factor, 1e-12);

        // DIESEL: scaled by heatValueFactor
        assertEquals(38_600_000.0 * factor, FuelRegistry.heatEnergyPerMilliBucket("diesel"), 1e-9);
        assertEquals(39_100_000.0 * factor, FuelRegistry.heatEnergyPerMilliBucket("heavyoil"), 1e-9);

        // GASOLINE: scaled by heatValueFactor
        assertEquals(15_760_000.0 * factor, FuelRegistry.heatEnergyPerMilliBucket("methanol"), 1e-9);
        assertEquals(34_800_000.0 * factor, FuelRegistry.heatEnergyPerMilliBucket("kerosene"), 1e-9);

        // GAS: scaled by heatValueFactor
        assertEquals(10_800_000.0 * factor, FuelRegistry.heatEnergyPerMilliBucket("hydrogen"), 1e-9);
        assertEquals(36_000_000.0 * factor, FuelRegistry.heatEnergyPerMilliBucket("naturalgas"), 1e-9);

        // STEAM: NOT scaled by heatValueFactor (pre-scaled working fluid)
        assertEquals(2.257 * 0.1, FuelRegistry.heatEnergyPerMilliBucket("spentsteam"), 1e-9);
        assertEquals(2.257 * 8.0, FuelRegistry.heatEnergyPerMilliBucket("ultrahotsteam"), 1e-9);
    }

    @Test
    void fuelRegistryNormalizationAndUnknownSafety() {
        assertEquals("gasoline", FuelRegistry.normalizeName("  ELN:FLOWING_GASOLINE  "));
        assertEquals("diesel", FuelRegistry.normalizeName("flowing_diesel"));
        assertEquals("", FuelRegistry.normalizeName(null));
        assertEquals("", FuelRegistry.normalizeName("   "));

        assertFalse(FuelRegistry.isKnownFuel(null));
        assertFalse(FuelRegistry.isKnownFuel(""));
        assertFalse(FuelRegistry.isKnownFuel("eln:"));
        assertNull(FuelRegistry.getEntry("minecraft:lava"));

        assertEquals(0.0, FuelRegistry.heatEnergyPerMilliBucket(null), 1e-12);
        assertEquals(0.0, FuelRegistry.heatEnergyPerMilliBucket("unknown_fluid"), 1e-12);
        assertEquals(FuelRegistry.DEFAULT_TEMPERATURE_FACTOR, FuelRegistry.temperatureFactor("unknown_fluid"), 1e-12);
        assertEquals(FuelRegistry.DEFAULT_CLEANLINESS_FACTOR, FuelRegistry.cleanlinessFactor("unknown_fluid"), 1e-12);
    }

    @Test
    void fuelRegistryRejectsInvalidHeatFactorAndSanitizesEntries() {
        double original = FuelRegistry.getHeatValueFactor();
        try {
            FuelRegistry.setHeatValueFactor(Double.NaN);
            assertEquals(original, FuelRegistry.getHeatValueFactor(), 1e-12);

            FuelRegistry.setHeatValueFactor(Double.POSITIVE_INFINITY);
            assertEquals(original, FuelRegistry.getHeatValueFactor(), 1e-12);

            FuelRegistry.setHeatValueFactor(-0.5);
            assertEquals(original, FuelRegistry.getHeatValueFactor(), 1e-12);

            FuelRegistry.setHeatValueFactor(0.0001);
            assertEquals(0.0001, FuelRegistry.getHeatValueFactor(), 1e-12);
            assertEquals(38_600_000.0 * 0.0001, FuelRegistry.heatEnergyPerMilliBucket("diesel"), 1e-9);
            // Steam must remain unaffected by heatValueFactor changes
            assertEquals(2.257, FuelRegistry.heatEnergyPerMilliBucket("steam"), 1e-9);
        } finally {
            FuelRegistry.setHeatValueFactor(original);
        }

        // Registering null/blank must be a no-op; non-finite/negative fields must be sanitized
        FuelRegistry.register(null);
        FuelRegistry.register(new FuelRegistry.FuelEntry("   ", FuelRegistry.FuelCategory.DIESEL, 100, 0.5, 0.1, ""));
        FuelRegistry.register(new FuelRegistry.FuelEntry(
                "qa_test_bad_fuel",
                FuelRegistry.FuelCategory.GAS,
                -500.0,
                Double.NaN,
                Double.POSITIVE_INFINITY,
                null
        ));
        FuelRegistry.FuelEntry sanitized = FuelRegistry.getEntry("qa_test_bad_fuel");
        assertNotNull(sanitized);
        assertEquals(0.0, sanitized.heatValue(), 1e-12);
        assertEquals(FuelRegistry.DEFAULT_TEMPERATURE_FACTOR, sanitized.temperatureFactor(), 1e-12);
        assertEquals(FuelRegistry.DEFAULT_CLEANLINESS_FACTOR, sanitized.cleanlinessFactor(), 1e-12);
        assertEquals("", sanitized.comment());
    }

    // -------------------------------------------------------------------------
    // 2. PreciseFluidTank boundary & adversarial tests
    // -------------------------------------------------------------------------

    @Test
    void preciseFluidTankFillDrainSimulationAndMismatch() {
        PreciseFluidTank zeroCap = new PreciseFluidTank(0);
        assertEquals(1, zeroCap.getCapacityMb());

        PreciseFluidTank tank = new PreciseFluidTank(100, Set.of("ELN:FLOWING_DIESEL"));
        assertTrue(tank.isFluidValid("diesel"));
        assertTrue(tank.isFluidValid("eln:flowing_diesel"));
        assertFalse(tank.isFluidValid(null));
        assertFalse(tank.isFluidValid("  "));

        // Invalid args and simulate=true must not mutate state
        assertEquals(0, tank.fill(null, 50, false));
        assertEquals(0, tank.fill("eln:diesel", 0, false));
        assertEquals(0, tank.fill("eln:diesel", -10, false));
        assertEquals(60, tank.fill("eln:diesel", 60, true));
        assertEquals(0, tank.getAmountMb());
        assertNull(tank.getFluidId());

        // Real fill, then normalized flowing variant accepted, different fluid rejected
        assertEquals(60, tank.fill("eln:diesel", 60, false));
        assertEquals(40, tank.fill("eln:flowing_diesel", 80, false)); // capped at capacity 100
        assertEquals(100, tank.getAmountMb());
        assertEquals(0, tank.fill("eln:gasoline", 10, false));

        // Simulate drain and real full drain clears fluidId
        assertEquals(0, tank.drain(0, false));
        assertEquals(0, tank.drain(-5, false));
        assertEquals(100, tank.drain(150, true));
        assertEquals(100, tank.getAmountMb());
        assertEquals(100, tank.drain(150, false));
        assertEquals(0, tank.getAmountMb());
        assertNull(tank.getFluidId());
    }

    @Test
    void preciseFluidTankConservesSmallFractionsAndHandlesNonFiniteInputs() {
        PreciseFluidTank tank = new PreciseFluidTank(50);
        tank.fill("eln:steam", 10, false);

        // Non-finite and non-positive demands must be safe no-ops
        assertEquals(0.0, tank.drainPrecise(Double.NaN), 1e-12);
        assertEquals(0.0, tank.drainPrecise(Double.POSITIVE_INFINITY), 1e-12);
        assertEquals(0.0, tank.drainPrecise(Double.NEGATIVE_INFINITY), 1e-12);
        assertEquals(0.0, tank.drainPrecise(0.0), 1e-12);
        assertEquals(0.0, tank.drainPrecise(-2.5), 1e-12);
        assertEquals(10, tank.getAmountMb());
        assertEquals(0.0, tank.getFixupMb(), 1e-12);

        // 16 x 0.0625 mB = exactly 1 mB (binary-exact)
        double total = 0.0;
        for (int i = 0; i < 16; i++) {
            total += tank.drainPrecise(0.0625);
        }
        assertEquals(1.0, total, 1e-12);
        assertEquals(9, tank.getAmountMb());
        assertEquals(0.0, tank.getFixupMb(), 1e-12);

        // 1000 x 0.001 mB = 1.0 mB total conserved across (amountMb + fixupMb) despite IEEE-754 drift
        double smallTotal = 0.0;
        for (int i = 0; i < 1000; i++) {
            smallTotal += tank.drainPrecise(0.001);
        }
        assertEquals(1.0, smallTotal, 1e-9);
        assertEquals(8.0, tank.getAmountMb() + tank.getFixupMb(), 1e-9);

        // Oversized finite demand (> Integer.MAX_VALUE) drains entire remaining tank safely
        double drainedAll = tank.drainPrecise(1e15);
        assertEquals(8.0, drainedAll, 1e-9);
        assertEquals(0, tank.getAmountMb());
        assertEquals(0.0, tank.getFixupMb(), 1e-9);
        assertNull(tank.getFluidId());
    }

    @Test
    void preciseFluidTankDrainEnergyAndSetStateEdgeCases() {
        PreciseFluidTank tank = new PreciseFluidTank(100);
        tank.fill("minecraft:water", 50, false);
        // Non-fuel fluid returns 0 energy without draining tank
        assertEquals(0.0, tank.drainEnergy(1000.0), 1e-12);
        assertEquals(50, tank.getAmountMb());

        // Empty tank / invalid energy demands
        tank.drain(50, false);
        assertEquals(0.0, tank.drainEnergy(100.0), 1e-12);

        tank.fill("eln:steam", 5, false);
        assertEquals(0.0, tank.drainEnergy(Double.NaN), 1e-12);
        assertEquals(0.0, tank.drainEnergy(Double.POSITIVE_INFINITY), 1e-12);
        assertEquals(0.0, tank.drainEnergy(-10.0), 1e-12);

        double steamJ = FuelRegistry.heatEnergyPerMilliBucket("steam");
        assertEquals(steamJ * 1.5, tank.drainEnergy(steamJ * 1.5), 1e-9);
        assertEquals(3, tank.getAmountMb());
        assertEquals(0.5, tank.getFixupMb(), 1e-9);

        // setState clamping and sanitization
        tank.setState("eln:diesel", 500, Double.NaN);
        assertEquals(100, tank.getAmountMb());
        assertEquals(0.0, tank.getFixupMb(), 1e-12);

        tank.setState("  ", 10, -1.0);
        assertNull(tank.getFluidId());
        assertEquals(0, tank.getAmountMb());
        assertEquals(0.0, tank.getFixupMb(), 1e-12);
    }

    // -------------------------------------------------------------------------
    // 3. FluidPipeCore boundary tests
    // -------------------------------------------------------------------------

    @Test
    void fluidPipeCoreBoundaryEqualizationAndSafety() {
        FluidPipeCore pipe = new FluidPipeCore();

        // Empty pipe never pushes
        assertEquals(0, pipe.computeEqualizePushMb(0, 1000, true));
        assertEquals(0, pipe.computeEqualizePushMb(0, 16000, false));

        pipe.getBuffer().fill("eln:cold_water", 500, false);

        // Invalid or full/overfilled neighbor capacity
        assertEquals(0, pipe.computeEqualizePushMb(0, 0, true));
        assertEquals(0, pipe.computeEqualizePushMb(0, -10, false));
        assertEquals(0, pipe.computeEqualizePushMb(1000, 1000, true));
        assertEquals(0, pipe.computeEqualizePushMb(1200, 1000, true));

        // Pipe-to-pipe diff boundaries: diff=1 -> 0, diff=2 -> 1, diff=3 -> 1
        assertEquals(0, pipe.computeEqualizePushMb(499, 1000, true));
        assertEquals(1, pipe.computeEqualizePushMb(498, 1000, true));
        assertEquals(1, pipe.computeEqualizePushMb(497, 1000, true));

        // Space-limited pipe-to-pipe push
        assertEquals(2, pipe.computeEqualizePushMb(490, 492, true));

        // Non-pipe tank with small buffer vs small space
        FluidPipeCore smallPipe = new FluidPipeCore();
        smallPipe.getBuffer().fill("eln:hot_water", 45, false);
        assertEquals(45, smallPipe.computeEqualizePushMb(0, 16000, false));
        assertEquals(20, smallPipe.computeEqualizePushMb(80, 100, false));
    }

    // -------------------------------------------------------------------------
    // 4. Assets, blockstates, models, textures, loot tables & lang verification
    // -------------------------------------------------------------------------

    @Test
    void fluidAssetsLootTablesAndLocalizationsAreValidAndComplete() throws IOException {
        Path resources = Path.of("src", "main", "resources");

        // Blockstates
        JsonObject pipeState = readJson(resources.resolve("assets/eln/blockstates/fluid_pipe.json"));
        assertTrue(pipeState.has("multipart"));
        assertEquals(7, pipeState.getAsJsonArray("multipart").size());

        JsonObject tankState = readJson(resources.resolve("assets/eln/blockstates/fluid_tank.json"));
        assertTrue(tankState.getAsJsonObject("variants").has(""));

        // Block & Item models
        List<String> blockModels = List.of("fluid_tank", "fluid_pipe_core", "fluid_pipe_arm");
        for (String model : blockModels) {
            readJson(resources.resolve("assets/eln/models/block/" + model + ".json"));
        }

        List<String> itemModels = List.of(
                "fluid_tank", "fluid_pipe",
                "hot_water_bucket", "cold_water_bucket", "gasoline_bucket", "diesel_bucket", "steam_bucket"
        );
        for (String model : itemModels) {
            readJson(resources.resolve("assets/eln/models/item/" + model + ".json"));
        }

        // Fluid textures + mcmeta
        for (String tex : List.of("hot_water_still", "hot_water_flow", "cold_water_still", "cold_water_flow")) {
            Path png = resources.resolve("assets/eln/textures/block/fluids/" + tex + ".png");
            Path mcmeta = resources.resolve("assets/eln/textures/block/fluids/" + tex + ".png.mcmeta");
            assertTrue(Files.isRegularFile(png) && Files.size(png) > 0, "Missing/empty texture: " + png);
            readJson(mcmeta);
        }

        // Loot tables
        for (String block : List.of("fluid_tank", "fluid_pipe")) {
            JsonObject loot = readJson(resources.resolve("data/eln/loot_tables/blocks/" + block + ".json"));
            assertEquals("minecraft:block", loot.get("type").getAsString());
        }

        // Localization keys in both en_us and ru_ru
        List<String> expectedLangKeys = List.of(
                "block.eln.fluid_tank",
                "block.eln.fluid_pipe",
                "item.eln.hot_water_bucket",
                "item.eln.cold_water_bucket",
                "item.eln.gasoline_bucket",
                "item.eln.diesel_bucket",
                "item.eln.steam_bucket",
                "fluid_type.eln.hot_water",
                "fluid_type.eln.cold_water",
                "fluid_type.eln.gasoline",
                "fluid_type.eln.diesel",
                "fluid_type.eln.steam"
        );
        for (String lang : List.of("en_us", "ru_ru")) {
            JsonObject langJson = readJson(resources.resolve("assets/eln/lang/" + lang + ".json"));
            for (String key : expectedLangKeys) {
                assertTrue(langJson.has(key), "Missing " + lang + " key: " + key);
                assertFalse(langJson.get(key).getAsString().isBlank(), "Blank " + lang + " key: " + key);
            }
        }
    }

    private static JsonObject readJson(Path path) throws IOException {
        assertTrue(Files.isRegularFile(path), "Missing JSON file: " + path);
        String raw = Files.readString(path, StandardCharsets.UTF_8);
        return JsonParser.parseString(raw).getAsJsonObject();
    }
}
