package mods.eln.gridnode;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mods.eln.cable.HvCableTier;
import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent QA verification tests for {@code mods.eln.gridnode}.
 */
class GridPoleIndependentTest {

    private static final Path MAIN_RESOURCES = Path.of("src", "main", "resources");

    @Test
    void gridLinkRecordNbtRoundTripAndFallbacks() {
        BlockPos pos = new BlockPos(-128, 72, 512);
        for (HvCableTier tier : HvCableTier.values()) {
            double expectedRes = GridPoleCore.computeSpanResistance(tier, 37.5);
            GridLinkRecord original = new GridLinkRecord(pos, tier, expectedRes, 38);
            CompoundTag tag = original.toNbt();
            GridLinkRecord restored = GridLinkRecord.fromNbt(tag);

            assertEquals(pos, restored.targetPos());
            assertEquals(tier, restored.tier());
            assertEquals(expectedRes, restored.resistanceOhm(), 1e-9);
            assertEquals(38, restored.cableLength());
        }

        // Invalid tier ordinal, non-positive/NaN resistance, and zero length should fall back safely
        CompoundTag badTag = new CompoundTag();
        badTag.putInt("X", 10);
        badTag.putInt("Y", 64);
        badTag.putInt("Z", -20);
        badTag.putInt("Tier", 999);
        badTag.putDouble("Resistance", Double.NaN);
        badTag.putInt("Length", 0);

        GridLinkRecord fallback = GridLinkRecord.fromNbt(badTag);
        assertEquals(new BlockPos(10, 64, -20), fallback.targetPos());
        assertEquals(HvCableTier.VHV_3200V, fallback.tier());
        assertEquals(1, fallback.cableLength());
        assertEquals(GridPoleCore.computeSpanResistance(HvCableTier.VHV_3200V, 1), fallback.resistanceOhm(), 1e-9);

        badTag.putInt("Tier", -1);
        badTag.putDouble("Resistance", -5.0);
        badTag.putInt("Length", 15);
        GridLinkRecord fallbackNeg = GridLinkRecord.fromNbt(badTag);
        assertEquals(HvCableTier.VHV_3200V, fallbackNeg.tier());
        assertEquals(15, fallbackNeg.cableLength());
        assertEquals(GridPoleCore.computeSpanResistance(HvCableTier.VHV_3200V, 15), fallbackNeg.resistanceOhm(), 1e-9);
    }

    @Test
    void transformerRatioAndSecondaryOvervoltageWatchdog() {
        // Nominal 3200 V primary -> 800 V secondary (4:1), should not trip watchdog
        Simulator nominalSim = new Simulator(0.05, 0.05, 1, 0.05);
        GridPoleCore nominalPole = new GridPoleCore(GridPoleVariant.UTILITY_POLE_TRANSFORMER, () -> 0.5);
        AtomicBoolean nominalDestroyed = new AtomicBoolean(false);
        nominalPole.setDestructible(flagDestructible(nominalDestroyed, "nominal-tx"));
        nominalPole.attachToSimulator(nominalSim);
        // Verify attach idempotency
        nominalPole.attachToSimulator(nominalSim);

        GridPoleCore sourcePole = new GridPoleCore(GridPoleVariant.DIRECT_UTILITY_POLE);
        sourcePole.attachToSimulator(nominalSim);
        VoltageSource nominalSrc = new VoltageSource("tx_nom", sourcePole.getGroundPortLoad(), null);
        nominalSrc.setVoltage(3200.0);
        nominalSim.addElectricalComponent(nominalSrc);

        ElectricalConnection nominalSpan = new ElectricalConnection(
                sourcePole.getElectricalLoad(), nominalPole.getElectricalLoad());
        nominalSpan.setResistance(GridPoleCore.computeSpanResistance(HvCableTier.VHV_3200V, 10.0));
        nominalSim.addElectricalComponent(nominalSpan);

        Resistor nominalLoad = new Resistor(nominalPole.getGroundPortLoad(), null);
        nominalLoad.setResistance(200.0);
        nominalSim.addElectricalComponent(nominalLoad);

        for (int i = 0; i < 60; i++) {
            nominalSim.step();
        }
        assertFalse(nominalDestroyed.get(), "Nominal 3200V->800V transformer pole must not trip watchdog");
        assertEquals(800.0, nominalPole.getGroundVoltageV(), 5.0);
        nominalPole.detachFromSimulator(nominalSim);

        // 20,000 V primary (< 51,200 V primary limit) -> 5,000 V secondary (> 3,200 * 1.3 = 4,160 V)
        Simulator ovSim = new Simulator(0.05, 0.05, 1, 0.05);
        GridPoleCore ovSourcePole = new GridPoleCore(GridPoleVariant.DIRECT_UTILITY_POLE);
        GridPoleCore ovPole = new GridPoleCore(GridPoleVariant.UTILITY_POLE_TRANSFORMER, () -> 0.5);
        AtomicBoolean ovDestroyed = new AtomicBoolean(false);
        ovPole.setDestructible(flagDestructible(ovDestroyed, "secondary-ov-tx"));
        ovSourcePole.attachToSimulator(ovSim);
        ovPole.attachToSimulator(ovSim);

        VoltageSource ovSrc = new VoltageSource("tx_ov", ovSourcePole.getGroundPortLoad(), null);
        ovSrc.setVoltage(20000.0);
        ovSim.addElectricalComponent(ovSrc);

        ElectricalConnection ovSpan = new ElectricalConnection(
                ovSourcePole.getElectricalLoad(), ovPole.getElectricalLoad());
        ovSpan.setResistance(GridPoleCore.computeSpanResistance(HvCableTier.VHV_3200V, 10.0));
        ovSim.addElectricalComponent(ovSpan);

        Resistor ovLoad = new Resistor(ovPole.getGroundPortLoad(), null);
        ovLoad.setResistance(1000.0);
        ovSim.addElectricalComponent(ovLoad);

        for (int i = 0; i < 200 && !ovDestroyed.get(); i++) {
            ovSim.step();
        }
        assertTrue(ovDestroyed.get(), "Secondary VoltageWatchdog must trip when secondary exceeds 3200V * 1.3");
    }

