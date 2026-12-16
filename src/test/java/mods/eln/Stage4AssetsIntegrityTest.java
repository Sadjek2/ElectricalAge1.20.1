package mods.eln;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mods.eln.cable.HvCableCore;
import mods.eln.cable.HvCableTier;
import mods.eln.client.model.CopperCableBakedModel;
import mods.eln.items.MultimeterItem;
import mods.eln.node.IElnElectricalNode;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies that all Stage 4 blocks use real ported 3D OBJ models (not placeholder cubes),
 * that every MTL material maps to an existing texture, and that HV cables share the
 * surface-mounted {@code eln:copper_cable} dynamic model architecture.
 */
class Stage4AssetsIntegrityTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/eln");

    private static final List<String> OBJ_BLOCK_MODELS = List.of(
            "storage_battery_lv",
            "storage_battery_mv",
            "thermal_dissipator_passive",
            "thermal_dissipator_active",
            "electrical_fuse_holder_empty",
            "electrical_fuse_holder_ok",
            "electrical_fuse_holder_blown",
            "simple_shaft",
            "crankable_shaft",
            "mechanical_generator",
            "macerator_50v",
            "macerator_200v",
            "compressor_50v",
            "compressor_200v",
            "plate_machine_50v",
            "plate_machine_200v",
            "magnetizer_50v",
            "magnetizer_200v"
    );

    private static final List<String> HV_CABLE_TIERS = List.of(
            "hv_cable_200v",
            "hv_cable_800v",
            "hv_cable_3200v"
    );

    private static final List<String> ITEM_ICON_MODELS = List.of(
            "hv_cable_200v",
            "hv_cable_800v",
            "hv_cable_3200v",
            "electrical_fuse_10a_50v",
            "electrical_fuse_20a_50v",
            "electrical_fuse_25a_200v",
            "electrical_fuse_40a_800v",
            "blown_electrical_fuse",
            "battery_charger",
            "crankable_shaft",
            "diode",
            "diode_25a",
            "diode_signal",
            "electrical_breaker",
            "electrical_fuse_holder",
            "electrical_redstone_input",
            "electrical_redstone_output",
            "electrical_relay",
            "electrical_relay_signal",
            "mechanical_generator",
            "power_capacitor",
            "simple_shaft",
            "solar_panel_2x3",
            "solar_panel_2x3_rotating",
            "solar_panel_small",
            "solar_panel_small_rotating",
            "storage_battery_lv",
            "storage_battery_mv",
            "thermal_dissipator_active",
            "thermal_dissipator_passive",
            "macerator_50v",
            "macerator_200v",
            "compressor_50v",
            "compressor_200v",
            "plate_machine_50v",
            "plate_machine_200v",
            "magnetizer_50v",
            "magnetizer_200v",
            "machine_booster"
    );

    @Test
    void allStage4BlocksUseValidObjModelsAndExistingTextures() throws IOException {
        for (String name : OBJ_BLOCK_MODELS) {
            Path jsonPath = ASSETS.resolve("models/block/" + name + ".json");
            assertTrue(Files.exists(jsonPath), "Missing model JSON: " + jsonPath);

            JsonObject json = JsonParser.parseString(Files.readString(jsonPath)).getAsJsonObject();
            assertEquals("forge:obj", json.get("loader").getAsString(), name + " must use forge:obj loader");
            assertTrue(json.get("flip_v").getAsBoolean(), name + " must set flip_v=true");
            assertFalse(json.get("emissive_ambient").getAsBoolean(), name + " must set emissive_ambient=false");
            assertEquals("minecraft:block/block", json.get("parent").getAsString(), name + " should inherit block display transforms");

            String objRef = json.get("model").getAsString();
            assertTrue(objRef.startsWith("eln:"), "Unexpected model namespace: " + objRef);
            Path objPath = ASSETS.resolve(objRef.substring("eln:".length()));
            assertTrue(Files.exists(objPath), "Missing OBJ file: " + objPath);

            List<String> objLines = Files.readAllLines(objPath);
            int faceCount = 0;
            for (int lineIdx = 0; lineIdx < objLines.size(); lineIdx++) {
                String trimmed = objLines.get(lineIdx).trim();
                if (trimmed.startsWith("f ")) {
                    faceCount++;
                    int verts = trimmed.split("\\s+").length - 1;
                    assertTrue(verts == 3 || verts == 4,
                            objPath + ":" + (lineIdx + 1) + " has invalid face vertex count " + verts + " (Forge OBJ requires 3 or 4)");
                }
            }
            assertTrue(faceCount > 0, "OBJ has no faces: " + objPath);

            String mtlName = objLines.stream()
                    .map(String::trim)
                    .filter(l -> l.startsWith("mtllib "))
                    .map(l -> l.substring("mtllib ".length()).trim())
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("No mtllib in " + objPath));

            Path mtlPath = objPath.getParent().resolve(mtlName);
            assertTrue(Files.exists(mtlPath), "Missing MTL file: " + mtlPath);

            String currentMtl = null;
            boolean hasMapKd = false;
            for (String raw : Files.readAllLines(mtlPath)) {
                String line = raw.trim();
                if (line.startsWith("newmtl ")) {
                    if (currentMtl != null) {
                        assertTrue(hasMapKd, mtlPath + " material " + currentMtl + " missing map_Kd");
                    }
                    currentMtl = line.substring("newmtl ".length()).trim();
                    hasMapKd = false;
                } else if (line.startsWith("map_Kd ")) {
                    String texRef = line.substring("map_Kd ".length()).trim();
                    assertTrue(texRef.startsWith("eln:block/"), "Unexpected texture ref in " + mtlPath + ": " + texRef);
                    Path png = ASSETS.resolve("textures/block/" + texRef.substring("eln:block/".length()) + ".png");
                    assertTrue(Files.exists(png), "Missing PNG texture referenced by " + mtlPath + ": " + png);
                    hasMapKd = true;
                }
            }
            if (currentMtl != null) {
                assertTrue(hasMapKd, mtlPath + " material " + currentMtl + " missing map_Kd");
            }
        }
    }

    @Test
    void hvCablesUseSurfaceMountedCopperCableModelArchitecture() throws IOException {
        assertTrue(Files.exists(ASSETS.resolve("textures/block/hv_cable_wire.png")),
                "Missing neutral hv_cable_wire.png texture");

        for (String tier : HV_CABLE_TIERS) {
            Path modelPath = ASSETS.resolve("models/block/" + tier + ".json");
            JsonObject model = JsonParser.parseString(Files.readString(modelPath)).getAsJsonObject();
            assertEquals("eln:copper_cable", model.get("loader").getAsString(), tier + " must use eln:copper_cable loader");
            assertEquals("hv_cable", model.get("part_prefix").getAsString(), tier + " must use hv_cable part_prefix");

            Path bsPath = ASSETS.resolve("blockstates/" + tier + ".json");
            JsonObject bs = JsonParser.parseString(Files.readString(bsPath)).getAsJsonObject();
            assertTrue(bs.has("variants"), tier + " blockstate must use compact 6-variant facing format");
            assertEquals(6, bs.getAsJsonObject("variants").size(), tier + " must have exactly 6 facing variants");
        }

        assertEquals(CopperCableBakedModel.CAP,
                CopperCableBakedModel.resolvePartModel(CopperCableBakedModel.CAP, "hv_cable"),
                "Ceramic terminal cap must stay untinted copper_cable_cap");

        List<ResourceLocation> parts = CopperCableBakedModel.getPartModels();
        assertEquals(19, parts.size(), "Expected 10 copper_cable + 9 hv_cable part models");

        for (ResourceLocation id : parts) {
            Path partJson = ASSETS.resolve("models/" + id.getPath() + ".json");
            assertTrue(Files.exists(partJson), "Missing cable part model: " + partJson);
            if (id.getPath().startsWith("block/hv_cable_")) {
                JsonObject obj = JsonParser.parseString(Files.readString(partJson)).getAsJsonObject();
                for (JsonElement elem : obj.getAsJsonArray("elements")) {
                    JsonObject faces = elem.getAsJsonObject().getAsJsonObject("faces");
                    for (String faceKey : faces.keySet()) {
                        assertEquals(0, faces.getAsJsonObject(faceKey).get("tintindex").getAsInt(),
                                "HV cable part face must have tintindex=0: " + partJson);
                    }
                }
            }
        }
    }

    @Test
    void fuseAndHvCableItemsReferenceExistingNativeTextures() throws IOException {
        for (String item : ITEM_ICON_MODELS) {
            Path itemJson = ASSETS.resolve("models/item/" + item + ".json");
            assertTrue(Files.exists(itemJson), "Missing item model: " + itemJson);
            JsonObject obj = JsonParser.parseString(Files.readString(itemJson)).getAsJsonObject();
            String layer0 = obj.getAsJsonObject("textures").get("layer0").getAsString();
            assertTrue(layer0.startsWith("eln:item/"), item + " must use eln:item/* texture, found: " + layer0);
            Path png = ASSETS.resolve("textures/item/" + layer0.substring("eln:item/".length()) + ".png");
            assertTrue(Files.exists(png), "Missing item icon PNG: " + png);
        }
    }

    @Test
    void hvCableTierColorsMatch1710IconsAndMultimeterProbesGenericNodes() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        assertEquals(0x2878E0, HvCableTier.MV_200V.tintColorRgb(), "200V cable must be blue");
        assertEquals(0xE5A020, HvCableTier.HV_800V.tintColorRgb(), "800V cable must be orange");
        assertEquals(0xD83030, HvCableTier.VHV_3200V.tintColorRgb(), "3200V cable must be red");

        HvCableCore core = new HvCableCore(HvCableTier.MV_200V);
        IElnElectricalNode node = new IElnElectricalNode() {
            @Override
            public BlockPos getNodePos() {
                return BlockPos.ZERO;
            }

            @Override
            public boolean isNodeRemoved() {
                return false;
            }

            @Override
            public boolean canConnectInDirection(Direction direction) {
                return true;
            }

            @Override
            public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
                return direction == Direction.NORTH ? core.getElectricalLoad() : null;
            }

            @Override
            public void attachToSimulator(Simulator simulator) {
            }

            @Override
            public void detachFromSimulator(Simulator simulator) {
            }
        };

        assertSame(core.getElectricalLoad(), MultimeterItem.resolveElectricalLoad(node, Direction.NORTH));
        assertSame(core.getElectricalLoad(), MultimeterItem.resolveElectricalLoad(node, Direction.UP));
    }
}
