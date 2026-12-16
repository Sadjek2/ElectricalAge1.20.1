package mods.eln.mechanical;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mods.eln.blocks.IElnConnectable;
import mods.eln.node.IElnElectricalNode;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent QA Integration tests for Mechanical Expansion (#10):
 * Clutch, 200V Wind Turbine, and 50V Water Turbine.
 */
class MechanicalExpansionIntegrationIndependentTest {

    private static final Path RESOURCES_ROOT = Path.of("src/main/resources");
    private static final Path ASSETS_ELN = RESOURCES_ROOT.resolve("assets/eln");
    private static final Path DATA_ELN = RESOURCES_ROOT.resolve("data/eln");
    private static final List<String> BLOCK_NAMES = List.of("clutch", "wind_turbine", "water_turbine");

    private static JsonObject readJson(Path path) throws IOException {
        assertTrue(Files.isRegularFile(path), "Missing JSON resource: " + path);
        String content = Files.readString(path, StandardCharsets.UTF_8);
        JsonElement parsed = JsonParser.parseString(content);
        assertTrue(parsed.isJsonObject(), "Expected JSON object in: " + path);
        return parsed.getAsJsonObject();
    }

    private static Path resolveElnTexture(String resourceLoc) {
        assertTrue(resourceLoc.startsWith("eln:"), "Expected eln: texture reference, got: " + resourceLoc);
        return ASSETS_ELN.resolve("textures").resolve(resourceLoc.substring("eln:".length()) + ".png");
    }

    @Test
    void blockstatesCoverAllHorizontalFacingsWithExpectedRotations() throws IOException {
        Map<String, Integer> expectedY = Map.of(
                "west", 0,
                "north", 90,
                "east", 180,
                "south", 270
        );
        for (String name : BLOCK_NAMES) {
            JsonObject root = readJson(ASSETS_ELN.resolve("blockstates/" + name + ".json"));
            JsonObject variants = root.getAsJsonObject("variants");
            assertNotNull(variants, name + " blockstate must define variants");
            assertEquals(4, variants.size(), name + " blockstate must have 4 facing variants");

            for (Map.Entry<String, Integer> entry : expectedY.entrySet()) {
                String key = "facing=" + entry.getKey();
                assertTrue(variants.has(key), "Missing variant " + key + " in " + name);
                JsonObject variant = variants.getAsJsonObject(key);
                assertEquals("eln:block/" + name, variant.get("model").getAsString());
                int actualY = variant.has("y") ? variant.get("y").getAsInt() : 0;
                assertEquals(entry.getValue(), actualY, "Unexpected y rotation for " + name + " " + key);
            }
        }
    }

    @Test
    void blockAndItemModelsAndTexturesExist() throws IOException {
        for (String name : BLOCK_NAMES) {
            JsonObject blockModel = readJson(ASSETS_ELN.resolve("models/block/" + name + ".json"));
            assertEquals("forge:obj", blockModel.get("loader").getAsString(), name + " must use forge:obj");
            assertTrue(blockModel.get("flip_v").getAsBoolean(), name + " must set flip_v=true");
            String objLoc = blockModel.get("model").getAsString();
            assertTrue(objLoc.startsWith("eln:"), "Unexpected OBJ path: " + objLoc);
            assertTrue(Files.isRegularFile(ASSETS_ELN.resolve(objLoc.substring("eln:".length()))),
                    "Missing OBJ file: " + objLoc);

            JsonObject textures = blockModel.getAsJsonObject("textures");
            assertNotNull(textures, name + " block model must define textures");
            assertTrue(textures.has("particle"), name + " block model must define particle texture");
            Path particlePath = resolveElnTexture(textures.get("particle").getAsString());
            assertTrue(Files.isRegularFile(particlePath), "Missing particle texture: " + particlePath);

            JsonObject itemModel = readJson(ASSETS_ELN.resolve("models/item/" + name + ".json"));
            if ("clutch".equals(name)) {
                assertEquals("eln:block/clutch", itemModel.get("parent").getAsString());
            } else {
                assertEquals("minecraft:item/generated", itemModel.get("parent").getAsString());
                String layer0 = itemModel.getAsJsonObject("textures").get("layer0").getAsString();
                assertTrue(Files.isRegularFile(resolveElnTexture(layer0)),
                        "Missing item texture " + layer0 + " for " + name);
            }
        }
    }

    @Test
    void objFacesAndMtlMaterialsAreValid() throws IOException {
        for (String name : BLOCK_NAMES) {
            Path objPath = ASSETS_ELN.resolve("models/block/" + name + ".obj");
            Path mtlPath = ASSETS_ELN.resolve("models/block/" + name + ".mtl");
            assertTrue(Files.isRegularFile(objPath), "Missing OBJ: " + objPath);
            assertTrue(Files.isRegularFile(mtlPath), "Missing MTL: " + mtlPath);

            Set<String> definedMaterials = new HashSet<>();
            String currentMtl = null;
            boolean currentHasKdOne = false;
            boolean currentHasMapKd = false;

            for (String rawLine : Files.readAllLines(mtlPath, StandardCharsets.UTF_8)) {
                String line = rawLine.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                assertFalse(line.startsWith("map_d "), name + ".mtl must not use map_d: " + line);
                if (line.startsWith("newmtl ")) {
                    if (currentMtl != null) {
                        assertTrue(currentHasKdOne, name + ".mtl material " + currentMtl + " must have Kd 1.0 1.0 1.0");
                        assertTrue(currentHasMapKd, name + ".mtl material " + currentMtl + " must have map_Kd");
                    }
                    currentMtl = line.substring("newmtl ".length()).trim();
                    definedMaterials.add(currentMtl);
                    currentHasKdOne = false;
                    currentHasMapKd = false;
                } else if (line.startsWith("Kd ")) {
                    String[] parts = line.split("\\s+");
                    assertEquals(4, parts.length, "Invalid Kd line in " + name + ".mtl: " + line);
                    assertEquals(1.0, Double.parseDouble(parts[1]), 1e-6);
                    assertEquals(1.0, Double.parseDouble(parts[2]), 1e-6);
                    assertEquals(1.0, Double.parseDouble(parts[3]), 1e-6);
                    currentHasKdOne = true;
                } else if (line.startsWith("map_Kd ")) {
                    String texRef = line.substring("map_Kd ".length()).trim();
                    Path texPath = resolveElnTexture(texRef);
                    assertTrue(Files.isRegularFile(texPath), "Missing map_Kd texture " + texRef + " in " + name + ".mtl");
                    currentHasMapKd = true;
                }
            }
            if (currentMtl != null) {
                assertTrue(currentHasKdOne, name + ".mtl material " + currentMtl + " must have Kd 1.0 1.0 1.0");
                assertTrue(currentHasMapKd, name + ".mtl material " + currentMtl + " must have map_Kd");
            }
            assertFalse(definedMaterials.isEmpty(), name + ".mtl must define at least one material");

            int faceCount = 0;
            for (String rawLine : Files.readAllLines(objPath, StandardCharsets.UTF_8)) {
                String line = rawLine.trim();
                if (line.startsWith("f ")) {
                    String[] parts = line.split("\\s+");
                    assertTrue(parts.length - 1 >= 3, name + ".obj has degenerate face: " + line);
                    faceCount++;
                } else if (line.startsWith("usemtl ")) {
                    String mat = line.substring("usemtl ".length()).trim();
                    assertTrue(definedMaterials.contains(mat),
                            name + ".obj references undefined material: " + mat);
                }
            }
            assertTrue(faceCount > 0, name + ".obj must contain faces");
        }
    }

    @Test
    void lootTablesAndLocalizationParityAreValid() throws IOException {
        for (String name : BLOCK_NAMES) {
            JsonObject loot = readJson(DATA_ELN.resolve("loot_tables/blocks/" + name + ".json"));
            assertEquals("minecraft:block", loot.get("type").getAsString());
            JsonArray pools = loot.getAsJsonArray("pools");
            assertEquals(1, pools.size());
            JsonObject pool = pools.get(0).getAsJsonObject();
            assertEquals("eln:" + name, pool.getAsJsonArray("entries").get(0).getAsJsonObject().get("name").getAsString());
            assertEquals("minecraft:survives_explosion",
                    pool.getAsJsonArray("conditions").get(0).getAsJsonObject().get("condition").getAsString());
        }

        JsonObject enUs = readJson(ASSETS_ELN.resolve("lang/en_us.json"));
        JsonObject ruRu = readJson(ASSETS_ELN.resolve("lang/ru_ru.json"));
        assertEquals(enUs.keySet(), ruRu.keySet(), "en_us.json and ru_ru.json must have identical key sets");

        for (String name : BLOCK_NAMES) {
            String key = "block.eln." + name;
            assertTrue(enUs.has(key) && !enUs.get(key).getAsString().isBlank(), "Missing en_us key: " + key);
            assertTrue(ruRu.has(key) && !ruRu.get(key).getAsString().isBlank(), "Missing ru_ru key: " + key);
        }
    }

    @Test
    void waterTurbineRenderedWheelDirectionMatchesBlockEntityWaterSamplingDirection() throws IOException {
        Path objPath = ASSETS_ELN.resolve("models/block/water_turbine.obj");
        List<double[]> vertices = new ArrayList<>();
        vertices.add(null); // 1-based OBJ indexing
        String currentObj = "";
        Set<Integer> wheelVertexIndices = new HashSet<>();

        for (String rawLine : Files.readAllLines(objPath, StandardCharsets.UTF_8)) {
            String line = rawLine.trim();
            if (line.startsWith("v ")) {
                String[] parts = line.split("\\s+");
                vertices.add(new double[]{
                        Double.parseDouble(parts[1]),
                        Double.parseDouble(parts[2]),
                        Double.parseDouble(parts[3])
                });
            } else if (line.startsWith("o ")) {
                currentObj = line.substring(2).trim();
            } else if (line.startsWith("f ") && "Wheel".equals(currentObj)) {
                String[] parts = line.split("\\s+");
                for (int i = 1; i < parts.length; i++) {
                    int vi = Integer.parseInt(parts[i].split("/")[0]);
                    wheelVertexIndices.add(vi);
                }
            }
        }
        assertFalse(wheelVertexIndices.isEmpty(), "water_turbine.obj must contain Wheel object vertices");

        double avgX = 0.0;
        double avgZ = 0.0;
        for (int vi : wheelVertexIndices) {
            avgX += vertices.get(vi)[0] - 0.5;
            avgZ += vertices.get(vi)[2] - 0.5;
        }
        avgX /= wheelVertexIndices.size();
        avgZ /= wheelVertexIndices.size();

        // In unrotated model space (y=0), +X is EAST, -X is WEST, +Z is SOUTH, -Z is NORTH.
        JsonObject blockstate = readJson(ASSETS_ELN.resolve("blockstates/water_turbine.json"))
                .getAsJsonObject("variants");

        for (Direction facing : Direction.Plane.HORIZONTAL) {
            JsonObject variant = blockstate.getAsJsonObject("facing=" + facing.getSerializedName());
            int yRot = variant.has("y") ? variant.get("y").getAsInt() : 0;
            // Rotate (avgX, avgZ) clockwise around +Y by yRot degrees
            double rad = Math.toRadians(yRot);
            double rotX = avgX * Math.cos(rad) - avgZ * Math.sin(rad);
            double rotZ = avgX * Math.sin(rad) + avgZ * Math.cos(rad);

            Direction renderedWheelDir = Math.abs(rotX) > Math.abs(rotZ)
                    ? (rotX > 0 ? Direction.EAST : Direction.WEST)
                    : (rotZ > 0 ? Direction.SOUTH : Direction.NORTH);

            // WaterTurbineBlockEntity samples worldPosition.relative(getFacing().getOpposite()).below()
            assertEquals(
                    facing.getOpposite(),
                    renderedWheelDir,
                    "Water turbine wheel in water_turbine.obj/blockstate extends toward " + renderedWheelDir
                            + " for facing=" + facing + ", but WaterTurbineBlockEntity samples " + facing.getOpposite()
            );
        }
    }

    @Test
    void blockAndEntityClassContractsMatchSpecification() throws NoSuchMethodException {
        assertTrue(IElnConnectable.class.isAssignableFrom(ClutchBlock.class));
        assertTrue(IElnConnectable.class.isAssignableFrom(WindTurbineBlock.class));
        assertTrue(IElnConnectable.class.isAssignableFrom(WaterTurbineBlock.class));

        assertTrue(BlockEntity.class.isAssignableFrom(ClutchBlockEntity.class));
        assertTrue(IElnElectricalNode.class.isAssignableFrom(ClutchBlockEntity.class));
        assertTrue(ShaftElement.class.isAssignableFrom(ClutchBlockEntity.class));

        assertTrue(BlockEntity.class.isAssignableFrom(WindTurbineBlockEntity.class));
        assertTrue(IElnElectricalNode.class.isAssignableFrom(WindTurbineBlockEntity.class));

        assertTrue(BlockEntity.class.isAssignableFrom(WaterTurbineBlockEntity.class));
        assertTrue(IElnElectricalNode.class.isAssignableFrom(WaterTurbineBlockEntity.class));

        // Verify ClutchBlockEntity explicitly overrides isInternalShaftCoupled() and lifecycle methods
        assertEquals(ClutchBlockEntity.class,
                ClutchBlockEntity.class.getMethod("isInternalShaftCoupled").getDeclaringClass());
        assertEquals(ClutchBlockEntity.class,
                ClutchBlockEntity.class.getMethod("onLoad").getDeclaringClass());
        assertEquals(ClutchBlockEntity.class,
                ClutchBlockEntity.class.getMethod("setRemoved").getDeclaringClass());
        assertEquals(ClutchBlockEntity.class,
                ClutchBlockEntity.class.getMethod("onChunkUnloaded").getDeclaringClass());
    }

    @Test
    void shaftNetworkRespectsInternalDecouplingBetweenLeftAndRightPorts() {
        DecoupledTestElement clutchLike = new DecoupledTestElement(ShaftDirection.WEST, ShaftDirection.EAST);
        CoupledTestElement leftShaft = new CoupledTestElement(ShaftDirection.EAST, ShaftDirection.WEST);
        CoupledTestElement rightShaft = new CoupledTestElement(ShaftDirection.EAST, ShaftDirection.WEST);

        // Topology: leftShaft <--(WEST/EAST)--> clutchLike <--(EAST/WEST)--> rightShaft
        leftShaft.setNeighbor(ShaftDirection.EAST, clutchLike);
        clutchLike.setNeighbor(ShaftDirection.WEST, leftShaft);
        clutchLike.setNeighbor(ShaftDirection.EAST, rightShaft);
        rightShaft.setNeighbor(ShaftDirection.WEST, clutchLike);

        ShaftNetwork leftNet = new ShaftNetwork(leftShaft, ShaftDirection.EAST);
        leftShaft.setShaft(ShaftDirection.EAST, leftNet);
        leftNet.setRads(42.0);
        leftNet.connectShaft(leftShaft, ShaftDirection.EAST, true);

        ShaftNetwork rightNet = new ShaftNetwork(rightShaft, ShaftDirection.WEST);
        rightShaft.setShaft(ShaftDirection.WEST, rightNet);
        rightNet.setRads(5.0);
        rightNet.connectShaft(rightShaft, ShaftDirection.WEST, true);

        assertNotSame(clutchLike.getShaft(ShaftDirection.WEST), clutchLike.getShaft(ShaftDirection.EAST),
                "Decoupled element must keep left and right ShaftNetworks separate");
        assertSame(leftShaft.getShaft(ShaftDirection.EAST), clutchLike.getShaft(ShaftDirection.WEST));
        assertSame(rightShaft.getShaft(ShaftDirection.WEST), clutchLike.getShaft(ShaftDirection.EAST));
        assertEquals(42.0, clutchLike.getShaft(ShaftDirection.WEST).getRads(), 1e-6);
        assertEquals(5.0, clutchLike.getShaft(ShaftDirection.EAST).getRads(), 1e-6);
    }

    @Test
    void shaftNetworkDisconnectRebuildDoesNotBridgeAcrossDecoupledElement() {
        CoupledTestElement farLeft = new CoupledTestElement(ShaftDirection.EAST, ShaftDirection.WEST);
        CoupledTestElement leftShaft = new CoupledTestElement(ShaftDirection.EAST, ShaftDirection.WEST);
        DecoupledTestElement clutchLike = new DecoupledTestElement(ShaftDirection.WEST, ShaftDirection.EAST);
        CoupledTestElement rightShaft = new CoupledTestElement(ShaftDirection.EAST, ShaftDirection.WEST);

        farLeft.setNeighbor(ShaftDirection.EAST, leftShaft);
        leftShaft.setNeighbor(ShaftDirection.WEST, farLeft);
        leftShaft.setNeighbor(ShaftDirection.EAST, clutchLike);
        clutchLike.setNeighbor(ShaftDirection.WEST, leftShaft);
        clutchLike.setNeighbor(ShaftDirection.EAST, rightShaft);
        rightShaft.setNeighbor(ShaftDirection.WEST, clutchLike);

        ShaftNetwork leftNet = new ShaftNetwork(leftShaft, ShaftDirection.EAST);
        leftNet.connectShaft(leftShaft, ShaftDirection.EAST, false);
        leftNet.connectShaft(leftShaft, ShaftDirection.WEST, false);

        ShaftNetwork rightNet = new ShaftNetwork(rightShaft, ShaftDirection.WEST);
        rightNet.connectShaft(rightShaft, ShaftDirection.WEST, false);

        assertNotSame(clutchLike.getShaft(ShaftDirection.WEST), clutchLike.getShaft(ShaftDirection.EAST));

        // Disconnecting farLeft triggers rebuildNetwork() on leftNet; it must NOT pull rightShaft across clutchLike
        farLeft.setNeighbor(ShaftDirection.EAST, null);
        leftShaft.setNeighbor(ShaftDirection.WEST, null);
        farLeft.getShaft(ShaftDirection.EAST).disconnectShaft(farLeft);

        assertNotSame(clutchLike.getShaft(ShaftDirection.WEST), clutchLike.getShaft(ShaftDirection.EAST),
                "rebuildNetwork() must not traverse across an element with isInternalShaftCoupled() == false");
    }

    private static final class CoupledTestElement implements ShaftElement {
        private final List<ShaftDirection> connectivity;
        private ShaftNetwork net = new ShaftNetwork();
        private final Map<ShaftDirection, ShaftElement> neighbors = new EnumMap<>(ShaftDirection.class);

        CoupledTestElement(ShaftDirection... dirs) {
            this.connectivity = List.of(dirs);
        }

        void setNeighbor(ShaftDirection dir, ShaftElement neighbor) {
            neighbors.put(dir, neighbor);
        }

        @Override public double getShaftMass() { return 5.0; }
        @Override public List<ShaftDirection> getShaftConnectivity() { return connectivity; }
        @Override public ShaftNetwork getShaft(ShaftDirection dir) { return net; }
        @Override public void setShaft(ShaftDirection dir, ShaftNetwork net) { if (net != null) this.net = net; }
        @Override public ShaftElement getNeighborElement(ShaftDirection dir) { return neighbors.get(dir); }
        @Override public boolean isShaftElementDestructing() { return false; }
    }

    private static final class DecoupledTestElement implements ShaftElement {
        private final ShaftDirection leftDir;
        private final ShaftDirection rightDir;
        private ShaftNetwork leftNet = new ShaftNetwork();
        private ShaftNetwork rightNet = new ShaftNetwork();
        private final Map<ShaftDirection, ShaftElement> neighbors = new EnumMap<>(ShaftDirection.class);

        DecoupledTestElement(ShaftDirection leftDir, ShaftDirection rightDir) {
            this.leftDir = leftDir;
            this.rightDir = rightDir;
            this.leftNet = new ShaftNetwork(this, leftDir);
            this.rightNet = new ShaftNetwork(this, rightDir);
        }

        void setNeighbor(ShaftDirection dir, ShaftElement neighbor) {
            neighbors.put(dir, neighbor);
        }

        @Override public boolean isInternalShaftCoupled() { return false; }
        @Override public double getShaftMass() { return 5.0; }
        @Override public List<ShaftDirection> getShaftConnectivity() { return List.of(leftDir, rightDir); }

        @Override
        public ShaftNetwork getShaft(ShaftDirection dir) {
            if (dir == leftDir) return leftNet;
            if (dir == rightDir) return rightNet;
            return null;
        }

        @Override
        public void setShaft(ShaftDirection dir, ShaftNetwork net) {
            if (net == null) return;
            if (dir == leftDir) leftNet = net;
            else if (dir == rightDir) rightNet = net;
        }

        @Override public ShaftElement getNeighborElement(ShaftDirection dir) { return neighbors.get(dir); }
        @Override public boolean isShaftElementDestructing() { return false; }
    }
}