    @Test
    void thermalHeatingAndWatchdogOnOverheadLine() {
        for (GridPoleVariant variant : GridPoleVariant.values()) {
            GridPoleCore core = new GridPoleCore(variant);
            assertTrue(core.getElectricalLoad().canBeSimplifiedByLine(),
                    variant + " must allow line simplification");
            if (variant.exposesGroundPort()) {
                assertNotNull(core.getGroundPortLoad(), variant + " must expose ground port load");
            } else {
                assertNull(core.getGroundPortLoad(), variant + " must not expose ground port load");
            }
        }

        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        GridPoleCore poleA = new GridPoleCore(GridPoleVariant.UTILITY_POLE, () -> 0.5);
        GridPoleCore poleB = new GridPoleCore(GridPoleVariant.UTILITY_POLE, () -> 0.5);
        AtomicBoolean destroyedA = new AtomicBoolean(false);
        poleA.setDestructible(flagDestructible(destroyedA, "thermal-pole-a"));

        poleA.attachToSimulator(sim);
        poleB.attachToSimulator(sim);

        // Drive heavy overcurrent (>150 A, well above VHV_3200V 24 A limit) through poleA
        VoltageSource src = new VoltageSource("th_src", poleA.getElectricalLoad(), null);
        src.setVoltage(3200.0);
        sim.addElectricalComponent(src);

        ElectricalConnection span = new ElectricalConnection(poleA.getElectricalLoad(), poleB.getElectricalLoad());
        span.setResistance(GridPoleCore.computeSpanResistance(HvCableTier.VHV_3200V, 10.0));
        sim.addElectricalComponent(span);

        Resistor heavyLoad = new Resistor(poleB.getElectricalLoad(), null);
        heavyLoad.setResistance(10.0);
        sim.addElectricalComponent(heavyLoad);

        for (int i = 0; i < 1200 && !destroyedA.get(); i++) {
            sim.step();
        }
        assertTrue(poleA.getThermalLoad().getTemperature() > HvCableTier.THERMAL_WARM_LIMIT_REL_C,
                "Overcurrent must heat pole above 130 C thermal limit");
        assertTrue(destroyedA.get(), "ThermalWatchdog must trip under sustained overhead overcurrent");
    }

