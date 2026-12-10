package mods.eln.wiki;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Central catalog of all ElectricalAge 1.20.1 Wiki pages.
 */
public final class WikiRegistry {
    private static final List<WikiPage> PAGES = new ArrayList<>();
    private static final Map<String, WikiPage> BY_ID = new LinkedHashMap<>();

    static {
        // Basics
        register(WikiPage.create(
                "basics_electricity",
                WikiCategory.BASICS,
                "eln:eln_wiki_book",
                "minecraft:book",
                true,
                "basics_ports", "multimeter", "copper_cable"
        ));
        register(WikiPage.create(
                "basics_ports",
                WikiCategory.BASICS,
                "eln:copper_cable",
                "minecraft:copper_ingot",
                false,
                "basics_electricity", "copper_cable", "electrical_furnace"
        ));

        // Generation
        register(WikiPage.create(
                "dc_generator",
                WikiCategory.GENERATION,
                "eln:dc_generator",
                "minecraft:redstone_block",
                false,
                "copper_cable", "lamp", "switch_block"
        ));
        register(WikiPage.create(
                "fuel_generator",
                WikiCategory.GENERATION,
                "eln:fuel_generator_50v",
                "minecraft:furnace",
                true,
                "copper_cable", "test_transformer", "electrical_furnace"
        ));
        register(WikiPage.create(
                "solar_panel",
                WikiCategory.GENERATION,
                "eln:solar_panel_small",
                "minecraft:daylight_detector",
                false,
                "solar_tracker", "diode", "test_transformer"
        ));

        // Storage & Grid
        register(WikiPage.create(
                "copper_cable",
                WikiCategory.STORAGE_AND_GRID,
                "eln:copper_cable",
                "minecraft:copper_ingot",
                true,
                "basics_ports", "switch_block", "test_transformer"
        ));
        register(WikiPage.create(
                "switch_block",
                WikiCategory.STORAGE_AND_GRID,
                "eln:switch_block",
                "minecraft:lever",
                true,
                "copper_cable", "electrical_relay", "lamp"
        ));
        register(WikiPage.create(
                "test_transformer",
                WikiCategory.STORAGE_AND_GRID,
                "eln:test_transformer",
                "minecraft:iron_block",
                true,
                "fuel_generator", "solar_panel", "electrical_furnace"
        ));
        register(WikiPage.create(
                "power_capacitor",
                WikiCategory.STORAGE_AND_GRID,
                "eln:power_capacitor",
                "eln:test_capacitor",
                true,
                "fuel_generator", "solar_panel", "copper_cable"
        ));

        // Consumers
        register(WikiPage.create(
                "lamp",
                WikiCategory.CONSUMERS,
                "eln:lamp",
                "minecraft:redstone_lamp",
                true,
                "dc_generator", "switch_block", "copper_cable"
        ));
        register(WikiPage.create(
                "electrical_furnace",
                WikiCategory.CONSUMERS,
                "eln:electrical_furnace",
                "minecraft:blast_furnace",
                true,
                "fuel_generator", "test_transformer", "basics_ports"
        ));

        // Logic & Automation
        register(WikiPage.create(
                "diode",
                WikiCategory.LOGIC_AUTOMATION,
                "eln:diode",
                "minecraft:repeater",
                true,
                "solar_panel", "power_capacitor", "electrical_relay"
        ));
        register(WikiPage.create(
                "electrical_relay",
                WikiCategory.LOGIC_AUTOMATION,
                "eln:electrical_relay",
                "minecraft:comparator",
                true,
                "redstone_io", "switch_block", "diode"
        ));
        register(WikiPage.create(
                "redstone_io",
                WikiCategory.LOGIC_AUTOMATION,
                "eln:electrical_redstone_input",
                "minecraft:redstone",
                false,
                "electrical_relay", "diode", "basics_electricity"
        ));

        // Tools
        register(WikiPage.create(
                "multimeter",
                WikiCategory.TOOLS,
                "eln:multimeter",
                "minecraft:compass",
                false,
                "basics_electricity", "fuel_generator", "test_transformer"
        ));
        register(WikiPage.create(
                "solar_tracker",
                WikiCategory.TOOLS,
                "eln:solar_tracker",
                "minecraft:sunflower",
                false,
                "solar_panel", "power_capacitor"
        ));
    }

    private WikiRegistry() {
    }

    private static void register(WikiPage page) {
        if (BY_ID.containsKey(page.id())) {
            throw new IllegalStateException("Duplicate wiki page id: " + page.id());
        }
        PAGES.add(page);
        BY_ID.put(page.id(), page);
    }

    public static List<WikiPage> getAllPages() {
        return Collections.unmodifiableList(PAGES);
    }

    public static List<WikiPage> getPagesByCategory(WikiCategory category) {
        List<WikiPage> result = new ArrayList<>();
        for (WikiPage page : PAGES) {
            if (page.category() == category) {
                result.add(page);
            }
        }
        return result;
    }

    public static Optional<WikiPage> getPage(String id) {
        return Optional.ofNullable(BY_ID.get(id));
    }
}
