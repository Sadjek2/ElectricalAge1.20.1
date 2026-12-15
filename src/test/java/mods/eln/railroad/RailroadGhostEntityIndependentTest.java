package mods.eln.railroad;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mods.eln.entity.ReplicatorCore;
import mods.eln.entity.ReplicatorModel;
import mods.eln.ghost.GhostGroup;
import mods.eln.ghost.GhostSavedData;
import mods.eln.sim.mna.misc.MnaConst;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RailroadGhostEntityIndependentTest {
    private static final double EPS = 1e-9;

    @Test
    void ghostGroupHandlesInvertedBoundsUnmodifiableViewAndMissingRemovals() {
        GhostGroup group = new GhostGroup();
        // Inverted bounds: x from 2..-1 (4), y from 1..0 (2), z from 3..1 (3) => 24 elements
        group.addRectangle(2, -1, 1, 0, 3, 1);
        assertEquals(24, group.size());
        assertTrue(group.getElements().contains(new GhostGroup.GhostOffset(-1, 0, 1)));
        assertTrue(group.getElements().contains(new GhostGroup.GhostOffset(2, 1, 3)));

        // Unmodifiable view
        List<GhostGroup.GhostOffset> view = group.getElements();
        assertThrows(UnsupportedOperationException.class, () -> view.add(new GhostGroup.GhostOffset(9, 9, 9)));

        // Removing non-existent element is a no-op
        group.removeElement(99, 99, 99);
        assertEquals(24, group.size());

        // Inverted bounds removal: x 1..0 (2), y 1..0 (2), z 2..2 (1) => removes 4 elements
        group.removeRectangle(1, 0, 1, 0, 2, 2);
        assertEquals(20, group.size());
        assertFalse(group.getElements().contains(new GhostGroup.GhostOffset(0, 1, 2)));
        assertFalse(group.getElements().contains(new GhostGroup.GhostOffset(1, 0, 2)));
    }

    @Test
    void ghostSavedDataNbtRoundTripPreservesEntriesAndHandlesEmptyTag() {
        GhostSavedData empty = GhostSavedData.load(new CompoundTag());
        assertEquals(0, empty.getGhostCount());

        CompoundTag sourceTag = new CompoundTag();
        ListTag entries = new ListTag();

        CompoundTag e1 = new CompoundTag();
        e1.putInt("gx", -12);
        e1.putInt("gy", 64);
        e1.putInt("gz", 300);
        e1.putInt("mx", -10);
        e1.putInt("my", 64);
        e1.putInt("mz", 300);
        e1.putInt("uuid", 42);
        entries.add(e1);

        CompoundTag e2 = new CompoundTag();
        e2.putInt("gx", 5);
        e2.putInt("gy", -15);
        e2.putInt("gz", -9);
        e2.putInt("mx", 4);
        e2.putInt("my", -15);
        e2.putInt("mz", -9);
        e2.putInt("uuid", -7);
        entries.add(e2);

        sourceTag.put("entries", entries);

        GhostSavedData loaded = GhostSavedData.load(sourceTag);
        assertEquals(2, loaded.getGhostCount());

        CompoundTag savedTag = loaded.save(new CompoundTag());
        GhostSavedData reloaded = GhostSavedData.load(savedTag);
        assertEquals(2, reloaded.getGhostCount());

        ListTag roundTripped = savedTag.getList("entries", Tag.TAG_COMPOUND);
        assertEquals(2, roundTripped.size());

        boolean foundFirst = false;
        boolean foundSecond = false;
        for (int i = 0; i < roundTripped.size(); i++) {
            CompoundTag item = roundTripped.getCompound(i);
            BlockPos g = new BlockPos(item.getInt("gx"), item.getInt("gy"), item.getInt("gz"));
            BlockPos m = new BlockPos(item.getInt("mx"), item.getInt("my"), item.getInt("mz"));
            int uuid = item.getInt("uuid");
            if (g.equals(new BlockPos(-12, 64, 300)) && m.equals(new BlockPos(-10, 64, 300)) && uuid == 42) {
                foundFirst = true;
            }
            if (g.equals(new BlockPos(5, -15, -9)) && m.equals(new BlockPos(4, -15, -9)) && uuid == -7) {
                foundSecond = true;
            }
        }
        assertTrue(foundFirst, "First GhostSavedData entry missing after round-trip");
        assertTrue(foundSecond, "Second GhostSavedData entry missing after round-trip");
    }

    @Test
    void electricMinecartCoreHandlesAdversarialInputsAndBoundaryConditions() {
        ElectricMinecartCore cart = new ElectricMinecartCore();

        // Adversarial buffer sets
        cart.setEnergyBufferJ(Double.NaN);
        assertEquals(0.0, cart.getEnergyBufferJ(), EPS);
        cart.setEnergyBufferJ(Double.POSITIVE_INFINITY);
        assertEquals(0.0, cart.getEnergyBufferJ(), EPS);
        cart.setEnergyBufferJ(-500.0);
        assertEquals(0.0, cart.getEnergyBufferJ(), EPS);

        // Resistance at 0 J: (10000 / 20000) * 200 = 100 Ohm
        assertEquals(100.0, cart.computeChargeResistanceOhm(), 1e-6);

        // Adversarial chargeFromVoltage inputs
        assertEquals(0.0, cart.chargeFromVoltage(Double.NaN, 0.05), EPS);
        assertEquals(0.0, cart.chargeFromVoltage(Double.POSITIVE_INFINITY, 0.05), EPS);
        assertEquals(0.0, cart.chargeFromVoltage(200.0, Double.NaN), EPS);
        assertEquals(0.0, cart.chargeFromVoltage(200.0, 0.0), EPS);
        assertEquals(0.0, cart.chargeFromVoltage(200.0, -1.0), EPS);
        assertEquals(0.0, cart.chargeFromVoltage(0.99, 1.0), EPS);
        assertEquals(0.0, cart.chargeFromVoltage(-0.99, 1.0), EPS);
        assertEquals(0.0, cart.getEnergyBufferJ(), EPS);

        // Negative polarity above threshold charges normally
        double negAbsorbed = cart.chargeFromVoltage(-200.0, 0.05);
        assertTrue(negAbsorbed > 0.0);
        assertEquals(negAbsorbed, cart.getEnergyBufferJ(), EPS);

        // Partial propulsion energy (< 40 J)
        cart.setEnergyBufferJ(10.0);
        double partialFactor = cart.consumePropulsionEnergy();
        assertEquals(0.25, partialFactor, EPS);
        assertEquals(0.0, cart.getEnergyBufferJ(), EPS);

        // Near-full clamping and high-impedance boundary
        cart.setEnergyBufferJ(ElectricMinecartCore.ENERGY_BUFFER_TARGET_J - 1e-7);
        assertEquals(MnaConst.highImpedance, cart.computeChargeResistanceOhm(), 1e-6);
        assertEquals(0.0, cart.chargeFromVoltage(200.0, 1.0), EPS);

        cart.setEnergyBufferJ(ElectricMinecartCore.ENERGY_BUFFER_TARGET_J - 5.0);
        double clampedAbsorb = cart.chargeFromVoltage(1000.0, 10.0);
        assertEquals(5.0, clampedAbsorb, 1e-6);
        assertEquals(ElectricMinecartCore.ENERGY_BUFFER_TARGET_J, cart.getEnergyBufferJ(), 1e-6);
    }

    @Test
    void replicatorCoreEnforcesExactBoundariesAndAdversarialGuards() {
        ReplicatorCore nanInit = new ReplicatorCore(Double.NaN);
        assertEquals(0.0, nanInit.getHunger(), EPS);

        nanInit.setHunger(0.25);
        nanInit.setHunger(Double.NaN);
        nanInit.setHunger(Double.NEGATIVE_INFINITY);
        assertEquals(0.25, nanInit.getHunger(), EPS);

        nanInit.tickHunger(Double.NaN);
        nanInit.tickHunger(-10.0);
        nanInit.consumeEnergy(Double.NaN);
        nanInit.consumeEnergy(-500.0);
        assertEquals(0.25, nanInit.getHunger(), EPS);

        // Exact thresholds
        ReplicatorCore rep = new ReplicatorCore(0.5);
        assertFalse(rep.canHeal(), "hunger == 0.5 should not heal (strict < 0.5)");
        rep.setHunger(0.5 - 1e-6);
        assertTrue(rep.canHeal());

        rep.setHunger(0.6 - 1e-6);
        assertFalse(rep.canCannibalize());
        rep.setHunger(0.6);
        assertTrue(rep.canCannibalize());

        rep.setHunger(1.0);
        assertFalse(rep.isStarving(), "hunger == 1.0 should not starve (strict > 1.0)");
        rep.setHunger(1.0 + 1e-6);
        assertTrue(rep.isStarving());

        rep.setHunger(ReplicatorCore.HUNGER_TO_DUPLICATE);
        assertFalse(rep.shouldDuplicate(), "exact threshold should not duplicate (strict <)");
        rep.setHunger(ReplicatorCore.HUNGER_TO_DUPLICATE - 1e-6);
        assertTrue(rep.shouldDuplicate());

        // Null victim cannibal attack should not throw and should reduce attacker hunger
        double before = rep.getHunger();
        rep.onCannibalAttack(null);
        assertEquals(before - ReplicatorCore.CANNIBAL_TRANSFER, rep.getHunger(), EPS);
    }

    @Test
    void replicatorModelLayerDefinitionBakesAndAnimatesCleanly() {
        LayerDefinition layer = ReplicatorModel.createBodyLayer();
        assertNotNull(layer);
        ModelPart root = layer.bakeRoot();
        ReplicatorModel model = new ReplicatorModel(root);
        assertNotNull(model.root());
        model.setupAnim(null, 1.5f, 0.8f, 10.0f, 30.0f, -15.0f);
    }

    @Test
    void railroadGhostEntityAssetsAndTranslationsAreValidAndPresent() throws IOException {
        Path resources = Path.of("src/main/resources");

        List<String> jsonFiles = List.of(
                "assets/eln/blockstates/ghost_block.json",
                "assets/eln/blockstates/overhead_lines.json",
                "assets/eln/blockstates/under_track_power.json",
                "assets/eln/models/block/overhead_lines.json",
                "assets/eln/models/block/under_track_power.json",
                "assets/eln/models/item/electric_minecart.json",
                "assets/eln/models/item/overhead_lines.json",
                "assets/eln/models/item/replicator_spawn_egg.json",
                "assets/eln/models/item/under_track_power.json",
                "data/eln/loot_tables/blocks/overhead_lines.json",
                "data/eln/loot_tables/blocks/under_track_power.json"
        );
        for (String rel : jsonFiles) {
            Path p = resources.resolve(rel);
            assertTrue(Files.exists(p), "Missing JSON asset: " + rel);
            JsonElement parsed = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8));
            assertTrue(parsed.isJsonObject(), "Expected JSON object in: " + rel);
        }

        // Verify OBJ / MTL consistency for overhead_lines
        Path objPath = resources.resolve("assets/eln/models/block/overhead_lines.obj");
        Path mtlPath = resources.resolve("assets/eln/models/block/overhead_lines.mtl");
        assertTrue(Files.exists(objPath));
        assertTrue(Files.exists(mtlPath));
        String objText = Files.readString(objPath, StandardCharsets.UTF_8);
        String mtlText = Files.readString(mtlPath, StandardCharsets.UTF_8);
        assertTrue(objText.contains("mtllib overhead_lines.mtl"));
        assertTrue(objText.contains("usemtl OverheadGantry"));
        assertTrue(mtlText.contains("newmtl OverheadGantry"));
        assertTrue(mtlText.contains("map_Kd eln:block/overhead_gantry"));

        // Verify referenced textures and shared cable stub model exist
        List<String> requiredFiles = List.of(
                "assets/eln/textures/block/overhead_gantry.png",
                "assets/eln/textures/block/cowl.png",
                "assets/eln/textures/block/base.png",
                "assets/eln/textures/block/metal.png",
                "assets/eln/textures/entity/replicator.png",
                "assets/eln/textures/item/electric_minecart.png",
                "assets/eln/models/block/copper_cable_stub.json"
        );
        for (String rel : requiredFiles) {
            assertTrue(Files.exists(resources.resolve(rel)), "Missing required asset: " + rel);
        }

        // Verify en_us and ru_ru translation keys
        List<String> expectedLangKeys = List.of(
                "block.eln.ghost_block",
                "block.eln.under_track_power",
                "block.eln.overhead_lines",
                "item.eln.electric_minecart",
                "item.eln.replicator_spawn_egg",
                "entity.eln.electric_minecart",
                "entity.eln.replicator"
        );
        for (String langFile : List.of("assets/eln/lang/en_us.json", "assets/eln/lang/ru_ru.json")) {
            JsonObject lang = JsonParser.parseString(
                    Files.readString(resources.resolve(langFile), StandardCharsets.UTF_8)
            ).getAsJsonObject();
            for (String key : expectedLangKeys) {
                assertTrue(lang.has(key), "Missing key '" + key + "' in " + langFile);
                assertFalse(lang.get(key).getAsString().isBlank(), "Blank value for '" + key + "' in " + langFile);
            }
        }
    }
}