    @Test
    void catenaryEdgeCasesAndAllFourRotations() {
        // Vertical / same-XZ poles: horizontalDist < 0.05 => zero sag (pure linear Y)
        var vStart = new GridCatenaryMath.Vec3d(10.0, 4.0, 10.0);
        var vEnd = new GridCatenaryMath.Vec3d(10.01, 14.0, 10.01);
        List<GridCatenaryMath.Vec3d> verticalPts = GridCatenaryMath.computeCatenaryPoints(vStart, vEnd, 4);
        assertEquals(5, verticalPts.size());
        assertEquals(9.0, verticalPts.get(2).y(), 1e-6, "Vertical span must have zero sag");

        // segments < 2 clamps to 2
        List<GridCatenaryMath.Vec3d> clampedPts = GridCatenaryMath.computeCatenaryPoints(vStart, vEnd, 0);
        assertEquals(3, clampedPts.size());

        // All 4 rotations (0, 90, 180, 270) preserve Y and radial distance from (0.5, y, 0.5)
        double[] anchor = GridPoleVariant.TRANSMISSION_TOWER.anchorP();
        double baseDx = anchor[0] - 0.5;
        double baseDz = anchor[2] - 0.5;
        double expectedRadiusSq = baseDx * baseDx + baseDz * baseDz;

        Set<GridCatenaryMath.Vec3d> rotatedPoints = new HashSet<>();
        for (int deg : new int[]{0, 90, 180, 270}) {
            GridCatenaryMath.Vec3d pt = GridCatenaryMath.rotateBlockSpacePoint(anchor[0], anchor[1], anchor[2], deg);
            assertEquals(anchor[1], pt.y(), 1e-9);
            double rSq = (pt.x() - 0.5) * (pt.x() - 0.5) + (pt.z() - 0.5) * (pt.z() - 0.5);
            assertEquals(expectedRadiusSq, rSq, 1e-9);
            rotatedPoints.add(pt);
        }
        assertEquals(4, rotatedPoints.size(), "All 4 cardinal rotations must yield distinct anchor positions");

        // 90 + 270 returns to 0 deg
        GridCatenaryMath.Vec3d r0 = GridCatenaryMath.rotateBlockSpacePoint(anchor[0], anchor[1], anchor[2], 0);
        GridCatenaryMath.Vec3d r90 = GridCatenaryMath.rotateBlockSpacePoint(anchor[0], anchor[1], anchor[2], 90);
        GridCatenaryMath.Vec3d r360 = GridCatenaryMath.rotateBlockSpacePoint(r90.x(), r90.y(), r90.z(), 270);
        assertEquals(r0.x(), r360.x(), 1e-9);
        assertEquals(r0.y(), r360.y(), 1e-9);
        assertEquals(r0.z(), r360.z(), 1e-9);
    }

