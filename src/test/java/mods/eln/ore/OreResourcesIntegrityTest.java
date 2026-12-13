package mods.eln.ore;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Independent QA integrity tests for ElectricalAge ore blocks, items,
 * loot tables, block tags, translations, worldgen JSONs, and ore recipes.
 * Operates directly on {@code src/main/resources/} without booting Minecraft.
 */
class OreResourcesIntegrityTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Path ASSETS_ELN = RESOURCES.resolve("assets/eln");
    private static final Path DATA_ELN = RESOURCES.resolve("data/eln");
    private static final Path DATA_MC_TAGS = RESOURCES.resolve("data/minecraft/tags/blocks");

    private static final List<String> ORE_BLOCKS = List.of(
            "lead_ore",
            "deepslate_lead_ore",
            "tungsten_ore",
            "deepslate_tungsten_ore",
            "cinnabar_ore",
            "deepslate_cinnabar_ore"
    );

    private static final List<String> ORE_ITEMS = List.of(
            "raw_lead",
            "lead_ingot",
            "lead_dust",
            "lead_plate",
            "raw_tungsten",
            "tungsten_ingot",
            "tungsten_dust",
            "tungsten_plate",
            "cinnabar_dust",
            "mercury"
    );

    private static final Set<String> VALID_ELN_ORE_IDS;

    static {
        Set<String> ids = new HashSet<>();
        for (String id : ORE_BLOCKS) {
            ids.add("eln:" + id);
        }
        for (String id : ORE_ITEMS) {
            ids.add("eln:" + id);
        }
        VALID_ELN_ORE_IDS = Set.copyOf(ids);
    }

    @Test
    void allSixOreBlocksHaveAssetsLootTablesTagsAndLocalizations() throws IOException {
        Set<String> pickaxeValues = readTagValues(DATA_MC_TAGS.resolve("mineable/pickaxe.json"));
        Set<String> ironToolValues = readTagValues(DATA_MC_TAGS.resolve("needs_iron_tool.json"));
        Set<String> diamondToolValues = readTagValues(DATA_MC_TAGS.resolve("needs_diamond_tool.json"));

        JsonObject enUs = readJsonObject(ASSETS_ELN.resolve("lang/en_us.json"));
        JsonObject ruRu = readJsonObject(ASSETS_ELN.resolve("lang/ru_ru.json"));

        for (String id : ORE_BLOCKS) {
            String namespacedId = "eln:" + id;

            // Blockstate
            Path blockstatePath = ASSETS_ELN.resolve("blockstates/" + id + ".json");
            assertFileExists(blockstatePath);
            JsonObject blockstate = readJsonObject(blockstatePath);
            String variantModel = blockstate.getAsJsonObject("variants")
                    .getAsJsonObject("")
                    .get("model").getAsString();
            assertEquals("eln:block/" + id, variantModel, "Blockstate model mismatch for " + id);

            // Block model (2-layer overlay on vanilla 1.20.1 stone / deepslate)
            Path blockModelPath = ASSETS_ELN.resolve("models/block/" + id + ".json");
            assertFileExists(blockModelPath);
            JsonObject blockModel = readJsonObject(blockModelPath);
            JsonObject textures = blockModel.getAsJsonObject("textures");
            String baseOreId = id.startsWith("deepslate_") ? id.substring("deepslate_".length()) : id;
            assertEquals("eln:block/" + baseOreId + "_overlay",
                    textures.get("overlay").getAsString(),
                    "Block model overlay texture mismatch for " + id);
            if (id.startsWith("deepslate_")) {
                assertEquals("minecraft:block/deepslate", textures.get("base_side").getAsString());
                assertEquals("minecraft:block/deepslate_top", textures.get("base_top").getAsString());
            } else {
                assertEquals("minecraft:block/stone", textures.get("base").getAsString());
            }

            // Item model for block
            Path itemModelPath = ASSETS_ELN.resolve("models/item/" + id + ".json");
            assertFileExists(itemModelPath);
            JsonObject itemModel = readJsonObject(itemModelPath);
            assertEquals("eln:block/" + id, itemModel.get("parent").getAsString(),
                    "Block item model parent mismatch for " + id);

            // Overlay texture
            Path texturePath = ASSETS_ELN.resolve("textures/block/" + baseOreId + "_overlay.png");
            assertFileExists(texturePath);
            assertTrue(Files.size(texturePath) > 0, "Block overlay texture must not be empty: " + texturePath);

            // Loot table with silk_touch + ore_drops
            Path lootTablePath = DATA_ELN.resolve("loot_tables/blocks/" + id + ".json");
            assertFileExists(lootTablePath);
            JsonObject lootTable = readJsonObject(lootTablePath);
            assertEquals("minecraft:block", lootTable.get("type").getAsString(),
                    "Loot table type mismatch for " + id);
            verifyOreLootTable(id, lootTable);

            // Tags
            assertTrue(pickaxeValues.contains(namespacedId),
                    "Missing from mineable/pickaxe.json: " + namespacedId);
            assertTrue(ironToolValues.contains(namespacedId) || diamondToolValues.contains(namespacedId),
                    "Missing from needs_iron_tool.json or needs_diamond_tool.json: " + namespacedId);

            // Localizations
            String langKey = "block.eln." + id;
            assertHasNonBlankString(enUs, langKey, "en_us.json");
            assertHasNonBlankString(ruRu, langKey, "ru_ru.json");
        }
    }

    @Test
    void allTenOreItemsHaveModelsTexturesAndLocalizations() throws IOException {
        JsonObject enUs = readJsonObject(ASSETS_ELN.resolve("lang/en_us.json"));
        JsonObject ruRu = readJsonObject(ASSETS_ELN.resolve("lang/ru_ru.json"));

        for (String id : ORE_ITEMS) {
            Path itemModelPath = ASSETS_ELN.resolve("models/item/" + id + ".json");
            assertFileExists(itemModelPath);
            JsonObject itemModel = readJsonObject(itemModelPath);
            assertEquals("eln:item/" + id,
                    itemModel.getAsJsonObject("textures").get("layer0").getAsString(),
                    "Item model layer0 texture mismatch for " + id);

            Path texturePath = ASSETS_ELN.resolve("textures/item/" + id + ".png");
            assertFileExists(texturePath);
            assertTrue(Files.size(texturePath) > 0, "Item texture must not be empty: " + texturePath);

            String langKey = "item.eln." + id;
            assertHasNonBlankString(enUs, langKey, "en_us.json");
            assertHasNonBlankString(ruRu, langKey, "ru_ru.json");
        }
    }

    @Test
    void worldgenJsonsMatchElnOreTypeSpecs() throws IOException {
        assertEquals(3, ElnOreType.values().length, "Expected 3 ElnOreType entries");

        // Verify expected constants explicitly
        assertEquals(8, ElnOreType.LEAD.getVeinsPerChunk());
        assertEquals(6, ElnOreType.TUNGSTEN.getVeinsPerChunk());
        assertEquals(3, ElnOreType.CINNABAR.getVeinsPerChunk());
        assertEquals(-64, ElnOreType.LEAD.getMinY());
        assertEquals(24, ElnOreType.LEAD.getMaxY());
        assertEquals(-64, ElnOreType.TUNGSTEN.getMinY());
        assertEquals(32, ElnOreType.TUNGSTEN.getMaxY());
        assertEquals(-64, ElnOreType.CINNABAR.getMinY());
        assertEquals(32, ElnOreType.CINNABAR.getMaxY());

        List<String> expectedFeatures = new ArrayList<>();

        for (ElnOreType ore : ElnOreType.values()) {
            String id = ore.getId();
            String featureId = "eln:" + id;
            expectedFeatures.add(featureId);

            // Configured feature
            Path configuredPath = DATA_ELN.resolve("worldgen/configured_feature/" + id + ".json");
            assertFileExists(configuredPath);
            JsonObject configured = readJsonObject(configuredPath);
            assertEquals("minecraft:ore", configured.get("type").getAsString(),
                    "Configured feature type mismatch for " + id);

            JsonObject config = configured.getAsJsonObject("config");
            assertEquals(ore.getMaxVeinSize(), config.get("size").getAsInt(),
                    "Vein size mismatch for " + id);
            assertEquals(9, config.get("size").getAsInt(),
                    "Expected vein size 9 for " + id);

            JsonArray targets = config.getAsJsonArray("targets");
            assertEquals(2, targets.size(), "Expected stone + deepslate targets for " + id);
            Set<String> targetBlockStates = new HashSet<>();
            Set<String> targetTags = new HashSet<>();
            for (JsonElement targetEl : targets) {
                JsonObject targetObj = targetEl.getAsJsonObject();
                targetBlockStates.add(targetObj.getAsJsonObject("state").get("Name").getAsString());
                targetTags.add(targetObj.getAsJsonObject("target").get("tag").getAsString());
            }
            assertTrue(targetBlockStates.contains("eln:" + ore.getId()),
                    "Missing stone ore target for " + id);
            assertTrue(targetBlockStates.contains("eln:" + ore.getDeepslateId()),
                    "Missing deepslate ore target for " + id);
            assertTrue(targetTags.contains("minecraft:stone_ore_replaceables"),
                    "Missing stone_ore_replaceables tag for " + id);
            assertTrue(targetTags.contains("minecraft:deepslate_ore_replaceables"),
                    "Missing deepslate_ore_replaceables tag for " + id);

            // Placed feature
            Path placedPath = DATA_ELN.resolve("worldgen/placed_feature/" + id + ".json");
            assertFileExists(placedPath);
            JsonObject placed = readJsonObject(placedPath);
            assertEquals(featureId, placed.get("feature").getAsString(),
                    "Placed feature reference mismatch for " + id);

            JsonArray placements = placed.getAsJsonArray("placement");
            Integer count = null;
            Integer minY = null;
            Integer maxY = null;
            for (JsonElement pEl : placements) {
                JsonObject pObj = pEl.getAsJsonObject();
                String type = pObj.get("type").getAsString();
                if ("minecraft:count".equals(type)) {
                    count = pObj.get("count").getAsInt();
                } else if ("minecraft:height_range".equals(type)) {
                    JsonObject height = pObj.getAsJsonObject("height");
                    minY = height.getAsJsonObject("min_inclusive").get("absolute").getAsInt();
                    maxY = height.getAsJsonObject("max_inclusive").get("absolute").getAsInt();
                }
            }
            assertEquals(ore.getVeinsPerChunk(), count, "Veins per chunk mismatch for " + id);
            assertEquals(ore.getMinY(), minY, "Min Y mismatch for " + id);
            assertEquals(ore.getMaxY(), maxY, "Max Y mismatch for " + id);
        }

        // Biome modifier
        Path biomeModifierPath = DATA_ELN.resolve("forge/biome_modifier/add_eln_ores.json");
        assertFileExists(biomeModifierPath);
        JsonObject biomeModifier = readJsonObject(biomeModifierPath);
        assertEquals("forge:add_features", biomeModifier.get("type").getAsString());
        assertEquals("underground_ores", biomeModifier.get("step").getAsString());
        Set<String> modifierFeatures = new HashSet<>();
        for (JsonElement f : biomeModifier.getAsJsonArray("features")) {
            modifierFeatures.add(f.getAsString());
        }
        assertTrue(modifierFeatures.containsAll(expectedFeatures),
                "Biome modifier missing ore features: expected " + expectedFeatures + ", got " + modifierFeatures);
    }

    @Test
    void allOreRecipesAreValidJsonWithValidElnIds() throws IOException {
        Path recipesDir = DATA_ELN.resolve("recipes");
        assertTrue(Files.isDirectory(recipesDir), "Recipes directory missing: " + recipesDir);

        List<Path> oreRecipes;
        try (Stream<Path> stream = Files.list(recipesDir)) {
            oreRecipes = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        String name = p.getFileName().toString();
                        return name.endsWith(".json")
                                && (name.contains("lead") || name.contains("tungsten") || name.contains("mercury"));
                    })
                    .sorted()
                    .toList();
        }

        assertFalse(oreRecipes.isEmpty(), "Expected ore recipes in " + recipesDir);
        assertTrue(oreRecipes.stream().anyMatch(p -> p.getFileName().toString().contains("lead")),
                "Missing lead recipes");
        assertTrue(oreRecipes.stream().anyMatch(p -> p.getFileName().toString().contains("tungsten")),
                "Missing tungsten recipes");
        assertTrue(oreRecipes.stream().anyMatch(p -> p.getFileName().toString().contains("mercury")),
                "Missing mercury recipes");

        for (Path recipePath : oreRecipes) {
            JsonObject recipe = readJsonObject(recipePath);
            String fileName = recipePath.getFileName().toString();
            assertNotNull(recipe.get("type"), "Recipe missing type: " + fileName);
            String type = recipe.get("type").getAsString();
            assertTrue(type.equals("minecraft:smelting") || type.equals("minecraft:blasting")
                            || type.equals("minecraft:crafting_shaped") || type.equals("minecraft:crafting_shapeless"),
                    "Unexpected ore recipe type '" + type + "' in " + fileName);

            List<String> referencedIds = collectItemIds(recipe);
            assertFalse(referencedIds.isEmpty(), "No item IDs found in recipe: " + fileName);
            for (String itemId : referencedIds) {
                if (itemId.startsWith("eln:")) {
                    assertTrue(VALID_ELN_ORE_IDS.contains(itemId),
                            "Invalid eln: ID '" + itemId + "' in recipe " + fileName);
                }
            }
        }
    }

    private static void verifyOreLootTable(String oreId, JsonObject lootTable) {
        JsonArray pools = lootTable.getAsJsonArray("pools");
        assertNotNull(pools, "Loot table missing pools: " + oreId);
        assertFalse(pools.isEmpty(), "Loot table pools empty: " + oreId);

        JsonObject firstEntry = pools.get(0).getAsJsonObject()
                .getAsJsonArray("entries").get(0).getAsJsonObject();
        assertEquals("minecraft:alternatives", firstEntry.get("type").getAsString(),
                "Expected alternatives entry in loot table for " + oreId);

        JsonArray children = firstEntry.getAsJsonArray("children");
        assertEquals(2, children.size(), "Expected 2 children (silk touch + drop) for " + oreId);

        JsonObject silkTouchChild = children.get(0).getAsJsonObject();
        assertEquals("eln:" + oreId, silkTouchChild.get("name").getAsString(),
                "Silk touch branch should drop eln:" + oreId);
        String silkTouchJson = silkTouchChild.toString();
        assertTrue(silkTouchJson.contains("minecraft:silk_touch"),
                "Missing minecraft:silk_touch condition in loot table for " + oreId);

        JsonObject dropChild = children.get(1).getAsJsonObject();
        String dropName = dropChild.get("name").getAsString();
        assertTrue(VALID_ELN_ORE_IDS.contains(dropName),
                "Invalid drop item '" + dropName + "' in loot table for " + oreId);
        String dropJson = dropChild.toString();
        assertTrue(dropJson.contains("minecraft:ore_drops"),
                "Missing minecraft:ore_drops formula in loot table for " + oreId);
    }

    private static List<String> collectItemIds(JsonElement element) {
        List<String> ids = new ArrayList<>();
        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            if (obj.has("item") && obj.get("item").isJsonPrimitive()) {
                ids.add(obj.get("item").getAsString());
            }
            if (obj.has("result")) {
                JsonElement res = obj.get("result");
                if (res.isJsonPrimitive()) {
                    ids.add(res.getAsString());
                } else if (res.isJsonObject() && res.getAsJsonObject().has("item")) {
                    ids.add(res.getAsJsonObject().get("item").getAsString());
                }
            }
            for (String key : obj.keySet()) {
                if (!key.equals("item") && !key.equals("result")) {
                    ids.addAll(collectItemIds(obj.get(key)));
                }
            }
        } else if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                ids.addAll(collectItemIds(child));
            }
        }
        return ids;
    }

    private static Set<String> readTagValues(Path tagPath) throws IOException {
        assertFileExists(tagPath);
        JsonObject tagJson = readJsonObject(tagPath);
        Set<String> values = new HashSet<>();
        for (JsonElement el : tagJson.getAsJsonArray("values")) {
            values.add(el.getAsString());
        }
        return values;
    }

    private static JsonObject readJsonObject(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonElement parsed = JsonParser.parseReader(reader);
            assertTrue(parsed != null && parsed.isJsonObject(), "Expected JSON object in " + path);
            return parsed.getAsJsonObject();
        }
    }

    private static void assertFileExists(Path path) {
        assertTrue(Files.exists(path) && Files.isRegularFile(path), "Missing required file: " + path);
    }

    private static void assertHasNonBlankString(JsonObject obj, String key, String fileName) {
        assertTrue(obj.has(key), "Missing key '" + key + "' in " + fileName);
        String value = obj.get(key).getAsString();
        assertFalse(value.isBlank(), "Blank translation for '" + key + "' in " + fileName);
    }
}
