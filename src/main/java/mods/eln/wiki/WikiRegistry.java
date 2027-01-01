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
                "copper_cable", "voltage_transformer", "electrical_furnace"
        ));
        register(WikiPage.create(
                "solar_panel",
                WikiCategory.GENERATION,
                "eln:solar_panel_small",
                "minecraft:daylight_detector",
                false,
                "solar_tracker", "diode", "voltage_transformer"
        ));
        register(WikiPage.create(
                "heat_power",
                WikiCategory.GENERATION,
                "eln:heat_furnace",
                "minecraft:furnace",
                true,
                "fluid_system", "thermal_dissipator", "voltage_transformer"
        ));
        register(WikiPage.create(
                "mechanical_system",
                WikiCategory.GENERATION,
                "eln:mechanical_generator",
                "minecraft:piston",
                true,
                "rolling_shaft_machine", "large_turbines_and_motors", "hv_cables"
        ));
        register(WikiPage.create(
                "large_turbines_and_motors",
                WikiCategory.GENERATION,
                "eln:large_steam_turbine",
                "minecraft:piston",
                true,
                "mechanical_system", "fluid_system", "hv_cables"
        ));

        // Storage & Grid
        register(WikiPage.create(
                "copper_cable",
                WikiCategory.STORAGE_AND_GRID,
                "eln:copper_cable",
                "minecraft:copper_ingot",
                true,
                "basics_ports", "switch_block", "voltage_transformer"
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
                "power_capacitor",
                WikiCategory.STORAGE_AND_GRID,
                "eln:power_capacitor",
                "eln:test_capacitor",
                true,
                "fuel_generator", "solar_panel", "copper_cable"
        ));
        register(WikiPage.create(
                "voltage_transformer",
                WikiCategory.STORAGE_AND_GRID,
                "eln:voltage_transformer",
                "minecraft:iron_block",
                true,
                "hv_cables", "electrical_breaker", "fuel_generator"
        ));
        register(WikiPage.create(
                "electrical_breaker",
                WikiCategory.STORAGE_AND_GRID,
                "eln:electrical_breaker",
                "minecraft:lever",
                true,
                "voltage_transformer", "electrical_fuse_holder", "copper_cable"
        ));
        register(WikiPage.create(
                "electrical_fuse_holder",
                WikiCategory.STORAGE_AND_GRID,
                "eln:electrical_fuse_holder",
                "minecraft:iron_bars",
                true,
                "electrical_breaker", "voltage_transformer", "copper_cable"
        ));
        register(WikiPage.create(
                "storage_battery",
                WikiCategory.STORAGE_AND_GRID,
                "eln:storage_battery_50v",
                "minecraft:redstone_block",
                true,
                "battery_charger", "power_capacitor", "solar_panel"
        ));
        register(WikiPage.create(
                "battery_charger",
                WikiCategory.STORAGE_AND_GRID,
                "eln:battery_charger",
                "minecraft:chest",
                false,
                "storage_battery", "multimeter", "copper_cable"
        ));
        register(WikiPage.create(
                "thermal_dissipator",
                WikiCategory.STORAGE_AND_GRID,
                "eln:thermal_dissipator_passive",
                "minecraft:ice",
                false,
                "copper_cable", "electrical_furnace", "fuel_generator"
        ));
        register(WikiPage.create(
                "hv_cables",
                WikiCategory.STORAGE_AND_GRID,
                "eln:hv_cable_200v",
                "minecraft:copper_ingot",
                true,
                "copper_cable", "voltage_transformer", "electrical_fuse_holder"
        ));
        register(WikiPage.create(
                "grid_poles",
                WikiCategory.STORAGE_AND_GRID,
                "eln:utility_pole",
                "minecraft:oak_fence",
                true,
                "large_grid_switchgear", "hv_cables", "voltage_transformer"
        ));
        register(WikiPage.create(
                "large_grid_switchgear",
                WikiCategory.STORAGE_AND_GRID,
                "eln:grid_transformer",
                "minecraft:iron_block",
                true,
                "grid_poles", "voltage_transformer", "hv_cables"
        ));
        register(WikiPage.create(
                "fluid_system",
                WikiCategory.STORAGE_AND_GRID,
                "eln:fluid_tank",
                "minecraft:bucket",
                false,
                "heat_power", "fuel_generator", "thermal_dissipator"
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
                "fuel_generator", "voltage_transformer", "basics_ports"
        ));
        register(WikiPage.create(
                "electrical_machines",
                WikiCategory.CONSUMERS,
                "eln:macerator_50v",
                "minecraft:iron_pickaxe",
                true,
                "rolling_shaft_machine", "electrical_furnace", "voltage_transformer"
        ));
        register(WikiPage.create(
                "rolling_shaft_machine",
                WikiCategory.CONSUMERS,
                "eln:rolling_shaft_machine",
                "minecraft:anvil",
                false,
                "mechanical_system", "electrical_machines", "copper_cable"
        ));
        register(WikiPage.create(
                "lighting_system",
                WikiCategory.CONSUMERS,
                "eln:lamp_supply",
                "minecraft:lantern",
                true,
                "lamp", "copper_cable", "switch_block"
        ));
        register(WikiPage.create(
                "arc_furnace_and_fabricator",
                WikiCategory.CONSUMERS,
                "eln:arc_furnace_800v",
                "minecraft:netherite_ingot",
                true,
                "hv_cables", "voltage_transformer", "electrical_machines"
        ));
        register(WikiPage.create(
                "autominer_turret_teleporter",
                WikiCategory.CONSUMERS,
                "eln:auto_miner",
                "minecraft:ender_pearl",
                true,
                "hv_cables", "voltage_transformer", "storage_battery"
        ));
        register(WikiPage.create(
                "egg_incubator_and_resin",
                WikiCategory.CONSUMERS,
                "eln:egg_incubator",
                "minecraft:egg",
                false,
                "copper_cable", "electrical_furnace", "lighting_system"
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
                "basics_electricity", "fuel_generator", "voltage_transformer"
        ));
        register(WikiPage.create(
                "solar_tracker",
                WikiCategory.TOOLS,
                "eln:solar_tracker",
                "minecraft:sunflower",
                false,
                "solar_panel", "power_capacitor"
        ));

        // Part B: Logic 0-5V, Sensors, Passives, Switching, Railroad, FE & MQTT
        register(WikiPage.create(
                "logic_gates",
                WikiCategory.LOGIC_AUTOMATION,
                "eln:and_gate",
                "minecraft:comparator",
                true,
                "signal_trimmer", "sensors", "redstone_io"
        ));
        register(WikiPage.create(
                "signal_trimmer",
                WikiCategory.LOGIC_AUTOMATION,
                "eln:signal_trimmer",
                "minecraft:lever",
                true,
                "logic_gates", "sensors", "hv_switches_and_relays"
        ));
        register(WikiPage.create(
                "sensors",
                WikiCategory.LOGIC_AUTOMATION,
                "eln:voltage_sensor",
                "minecraft:observer",
                true,
                "logic_gates", "signal_trimmer", "redstone_io"
        ));
        register(WikiPage.create(
                "passives_resistors_inductors",
                WikiCategory.STORAGE_AND_GRID,
                "eln:power_resistor",
                "minecraft:copper_ingot",
                true,
                "hv_switches_and_relays", "copper_cable", "signal_trimmer"
        ));
        register(WikiPage.create(
                "hv_switches_and_relays",
                WikiCategory.LOGIC_AUTOMATION,
                "eln:electrical_relay_hv",
                "minecraft:lever",
                true,
                "electrical_relay", "switch_block", "passives_resistors_inductors"
        ));
        register(WikiPage.create(
                "creative_sources",
                WikiCategory.TOOLS,
                "eln:creative_voltage_source",
                "minecraft:command_block",
                true,
                "multimeter", "passives_resistors_inductors", "basics_electricity"
        ));
        register(WikiPage.create(
                "electric_railroad",
                WikiCategory.CONSUMERS,
                "eln:electric_minecart",
                "minecraft:minecart",
                true,
                "copper_cable", "fe_converter", "basics_ports"
        ));
        register(WikiPage.create(
                "fe_converter",
                WikiCategory.STORAGE_AND_GRID,
                "eln:fe_converter",
                "minecraft:redstone_block",
                true,
                "electric_railroad", "mqtt_telemetry", "power_capacitor"
        ));
        register(WikiPage.create(
                "mqtt_telemetry",
                WikiCategory.LOGIC_AUTOMATION,
                "eln:mqtt_energy_meter",
                "minecraft:comparator",
                true,
                "fe_converter", "sensors", "logic_gates"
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
