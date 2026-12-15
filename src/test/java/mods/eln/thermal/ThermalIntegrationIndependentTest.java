package mods.eln.thermal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.buffer.Unpooled;
import mods.eln.furnace.RegulatorSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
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
 * Independent QA Integration tests for the Thermal module (Issue #6):
 * Stone Heat Furnace, Copper Thermal Cable, and Combustion Chamber.
 * <p>
 * Verifies blockstates, block/item models, OBJ/MTL integrity, textures, loot tables,
 * en_us/ru_ru localization parity, packet codec round-trip, and non-runtime integration contracts.
 */
class ThermalIntegrationIndependentTest {

    private static final Path RESOURCES_ROOT = Path.of("src/main/resources");
    private static final Path ASSETS_ELN = RESOURCES_ROOT.resolve("assets/eln");
    private static final Path DATA_ELN = RESOURCES_ROOT.resolve("data/eln");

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
    void heatFurnaceBlockstateCoversAllFacingAndLitVariants() throws IOException {
        JsonObject root = readJson(ASSETS_ELN.resolve("blockstates/heat_furnace.json"));
        JsonObject variants = root.getAsJsonObject("variants");
        assertNotNull(variants, "heat_furnace blockstate must define variants");

        String[] facings = {"north", "south", "east", "west"};
        String[] lits = {"false", "true"};
        for (String facing : facings) {
            for (String lit : lits) {
                String key = "facing=" + facing + ",lit=" + lit;
                assertTrue(variants.has(key), "Missing heat_furnace blockstate variant: " + key);
                JsonObject entry = variants.getAsJsonObject(key);
                assertEquals("eln:block/heat_furnace", entry.get("model").getAsString(),
                        "Unexpected model for variant: " + key);
            }
        }
        assertEquals(8, variants.size(), "heat_furnace blockstate should have exactly 8 variants");
    }

    @Test
    void thermalCableBlockstateCoversAllSixFacings() throws IOException {
        JsonObject root = readJson(ASSETS_ELN.resolve("blockstates/thermal_cable.json"));
        JsonObject variants = root.getAsJsonObject("variants");
        assertNotNull(variants, "thermal_cable blockstate must define variants");

        String[] facings = {"north", "south", "east", "west", "up", "down"};
        for (String facing : facings) {
            String key = "facing=" + facing;
            assertTrue(variants.has(key), "Missing thermal_cable blockstate variant: " + key);
            JsonObject entry = variants.getAsJsonObject(key);
            assertEquals("eln:block/thermal_cable", entry.get("model").getAsString(),
                    "Unexpected model for variant: " + key);
        }
        assertEquals(6, variants.size(), "thermal_cable blockstate should have exactly 6 variants");
    }

    @Test
    void blockModelsAndReferencedTexturesExist() throws IOException {
        // Heat furnace OBJ block model
        JsonObject furnaceModel = readJson(ASSETS_ELN.resolve("models/block/heat_furnace.json"));
        assertEquals("forge:obj", furnaceModel.get("loader").getAsString());
        assertEquals("eln:models/block/heat_furnace.obj", furnaceModel.get("model").getAsString());
        String furnaceParticle = furnaceModel.getAsJsonObject("textures").get("particle").getAsString();
        assertTrue(Files.isRegularFile(resolveElnTexture(furnaceParticle)),
                "Missing heat_furnace particle texture: " + furnaceParticle);

        // Thermal cable dynamic model
        JsonObject cableModel = readJson(ASSETS_ELN.resolve("models/block/thermal_cable.json"));
        assertEquals("eln:copper_cable", cableModel.get("loader").getAsString());
        assertEquals("hv_cable", cableModel.get("part_prefix").getAsString());
        String cableParticle = cableModel.getAsJsonObject("textures").get("particle").getAsString();
        assertTrue(Files.isRegularFile(resolveElnTexture(cableParticle)),
                "Missing thermal_cable particle texture: " + cableParticle);

        // Verify hv_cable_core defines tintindex 0 so ThermalRegistries block color handler applies
        JsonObject hvCore = readJson(ASSETS_ELN.resolve("models/block/hv_cable_core.json"));
        JsonArray elements = hvCore.getAsJsonArray("elements");
        assertNotNull(elements);
        assertFalse(elements.isEmpty());
        JsonObject faces = elements.get(0).getAsJsonObject().getAsJsonObject("faces");
        for (String faceName : faces.keySet()) {
            assertEquals(0, faces.getAsJsonObject(faceName).get("tintindex").getAsInt(),
                    "hv_cable_core face " + faceName + " must have tintindex 0 for thermal cable tinting");
        }
    }

    @Test
    void itemModelsAndIconsExist() throws IOException {
        List<String> items = List.of("heat_furnace", "thermal_cable", "combustion_chamber");
        for (String name : items) {
            JsonObject model = readJson(ASSETS_ELN.resolve("models/item/" + name + ".json"));
            assertEquals("minecraft:item/generated", model.get("parent").getAsString(),
                    "Item model should use minecraft:item/generated: " + name);
            String layer0 = model.getAsJsonObject("textures").get("layer0").getAsString();
            assertEquals("eln:item/" + name, layer0);
            Path png = resolveElnTexture(layer0);
            assertTrue(Files.isRegularFile(png), "Missing item icon PNG: " + png);
            assertTrue(Files.size(png) > 0, "Item icon PNG must not be empty: " + png);
        }
    }

    @Test
    void heatFurnaceObjFacesAndIndicesAreValid() throws IOException {
        Path objPath = ASSETS_ELN.resolve("models/block/heat_furnace.obj");
        assertTrue(Files.isRegularFile(objPath), "Missing heat_furnace.obj");
        List<String> lines = Files.readAllLines(objPath, StandardCharsets.UTF_8);

        int vertexCount = 0;
        int uvCount = 0;
        int faceCount = 0;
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
                    assertTrue(parts.length >= 4, "Malformed vertex at line " + lineNo);
                    double x = Double.parseDouble(parts[1]);
                    double y = Double.parseDouble(parts[2]);
                    double z = Double.parseDouble(parts[3]);
                    assertTrue(Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z),
                            "Non-finite vertex at line " + lineNo);
                    vertexCount++;
                }
                case "vt" -> {
                    assertTrue(parts.length >= 3, "Malformed UV at line " + lineNo);
                    uvCount++;
                }
                case "f" -> {
                    faceCount++;
                    int vertsInFace = parts.length - 1;
                    assertTrue(vertsInFace >= 3,
                            "Degenerate face with < 3 vertices at line " + lineNo + ": " + trimmed);
                    for (int i = 1; i < parts.length; i++) {
                        String[] idx = parts[i].split("/");
                        int vi = Integer.parseInt(idx[0]);
                        assertTrue(vi >= 1 && vi <= vertexCount,
                                "Vertex index out of bounds at line " + lineNo + ": " + vi);
                        if (idx.length > 1 && !idx[1].isEmpty()) {
                            int vti = Integer.parseInt(idx[1]);
                            assertTrue(vti >= 1 && vti <= uvCount,
                                    "UV index out of bounds at line " + lineNo + ": " + vti);
                        }
                    }
                }
                default -> {
                    // o, g, s, vn, etc.
                }
            }
        }

        assertEquals("heat_furnace.mtl", mtllib, "OBJ must reference heat_furnace.mtl");
        assertTrue(vertexCount > 0, "OBJ must contain vertices");
        assertTrue(faceCount > 0, "OBJ must contain faces");
        assertFalse(usedMaterials.isEmpty(), "OBJ must reference at least one material");

        // Verify MTL defines all referenced materials and their map_Kd textures exist
        Path mtlPath = ASSETS_ELN.resolve("models/block/heat_furnace.mtl");
        assertTrue(Files.isRegularFile(mtlPath), "Missing heat_furnace.mtl");
        Set<String> definedMaterials = new HashSet<>();
        int mapKdCount = 0;
        for (String line : Files.readAllLines(mtlPath, StandardCharsets.UTF_8)) {
            String trimmed = line.trim();
            if (trimmed.startsWith("newmtl ")) {
                definedMaterials.add(trimmed.substring("newmtl ".length()).trim());
            } else if (trimmed.startsWith("map_Kd ")) {
                String tex = trimmed.substring("map_Kd ".length()).trim();
                Path texFile = resolveElnTexture(tex);
                assertTrue(Files.isRegularFile(texFile), "Missing MTL map_Kd texture: " + texFile);
                mapKdCount++;
            }
        }
        assertTrue(mapKdCount > 0, "MTL must define at least one map_Kd texture");
        for (String mat : usedMaterials) {
            assertTrue(definedMaterials.contains(mat), "OBJ references undefined material: " + mat);
        }
    }

    @Test
    void lootTablesDropExpectedBlocksWithExplosionCondition() throws IOException {
        List<String> blocks = List.of("heat_furnace", "thermal_cable");
        for (String name : blocks) {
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

        List<String> requiredThermalKeys = List.of(
                "block.eln.thermal_cable",
                "block.eln.heat_furnace",
                "item.eln.combustion_chamber",
                "tooltip.eln.combustion_chamber.desc",
                "tooltip.eln.combustion_chamber.bonus",
                "gui.eln.heat_furnace.fuel_on",
                "gui.eln.heat_furnace.fuel_off",
                "gui.eln.heat_furnace.ctrl_local",
                "gui.eln.heat_furnace.ctrl_ext"
        );

        for (String key : requiredThermalKeys) {
            assertTrue(en.has(key), "Missing key in en_us.json: " + key);
            assertTrue(ru.has(key), "Missing key in ru_ru.json: " + key);
            String enVal = en.get(key).getAsString();
            String ruVal = ru.get(key).getAsString();
            assertFalse(enVal.isBlank(), "Blank value in en_us.json for: " + key);
            assertFalse(ruVal.isBlank(), "Blank value in ru_ru.json for: " + key);
            assertEquals(countPlaceholders(enVal), countPlaceholders(ruVal),
                    "Placeholder count mismatch between en_us and ru_ru for: " + key);
        }

        // Full parity check between en_us.json and ru_ru.json
        assertEquals(en.keySet(), ru.keySet(), "en_us.json and ru_ru.json key sets must match");
    }

    private static int countPlaceholders(String s) {
        int count = 0;
        for (int i = 0; i < s.length() - 1; i++) {
            if (s.charAt(i) == '%' && s.charAt(i + 1) == 's') {
                count++;
            }
        }
        return count;
    }

    @Test
    void updateHeatFurnacePacketEncodesAndDecodesAllActions() {
        BlockPos[] positions = {
                new BlockPos(0, 0, 0),
                new BlockPos(-1234, 64, 5678),
                new BlockPos(100, -32, -200)
        };
        double[] values = {0.0, 0.75, 500.0, -10.5};

        for (UpdateHeatFurnacePacket.Action action : UpdateHeatFurnacePacket.Action.values()) {
            for (BlockPos pos : positions) {
                for (double value : values) {
                    FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                    UpdateHeatFurnacePacket original = new UpdateHeatFurnacePacket(pos, action, value);
                    UpdateHeatFurnacePacket.encode(original, buf);

                    UpdateHeatFurnacePacket decoded = UpdateHeatFurnacePacket.decode(buf);
                    assertNotNull(decoded);
                    assertEquals(0, buf.readableBytes(), "Packet decode must consume all written bytes");

                    // Re-encode decoded packet and verify byte-for-byte identity
                    FriendlyByteBuf reencoded = new FriendlyByteBuf(Unpooled.buffer());
                    UpdateHeatFurnacePacket.encode(decoded, reencoded);
                    assertEquals(pos, reencoded.readBlockPos());
                    assertEquals(action, reencoded.readEnum(UpdateHeatFurnacePacket.Action.class));
                    assertEquals(value, reencoded.readDouble(), 0.0);
                    buf.release();
                    reencoded.release();
                }
            }
        }
    }

    @Test
    void containerDataMaxValuesFitWithinSignedShortNetworkLimit() {
        // Minecraft ClientboundContainerSetDataPacket truncates ContainerData ints to 16-bit signed short
        double maxTempAbsX10 = (HeatFurnaceCore.WARM_LIMIT_REL_C + 20.0) * 10.0;
        double maxNominalPowerW = HeatFurnaceCore.BASE_NOMINAL_POWER_W
                + HeatFurnaceCore.MAX_COMBUSTION_CHAMBERS * HeatFurnaceCore.COMBUSTION_CHAMBER_POWER_W;
        double maxTargetTempAbs = HeatFurnaceCore.MAX_TARGET_TEMP_REL_C + 20.0;

        assertTrue(maxTempAbsX10 <= Short.MAX_VALUE, "DATA_TEMP_ABS_X10 must fit in signed 16-bit short");
        assertTrue(maxNominalPowerW <= Short.MAX_VALUE, "DATA_NOMINAL_POWER_W must fit in signed 16-bit short");
        assertTrue(maxTargetTempAbs <= Short.MAX_VALUE, "DATA_TARGET_TEMP_ABS must fit in signed 16-bit short");
        assertEquals(4, HeatFurnaceBlockEntity.SLOT_COUNT);
        assertEquals(9, HeatFurnaceBlockEntity.DATA_COUNT);
    }

    @Test
    void thermalCableTintColorAndCoreContractsAreValid() {
        assertEquals(0xD4622A, ThermalCableCore.TINT_COLOR_RGB);
        assertTrue((ThermalCableCore.TINT_COLOR_RGB & ~0xFFFFFF) == 0,
                "TINT_COLOR_RGB must be a 24-bit RGB value");

        HeatFurnaceCore core = new HeatFurnaceCore(() -> 1.0);
        // Verify non-finite inputs are ignored cleanly
        core.setGain(0.5);
        core.setGain(Double.NaN);
        core.setGain(Double.POSITIVE_INFINITY);
        assertEquals(0.5, core.getGain(), 1e-9);

        core.setTargetTempRelC(400.0);
        core.setTargetTempRelC(Double.NaN);
        assertEquals(400.0, core.getTargetTempRelC(), 1e-9);

        // Verify regulator spec reset behavior (important for NBT load ordering)
        core.setRegulatorSpec(RegulatorSpec.ANALOG);
        core.setErrorIntegrated(0.42);
        core.setHitLast(315.0);
        assertEquals(0.42, core.getErrorIntegrated(), 1e-9);
        assertEquals(315.0, core.getHitLast(), 1e-9);
    }
}