    @Test
    void fullAssetIntegrityAndTranslations() throws IOException {
        Path wireTex = MAIN_RESOURCES.resolve("assets/eln/textures/block/wire.png");
        assertTrue(Files.isRegularFile(wireTex), "Missing wire.png texture");

        for (GridPoleVariant variant : GridPoleVariant.values()) {
            String name = variant.registryName();

            // 1. Blockstate: west=0, north=90, east=180, south=270
            Path bsPath = MAIN_RESOURCES.resolve("assets/eln/blockstates/" + name + ".json");
            assertTrue(Files.isRegularFile(bsPath), "Missing blockstate: " + bsPath);
            JsonObject bsJson = readJson(bsPath);
            JsonObject variants = bsJson.getAsJsonObject("variants");
            assertNotNull(variants, name + " blockstate missing 'variants'");
            assertBlockstateFacing(variants, "facing=west", "eln:block/" + name, 0);
            assertBlockstateFacing(variants, "facing=north", "eln:block/" + name, 90);
            assertBlockstateFacing(variants, "facing=east", "eln:block/" + name, 180);
            assertBlockstateFacing(variants, "facing=south", "eln:block/" + name, 270);

            // 2. Block model (forge:obj), OBJ, MTL, and PNG textures
            Path blockModelPath = MAIN_RESOURCES.resolve("assets/eln/models/block/" + name + ".json");
            assertTrue(Files.isRegularFile(blockModelPath), "Missing block model: " + blockModelPath);
            JsonObject bmJson = readJson(blockModelPath);
            assertEquals("forge:obj", bmJson.get("loader").getAsString(), name + " must use forge:obj loader");
            assertEquals("eln:models/block/" + name + ".obj", bmJson.get("model").getAsString());
            String particleTex = bmJson.getAsJsonObject("textures").get("particle").getAsString();
            assertTextureExists(particleTex);

            Path objPath = MAIN_RESOURCES.resolve("assets/eln/models/block/" + name + ".obj");
            Path mtlPath = MAIN_RESOURCES.resolve("assets/eln/models/block/" + name + ".mtl");
            assertTrue(Files.isRegularFile(objPath), "Missing OBJ: " + objPath);
            assertTrue(Files.isRegularFile(mtlPath), "Missing MTL: " + mtlPath);

            String objContent = Files.readString(objPath, StandardCharsets.UTF_8);
            assertTrue(objContent.contains("mtllib " + name + ".mtl"),
                    name + ".obj must reference " + name + ".mtl");

            List<String> mtlLines = Files.readAllLines(mtlPath, StandardCharsets.UTF_8);
            boolean foundTexture = false;
            for (String line : mtlLines) {
                String trimmed = line.trim();
                if (trimmed.startsWith("map_Kd ")) {
                    foundTexture = true;
                    String texRef = trimmed.substring("map_Kd ".length()).trim();
                    assertTextureExists(texRef);
                }
            }
            assertTrue(foundTexture, name + ".mtl must declare at least one map_Kd texture");

            // 3. Item model
            Path itemModelPath = MAIN_RESOURCES.resolve("assets/eln/models/item/" + name + ".json");
            assertTrue(Files.isRegularFile(itemModelPath), "Missing item model: " + itemModelPath);
            JsonObject imJson = readJson(itemModelPath);
            assertEquals("eln:block/" + name, imJson.get("parent").getAsString());

            // 4. Loot table
            Path lootPath = MAIN_RESOURCES.resolve("data/eln/loot_tables/blocks/" + name + ".json");
            assertTrue(Files.isRegularFile(lootPath), "Missing loot table: " + lootPath);
            JsonObject lootJson = readJson(lootPath);
            String entryName = lootJson.getAsJsonArray("pools").get(0).getAsJsonObject()
                    .getAsJsonArray("entries").get(0).getAsJsonObject()
                    .get("name").getAsString();
            assertEquals("eln:" + name, entryName);
        }

        // 5. Translations in en_us.json and ru_ru.json
        JsonObject enUs = readJson(MAIN_RESOURCES.resolve("assets/eln/lang/en_us.json"));
        JsonObject ruRu = readJson(MAIN_RESOURCES.resolve("assets/eln/lang/ru_ru.json"));

        for (GridPoleVariant variant : GridPoleVariant.values()) {
            String name = variant.registryName();
            assertHasNonEmptyKey(enUs, "block.eln." + name, "en_us");
            assertHasNonEmptyKey(ruRu, "block.eln." + name, "ru_ru");
            assertHasNonEmptyKey(enUs, "tooltip.eln." + name, "en_us");
            assertHasNonEmptyKey(ruRu, "tooltip.eln." + name, "ru_ru");
        }

        String[] sharedKeys = {
                "tooltip.eln.grid.range",
                "message.eln.grid.start_point",
                "message.eln.grid.cancelled",
                "message.eln.grid.tier_mismatch",
                "message.eln.grid.missing_start",
                "message.eln.grid.already_linked",
                "message.eln.grid.out_of_range",
                "message.eln.grid.no_los",
                "message.eln.grid.need_cable",
                "message.eln.grid.connected",
                "message.eln.grid.disconnected"
        };
        for (String key : sharedKeys) {
            assertHasNonEmptyKey(enUs, key, "en_us");
            assertHasNonEmptyKey(ruRu, key, "ru_ru");
        }
    }

    private static void assertBlockstateFacing(JsonObject variants, String key, String expectedModel, int expectedY) {
        JsonObject entry = variants.getAsJsonObject(key);
        assertNotNull(entry, "Missing blockstate variant " + key);
        assertEquals(expectedModel, entry.get("model").getAsString());
        int actualY = entry.has("y") ? entry.get("y").getAsInt() : 0;
        assertEquals(expectedY, actualY, "Wrong y rotation for " + key);
    }

    private static void assertTextureExists(String resourceLocation) {
        String rel = resourceLocation.startsWith("eln:")
                ? resourceLocation.substring("eln:".length())
                : resourceLocation;
        Path png = MAIN_RESOURCES.resolve("assets/eln/textures/" + rel + ".png");
        assertTrue(Files.isRegularFile(png), "Missing texture PNG for " + resourceLocation + " at " + png);
    }

    private static void assertHasNonEmptyKey(JsonObject lang, String key, String locale) {
        JsonElement el = lang.get(key);
        assertNotNull(el, "Missing " + locale + " translation key: " + key);
        assertFalse(el.getAsString().isBlank(), "Blank " + locale + " translation key: " + key);
    }

    private static JsonObject readJson(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static IDestructible flagDestructible(AtomicBoolean flag, String label) {
        return new IDestructible() {
            @Override
            public void destruct() {
                flag.set(true);
            }

            @Override
            public String describe() {
                return label;
            }
        };
    }
}
