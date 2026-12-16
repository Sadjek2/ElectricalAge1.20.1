package mods.eln.thermal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mods.eln.sim.Simulator;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent QA Integration tests for 50V/200V Heat Turbines and Thermal Heat Exchanger:
 * blockstates, block/item models, OBJ/MTL geometry &amp; materials, textures, loot tables,
 * localization parity, directional block ports, and core persistence/tank contracts.
 */
class TurbineExchangerIntegrationIndependentTest {

    private static final Path RESOURCES_ROOT = Path.of("src/main/resources");
    private static final Path ASSETS_ELN = RESOURCES_ROOT.resolve("assets/eln");
    private static final Path DATA_ELN = RESOURCES_ROOT.resolve("data/eln");
    private static final List<String> ALL_BLOCKS = List.of(
            "heat_turbine_50v",
            "heat_turbine_200v",
            "thermal_heat_exchanger"
    );

    private static JsonObject readJson(Path path) throws IOException {
        assertTrue(Files.isRegularFile(path), "Expected JSON resource to exist: " + path);
        String content = Files.readString(path, StandardCharsets.UTF_8);
        JsonElement parsed = JsonParser.parseString(content);
        assertTrue(parsed.isJsonObject(), "Expected JSON object in: " + path);
        return parsed.getAsJsonObject();
    }

    private static Path resolveElnTexture(String resourceLoc) {
        assertTrue(resourceLoc.startsWith("eln:"), "Expected eln: texture reference, got: " + resourceLoc);
        String rel = resourceLoc.substring("eln:".length());
        return ASSETS_ELN.resolve("textures").resolve(rel + ".png");
    }

    @Test
    void blockstatesCoverAllHorizontalFacingsForTurbinesAndExchanger() throws IOException {
        String[] facings = {"north", "east", "south", "west"};
        for (String name : ALL_BLOCKS) {
            JsonObject root = readJson(ASSETS_ELN.resolve("blockstates/" + name + ".json"));
            JsonObject variants = root.getAsJsonObject("variants");
            assertNotNull(variants, name + " blockstate must define variants");
            assertEquals(4, variants.size(), name + " blockstate should have exactly 4 horizontal variants");
            for (String facing : facings) {
                String key = "facing=" + facing;
                assertTrue(variants.has(key), "Missing variant " + key + " in " + name);
                JsonObject entry = variants.getAsJsonObject(key);
                assertEquals("eln:block/" + name, entry.get("model").getAsString(),
                        "Unexpected model for " + name + " variant " + key);
            }
        }
    }

    @Test
    void blockModelsUseForgeObjAndParticleTexturesExist() throws IOException {
        for (String name : ALL_BLOCKS) {
            JsonObject model = readJson(ASSETS_ELN.resolve("models/block/" + name + ".json"));
            assertEquals("forge:obj", model.get("loader").getAsString(), name + " must use forge:obj loader");
            assertEquals("eln:models/block/" + name + ".obj", model.get("model").getAsString());
            assertTrue(model.has("flip_v") && model.get("flip_v").getAsBoolean(),
                    name + " block model must set flip_v: true");
            assertTrue(model.has("emissive_ambient") && !model.get("emissive_ambient").getAsBoolean(),
                    name + " block model must set emissive_ambient: false");
            String particle = model.getAsJsonObject("textures").get("particle").getAsString();
            Path png = resolveElnTexture(particle);
            assertTrue(Files.isRegularFile(png), "Missing particle texture for " + name + ": " + png);
            assertTrue(Files.size(png) > 0, "Empty particle texture for " + name + ": " + png);
        }
    }

    @Test
    void itemModelsAndIconsExist() throws IOException {
        for (String turbine : List.of("heat_turbine_50v", "heat_turbine_200v")) {
            JsonObject model = readJson(ASSETS_ELN.resolve("models/item/" + turbine + ".json"));
            assertEquals("minecraft:item/generated", model.get("parent").getAsString());
            String layer0 = model.getAsJsonObject("textures").get("layer0").getAsString();
            assertEquals("eln:item/" + turbine, layer0);
            Path png = resolveElnTexture(layer0);
            assertTrue(Files.isRegularFile(png), "Missing item icon PNG: " + png);
            assertTrue(Files.size(png) > 0, "Empty item icon PNG: " + png);
        }

        JsonObject exchangerItem = readJson(ASSETS_ELN.resolve("models/item/thermal_heat_exchanger.json"));
        assertEquals("eln:block/thermal_heat_exchanger", exchangerItem.get("parent").getAsString());
    }

