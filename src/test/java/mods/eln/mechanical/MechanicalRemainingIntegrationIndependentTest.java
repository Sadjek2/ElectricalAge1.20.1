package mods.eln.mechanical;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.Direction;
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
 * Independent QA integration tests for Mechanical expansion (Issue #10).
 * Verifies asset/JSON contracts, localization, Tachometer float packing &amp; range safety,
 * ShaftDirection mapping, and RollingShaftMachineCore edge cases without MC client startup.
 */
class MechanicalRemainingIntegrationIndependentTest {

    private static final List<String> NEW_BLOCKS = List.of(
            "joint_hub",
            "vertical_hub",
            "flywheel",
            "electrical_motor",
            "tachometer",
            "rolling_shaft_machine"
    );

    private static final Path RESOURCES_ROOT = Path.of("src", "main", "resources");

    private static JsonObject readJson(Path path) throws IOException {
        assertTrue(Files.exists(path), "Missing resource file: " + path);
        String raw = Files.readString(path, StandardCharsets.UTF_8);
        JsonElement parsed = JsonParser.parseString(raw);
        assertTrue(parsed.isJsonObject(), "Expected JSON object in: " + path);
        return parsed.getAsJsonObject();
    }

    @Test
    void allSixBlocksHaveBlockstatesModelsLootTablesAndLocalizations() throws IOException {
        JsonObject enUs = readJson(RESOURCES_ROOT.resolve("assets/eln/lang/en_us.json"));
        JsonObject ruRu = readJson(RESOURCES_ROOT.resolve("assets/eln/lang/ru_ru.json"));

        for (String id : NEW_BLOCKS) {
            JsonObject blockstate = readJson(RESOURCES_ROOT.resolve("assets/eln/blockstates/" + id + ".json"));
            assertTrue(blockstate.has("variants") || blockstate.has("multipart"),
                    "Blockstate must have variants or multipart: " + id);

            JsonObject blockModel = readJson(RESOURCES_ROOT.resolve("assets/eln/models/block/" + id + ".json"));
            if (blockModel.has("loader") && "forge:obj".equals(blockModel.get("loader").getAsString())) {
                String objRef = blockModel.get("model").getAsString();
                assertTrue(objRef.startsWith("eln:"), "OBJ model ref must be in eln namespace: " + objRef);
                Path objPath = RESOURCES_ROOT.resolve("assets/eln/" + objRef.substring("eln:".length()));
                assertTrue(Files.exists(objPath), "Missing OBJ file: " + objPath);

                String objText = Files.readString(objPath, StandardCharsets.UTF_8);
                Matcher mtlMatcher = Pattern.compile("(?m)^mtllib\\s+(.+)$").matcher(objText);
                if (mtlMatcher.find()) {
                    Path mtlPath = objPath.getParent().resolve(mtlMatcher.group(1).trim());
                    assertTrue(Files.exists(mtlPath), "Missing MTL file: " + mtlPath);
                    String mtlText = Files.readString(mtlPath, StandardCharsets.UTF_8);
                    Matcher texMatcher = Pattern.compile("(?m)^map_Kd\\s+(.+)$").matcher(mtlText);
                    while (texMatcher.find()) {
                        String texRef = texMatcher.group(1).trim();
                        if (texRef.startsWith("eln:")) {
                            Path texPath = RESOURCES_ROOT.resolve("assets/eln/textures/" + texRef.substring("eln:".length()) + ".png");
                            assertTrue(Files.exists(texPath), "Missing texture referenced by MTL: " + texPath);
                        }
                    }
                }
            }

            JsonObject itemModel = readJson(RESOURCES_ROOT.resolve("assets/eln/models/item/" + id + ".json"));
            assertEquals("eln:block/" + id, itemModel.get("parent").getAsString(),
                    "Item model parent mismatch for " + id);

            JsonObject loot = readJson(RESOURCES_ROOT.resolve("data/eln/loot_tables/blocks/" + id + ".json"));
            String lootRaw = loot.toString();
            assertTrue(lootRaw.contains("eln:" + id), "Loot table must drop eln:" + id);
            assertTrue(lootRaw.contains("minecraft:survives_explosion"),
                    "Loot table must include survives_explosion for " + id);

            String langKey = "block.eln." + id;
            assertTrue(enUs.has(langKey) && !enUs.get(langKey).getAsString().isBlank(),
                    "Missing en_us localization: " + langKey);
            assertTrue(ruRu.has(langKey) && !ruRu.get(langKey).getAsString().isBlank(),
                    "Missing ru_ru localization: " + langKey);
        }

        for (String guiKey : List.of("gui.eln.tachometer.min", "gui.eln.tachometer.max", "gui.eln.tachometer.apply")) {
            assertTrue(enUs.has(guiKey), "Missing en_us GUI key: " + guiKey);
            assertTrue(ruRu.has(guiKey), "Missing ru_ru GUI key: " + guiKey);
        }
    }

    @Test
    void tachometerMenuFloatPackingRoundTripsAndGuardsNonFinite() {
        float[] samples = {0.0f, 1.5f, 2500.0f, 12345.678f, -42.25f};
        for (float sample : samples) {
            int lo = TachometerMenu.packLow(sample);
            int hi = TachometerMenu.packHigh(sample);
            assertEquals(sample, TachometerMenu.unpackFloat(lo, hi), 1e-6f);
        }

        assertEquals(0.0f, TachometerMenu.unpackFloat(
                TachometerMenu.packLow(Float.NaN), TachometerMenu.packHigh(Float.NaN)));
        assertEquals(0.0f, TachometerMenu.unpackFloat(
                TachometerMenu.packLow(Float.POSITIVE_INFINITY), TachometerMenu.packHigh(Float.POSITIVE_INFINITY)));
    }

    @Test
    void tachometerCoreRangeClampsInvalidAndInvertedBounds() {
        TachometerCore core = new TachometerCore();
        core.setRange(-50.0, ShaftNetwork.ABSOLUTE_MAXIMUM_SHAFT_SPEED + 1000.0);
        assertEquals(0.0, core.getMinRads(), 1e-9);
        assertEquals(ShaftNetwork.ABSOLUTE_MAXIMUM_SHAFT_SPEED, core.getMaxRads(), 1e-9);

        core.setRange(200.0, 100.0);
        assertEquals(200.0, core.getMinRads(), 1e-9);
        assertEquals(200.0, core.getMaxRads(), 1e-9);

        core.setRange(Double.NaN, Double.POSITIVE_INFINITY);
        assertEquals(200.0, core.getMinRads(), 1e-9);
        assertEquals(200.0, core.getMaxRads(), 1e-9);
    }

    @Test
    void shaftDirectionMappingIsBijectiveWithMinecraftDirection() {
        for (Direction dir : Direction.values()) {
            ShaftDirection shaftDir = SimpleShaftBlockEntity.fromMcDirection(dir);
            assertEquals(dir, SimpleShaftBlockEntity.toMcDirection(shaftDir));
        }
        assertEquals(ShaftDirection.EAST, SimpleShaftBlockEntity.fromMcDirection(Direction.NORTH.getClockWise()));
        assertEquals(ShaftDirection.WEST, SimpleShaftBlockEntity.fromMcDirection(Direction.NORTH.getCounterClockWise()));
    }

    @Test
    void rollingShaftMachineCoreHandlesZeroEnergyAndProgressClamping() {
        RollingShaftMachineCore core = new RollingShaftMachineCore();
        core.setProgressJ(-100.0);
        assertEquals(0.0, core.getProgressJ(), 1e-9);
        assertEquals(0.0, core.getProgressNormalized(), 1e-9);

        ShaftElement dummy = new ShaftElement() {
            private ShaftNetwork net;
            @Override public double getShaftMass() { return 10.0; }
            @Override public List<ShaftDirection> getShaftConnectivity() { return List.of(ShaftDirection.EAST, ShaftDirection.WEST); }
            @Override public ShaftNetwork getShaft(ShaftDirection dir) { return net; }
            @Override public void setShaft(ShaftDirection dir, ShaftNetwork net) { this.net = net; }
            @Override public ShaftElement getNeighborElement(ShaftDirection dir) { return null; }
            @Override public boolean isShaftElementDestructing() { return false; }
        };
        ShaftNetwork shaft = new ShaftNetwork(dummy, ShaftDirection.EAST);
        shaft.setRads(0.0);

        assertFalse(core.step(0.05, shaft, true, 1000.0));
        assertFalse(core.isActive());
        assertEquals(0.0, core.getLastPowerW(), 1e-9);
        assertEquals(0.0, shaft.getEnergy(), 1e-9);
    }
}