    @Test
    void objAndMtlGeometryMaterialsAndBoundsAreValid() throws IOException {
        for (String name : ALL_BLOCKS) {
            Path objPath = ASSETS_ELN.resolve("models/block/" + name + ".obj");
            assertTrue(Files.isRegularFile(objPath), "Missing OBJ file: " + objPath);
            List<String> lines = Files.readAllLines(objPath, StandardCharsets.UTF_8);

            int vertexCount = 0;
            int uvCount = 0;
            int normalCount = 0;
            int faceCount = 0;
            double minX = Double.POSITIVE_INFINITY;
            double maxX = Double.NEGATIVE_INFINITY;
            double minY = Double.POSITIVE_INFINITY;
            double maxY = Double.NEGATIVE_INFINITY;
            double minZ = Double.POSITIVE_INFINITY;
            double maxZ = Double.NEGATIVE_INFINITY;
            String mtllib = null;
            Set<String> usedMaterials = new HashSet<>();

            for (int lineNo = 1; lineNo <= lines.size(); lineNo++) {
                String trimmed = lines.get(lineNo - 1).trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                String[] parts = trimmed.split("\\s+");
                switch (parts[0]) {
                    case "mtllib" -> mtllib = parts[1];
                    case "usemtl" -> usedMaterials.add(parts[1]);
                    case "v" -> {
                        assertTrue(parts.length >= 4, name + " malformed vertex at line " + lineNo);
                        double x = Double.parseDouble(parts[1]);
                        double y = Double.parseDouble(parts[2]);
                        double z = Double.parseDouble(parts[3]);
                        assertTrue(Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z),
                                name + " non-finite vertex at line " + lineNo);
                        minX = Math.min(minX, x);
                        maxX = Math.max(maxX, x);
                        minY = Math.min(minY, y);
                        maxY = Math.max(maxY, y);
                        minZ = Math.min(minZ, z);
                        maxZ = Math.max(maxZ, z);
                        vertexCount++;
                    }
                    case "vt" -> uvCount++;
                    case "vn" -> normalCount++;
                    case "f" -> {
                        faceCount++;
                        int vertsInFace = parts.length - 1;
                        assertTrue(vertsInFace >= 3,
                                name + " degenerate face (<3 vertices) at line " + lineNo + ": " + trimmed);
                        for (int i = 1; i < parts.length; i++) {
                            String[] idx = parts[i].split("/");
                            int vi = Integer.parseInt(idx[0]);
                            assertTrue(vi >= 1 && vi <= vertexCount,
                                    name + " vertex index out of bounds at line " + lineNo + ": " + vi);
                            if (idx.length > 1 && !idx[1].isEmpty()) {
                                int vti = Integer.parseInt(idx[1]);
                                assertTrue(vti >= 1 && vti <= uvCount,
                                        name + " UV index out of bounds at line " + lineNo + ": " + vti);
                            }
                            if (idx.length > 2 && !idx[2].isEmpty()) {
                                int vni = Integer.parseInt(idx[2]);
                                assertTrue(vni >= 1 && vni <= normalCount,
                                        name + " normal index out of bounds at line " + lineNo + ": " + vni);
                            }
                        }
                    }
                    default -> {
                    }
                }
            }

            assertEquals(name + ".mtl", mtllib, name + " OBJ must reference " + name + ".mtl");
            assertTrue(vertexCount > 0 && faceCount > 0, name + " OBJ must have vertices and faces");
            assertFalse(usedMaterials.isEmpty(), name + " OBJ must reference at least one material");
            assertTrue(minY >= -1e-4, name + " OBJ minY must be >= 0.0, got " + minY);
            // Forge 1.20.1 OBJ block models are authored in [0, 1] block space (pivot at (0.5, 0.5, 0.5))
            assertTrue(minX >= -1e-4 && maxX <= 1.0 + 1e-4,
                    name + " OBJ X bounds must be within [0.0, 1.0], got [" + minX + ", " + maxX + "]");
            assertTrue(minZ >= -1e-4 && maxZ <= 1.0 + 1e-4,
                    name + " OBJ Z bounds must be within [0.0, 1.0], got [" + minZ + ", " + maxZ + "]");

            // Verify MTL
            Path mtlPath = ASSETS_ELN.resolve("models/block/" + name + ".mtl");
            assertTrue(Files.isRegularFile(mtlPath), "Missing MTL file: " + mtlPath);
            Set<String> definedMaterials = new HashSet<>();
            int mapKdCount = 0;
            boolean hasKdOne = false;
            for (String line : Files.readAllLines(mtlPath, StandardCharsets.UTF_8)) {
                String trimmed = line.trim();
                assertFalse(trimmed.startsWith("map_d "),
                        name + ".mtl must not contain map_d directive: " + trimmed);
                if (trimmed.startsWith("newmtl ")) {
                    definedMaterials.add(trimmed.substring("newmtl ".length()).trim());
                } else if (trimmed.startsWith("Kd ")) {
                    String[] kd = trimmed.split("\\s+");
                    assertEquals(4, kd.length, name + ".mtl malformed Kd: " + trimmed);
                    assertEquals(1.0, Double.parseDouble(kd[1]), 1e-6, name + ".mtl Kd.r must be 1.0");
                    assertEquals(1.0, Double.parseDouble(kd[2]), 1e-6, name + ".mtl Kd.g must be 1.0");
                    assertEquals(1.0, Double.parseDouble(kd[3]), 1e-6, name + ".mtl Kd.b must be 1.0");
                    hasKdOne = true;
                } else if (trimmed.startsWith("map_Kd ")) {
                    String tex = trimmed.substring("map_Kd ".length()).trim();
                    Path texFile = resolveElnTexture(tex);
                    assertTrue(Files.isRegularFile(texFile), "Missing MTL map_Kd texture: " + texFile);
                    assertTrue(Files.size(texFile) > 0, "Empty MTL map_Kd texture: " + texFile);
                    mapKdCount++;
                }
            }
            assertTrue(hasKdOne, name + ".mtl must specify Kd 1.0 1.0 1.0");
            assertTrue(mapKdCount > 0, name + ".mtl must define at least one map_Kd texture");
            for (String mat : usedMaterials) {
                assertTrue(definedMaterials.contains(mat),
                        name + ".obj references undefined material in MTL: " + mat);
            }
        }
    }

    @Test
    void noStrayUnreferencedTexPngInBlockTextures() {
        Path strayTex = ASSETS_ELN.resolve("textures/block/tex.png");
        assertFalse(Files.exists(strayTex),
                "Stray unreferenced texture src/main/resources/assets/eln/textures/block/tex.png should be removed");
    }

    @Test
    void lootTablesDropExpectedBlocksWithExplosionCondition() throws IOException {
        for (String name : ALL_BLOCKS) {
            JsonObject loot = readJson(DATA_ELN.resolve("loot_tables/blocks/" + name + ".json"));
            assertEquals("minecraft:block", loot.get("type").getAsString());
            JsonArray pools = loot.getAsJsonArray("pools");
            assertNotNull(pools);
            assertEquals(1, pools.size());
            JsonObject pool = pools.get(0).getAsJsonObject();
            JsonArray entries = pool.getAsJsonArray("entries");
            assertEquals(1, entries.size());
            JsonObject entry = entries.get(0).getAsJsonObject();
            assertEquals("minecraft:item", entry.get("type").getAsString());
            assertEquals("eln:" + name, entry.get("name").getAsString());
            JsonArray conditions = pool.getAsJsonArray("conditions");
            assertNotNull(conditions);
            assertEquals("minecraft:survives_explosion",
                    conditions.get(0).getAsJsonObject().get("condition").getAsString());
        }
    }

    @Test
    void localizationKeysExistAndMatchAcrossEnUsAndRuRu() throws IOException {
        JsonObject en = readJson(ASSETS_ELN.resolve("lang/en_us.json"));
        JsonObject ru = readJson(ASSETS_ELN.resolve("lang/ru_ru.json"));

        for (String name : ALL_BLOCKS) {
            String key = "block.eln." + name;
            assertTrue(en.has(key), "Missing key in en_us.json: " + key);
            assertTrue(ru.has(key), "Missing key in ru_ru.json: " + key);
            assertFalse(en.get(key).getAsString().isBlank(), "Blank en_us value for " + key);
            assertFalse(ru.get(key).getAsString().isBlank(), "Blank ru_ru value for " + key);
        }
        assertEquals(en.keySet(), ru.keySet(), "en_us.json and ru_ru.json key sets must match");
    }

    @Test
    void thermalNetworkSlowLoadCompatibilityAcrossFurnaceCableTurbineAndExchanger() {
        // WorldCircuitManager only forms ThermalConnection when thermalA.isSlow() == thermalB.isSlow()
        HeatFurnaceCore furnace = new HeatFurnaceCore(() -> 1.0);
        ThermalCableCore cable = new ThermalCableCore(() -> 1.0);
        HeatTurbineCore turbine50 = new HeatTurbineCore(HeatTurbineTier.LV_50V, () -> 1.0);
        HeatTurbineCore turbine200 = new HeatTurbineCore(HeatTurbineTier.MV_200V, () -> 1.0);
        ThermalHeatExchangerCore exchanger = new ThermalHeatExchangerCore();

        assertTrue(furnace.getThermalLoad().isSlow(), "HeatFurnace thermalLoad must be slow");
        assertTrue(cable.getThermalLoad().isSlow(), "ThermalCable thermalLoad must be slow");
        assertTrue(turbine50.getWarmLoad().isSlow(), "50V turbine warmLoad must be slow");
        assertTrue(turbine50.getCoolLoad().isSlow(), "50V turbine coolLoad must be slow");
        assertTrue(turbine200.getWarmLoad().isSlow(), "200V turbine warmLoad must be slow");
        assertTrue(turbine200.getCoolLoad().isSlow(), "200V turbine coolLoad must be slow");
        assertTrue(exchanger.getThermalLoad().isSlow(), "ThermalHeatExchanger thermalLoad must be slow");

        assertNotSame(turbine50.getWarmLoad(), turbine50.getCoolLoad(),
                "Turbine warm and cool thermal ports must be distinct ThermalLoad instances");
        assertNotSame(turbine50.getInputLoad(), turbine50.getPositiveLoad(),
                "Turbine external inputLoad and internal positiveLoad must be distinct");
    }

    @Test
    void thermalHeatExchangerCoreTankPersistenceAndPartialFillContracts() {
        ThermalHeatExchangerCore core = new ThermalHeatExchangerCore();

        // Simulate partial fill must not mutate tank
        assertEquals(500, core.fillInput(ThermalHeatExchangerCore.FLUID_WATER, 500, false));
        assertEquals(500, core.fillInput(ThermalHeatExchangerCore.FLUID_WATER, 1000, true));
        assertEquals(500, core.getInputMb(), "Simulated fill must not mutate input tank");

        // Mismatched fluid must be rejected
        assertEquals(0, core.fillInput(ThermalHeatExchangerCore.FLUID_LAVA, 1000, false));
        assertEquals(ThermalHeatExchangerCore.FLUID_WATER, core.getInputFluidId());
        assertEquals(500, core.getInputMb());

        // Unsupported fluid must be rejected
        assertEquals(0, core.fillInput("minecraft:milk", 1000, false));

        // Tank state restoration (as used by NBT load) clamps to capacity and clears on zero/null
        core.setInputTankState(ThermalHeatExchangerCore.FLUID_LAVA, 5000);
        assertEquals(ThermalHeatExchangerCore.TANK_CAPACITY_MB, core.getInputMb());
        core.setInputTankState(ThermalHeatExchangerCore.FLUID_LAVA, 0);
        assertNull(core.getInputFluidId());
        assertEquals(0, core.getInputMb());

        core.setOutputTankState("eln:steam", 2000);
        assertEquals(ThermalHeatExchangerCore.TANK_CAPACITY_MB, core.getOutputMb());
        assertEquals(400, core.drainOutput(400, true));
        assertEquals(ThermalHeatExchangerCore.TANK_CAPACITY_MB, core.getOutputMb(),
                "Simulated drain must not mutate output tank");
        assertEquals(1000, core.drainOutput(1000, false));
        assertNull(core.getOutputFluidId());
        assertEquals(0, core.getOutputMb());

        // Non-finite temperatures must be ignored
        core.setTemperatureRelC(123.0);
        core.setTemperatureRelC(Double.NaN);
        core.setTemperatureRelC(Double.POSITIVE_INFINITY);
        assertEquals(123.0, core.getTemperatureRelC(), 1e-9);
    }

    @Test
    void heatTurbineCoreAttachIdempotencyAndNonFiniteGuards() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        HeatTurbineCore core = new HeatTurbineCore(HeatTurbineTier.LV_50V, () -> 1.0);

        assertEquals("heat_turbine_50v", HeatTurbineTier.LV_50V.registryName());
        assertEquals("heat_turbine_200v", HeatTurbineTier.MV_200V.registryName());

        core.attachToSimulator(sim);
        core.attachToSimulator(sim); // idempotent re-attach
        assertTrue(sim.isRegistered(core.getInputLoad()));
        assertTrue(sim.isRegistered(core.getPositiveLoad()));

        core.setWarmTempRelC(200.0);
        core.setWarmTempRelC(Double.NaN);
        core.setCoolTempRelC(50.0);
        core.setCoolTempRelC(Double.NEGATIVE_INFINITY);
        assertEquals(200.0, core.getWarmTempRelC(), 1e-9);
        assertEquals(50.0, core.getCoolTempRelC(), 1e-9);

        core.detachFromSimulator(sim);
        core.detachFromSimulator(sim); // idempotent double detach
        assertFalse(sim.isRegistered(core.getInputLoad()));
        assertFalse(sim.isRegistered(core.getPositiveLoad()));
    }
}
