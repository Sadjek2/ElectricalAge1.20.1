package mods.eln.datagen;

import mods.eln.advanced.AdvancedRegistries;
import mods.eln.advanced.FloodlightCore;
import mods.eln.cable.CableRegistries;
import mods.eln.cable.SpecialCableTier;
import mods.eln.cooling.CoolingRegistries;
import mods.eln.core.ModRegistries;
import mods.eln.fluid.FluidRegistries;
import mods.eln.furnace.FurnaceRegistries;
import mods.eln.fuse.FuseRegistries;
import mods.eln.gridnode.GridPoleVariant;
import mods.eln.gridnode.GridRegistries;
import mods.eln.integration.IntegrationRegistries;
import mods.eln.largemachines.LargeMachinesRegistries;
import mods.eln.largemachines.LargeTurbineCore;
import mods.eln.lighting.LampBulbSpec;
import mods.eln.lighting.LampSocketVariant;
import mods.eln.lighting.LightingRegistries;
import mods.eln.logic.LogicGateType;
import mods.eln.logic.LogicRegistries;
import mods.eln.machines.MachineRegistries;
import mods.eln.mechanical.MechanicalRegistries;
import mods.eln.mqtt.MqttRegistries;
import mods.eln.passives.PassiveDeviceType;
import mods.eln.passives.PassivesRegistries;
import mods.eln.ore.OreRegistries;
import mods.eln.railroad.RailroadRegistries;
import mods.eln.sensors.SensorRegistries;
import mods.eln.sensors.SensorVariant;
import mods.eln.storagebattery.StorageBatteryRegistries;
import mods.eln.thermal.ThermalRegistries;
import mods.eln.transformer.TransformerRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.common.crafting.conditions.IConditionBuilder;

import java.util.function.Consumer;

/**
 * Generates core Survival crafting recipes for ElectricalAge blocks and items.
 */
public class ElnRecipeProvider extends RecipeProvider implements IConditionBuilder {
    public ElnRecipeProvider(PackOutput output) {
        super(output);
    }

    @Override
    protected void buildRecipes(Consumer<FinishedRecipe> writer) {
        ItemLike cable = ModRegistries.COPPER_CABLE_ITEM.get();
        ItemLike hv200 = CableRegistries.HV_CABLE_200V_ITEM.get();
        ItemLike hv800 = CableRegistries.HV_CABLE_800V_ITEM.get();
        ItemLike hv3200 = CableRegistries.HV_CABLE_3200V_ITEM.get();
        ItemLike thermalCable = ThermalRegistries.THERMAL_CABLE_ITEM.get();
        ItemLike shaft = MechanicalRegistries.SIMPLE_SHAFT_ITEM.get();

        // --- Core & Fluid ---
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, cable, 8)
                .pattern("CCC")
                .define('C', Items.COPPER_INGOT)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModRegistries.SWITCH_ITEM.get())
                .pattern(" L ")
                .pattern(" C ")
                .define('L', Items.LEVER)
                .define('C', cable)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, ModRegistries.LAMP_ITEM.get())
                .pattern(" G ")
                .pattern("GCG")
                .pattern(" I ")
                .define('G', Items.GLASS)
                .define('C', cable)
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FluidRegistries.FLUID_TANK_ITEM.get())
                .pattern("IGI")
                .pattern("G G")
                .pattern("IGI")
                .define('I', Items.IRON_INGOT)
                .define('G', Items.GLASS)
                .unlockedBy("has_iron", has(Items.IRON_INGOT))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FluidRegistries.FLUID_PIPE_ITEM.get(), 6)
                .pattern("III")
                .pattern("   ")
                .pattern("III")
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_iron", has(Items.IRON_INGOT))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, shaft, 4)
                .pattern("III")
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_iron", has(Items.IRON_INGOT))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.TRANSPORTATION, RailroadRegistries.ELECTRIC_MINECART_ITEM.get())
                .pattern(" C ")
                .pattern("IMI")
                .define('C', cable)
                .define('I', Items.IRON_INGOT)
                .define('M', Items.MINECART)
                .unlockedBy("has_minecart", has(Items.MINECART))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.TRANSPORTATION, RailroadRegistries.UNDER_TRACK_POWER_ITEM.get(), 2)
                .pattern(" C ")
                .pattern("IRI")
                .define('C', cable)
                .define('I', Items.IRON_INGOT)
                .define('R', Items.RAIL)
                .unlockedBy("has_rail", has(Items.RAIL))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.TRANSPORTATION, RailroadRegistries.OVERHEAD_LINES_ITEM.get(), 2)
                .pattern("III")
                .pattern(" C ")
                .pattern("I I")
                .define('C', hv200)
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_hv200", has(hv200))
                .save(writer);

        // --- HV Cables, Fuses, Transformer, Cooling, Storage Battery ---
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, hv200, 6)
                .pattern("RCR")
                .pattern("CCC")
                .define('C', cable)
                .define('R', Items.REDSTONE)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, hv800, 6)
                .pattern("GGG")
                .pattern("CCC")
                .define('C', hv200)
                .define('G', Items.GOLD_INGOT)
                .unlockedBy("has_hv200", has(hv200))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, hv3200, 6)
                .pattern("TTT")
                .pattern("CCC")
                .define('C', hv800)
                .define('T', OreRegistries.TUNGSTEN_INGOT.get())
                .unlockedBy("has_hv800", has(hv800))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, FuseRegistries.ELECTRICAL_FUSE_HOLDER_ITEM.get())
                .pattern("I I")
                .pattern("C C")
                .pattern("III")
                .define('I', Items.IRON_INGOT)
                .define('C', cable)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FuseRegistries.ELECTRICAL_FUSE_10A_50V.get(), 2)
                .pattern("GCG")
                .define('G', Items.GLASS_PANE)
                .define('C', Items.COPPER_INGOT)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FuseRegistries.ELECTRICAL_FUSE_20A_50V.get(), 2)
                .pattern("ICI")
                .define('I', Items.IRON_NUGGET)
                .define('C', cable)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FuseRegistries.ELECTRICAL_FUSE_25A_200V.get(), 2)
                .pattern("GCG")
                .define('G', Items.GOLD_NUGGET)
                .define('C', hv200)
                .unlockedBy("has_hv200", has(hv200))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FuseRegistries.ELECTRICAL_FUSE_40A_800V.get(), 2)
                .pattern("TCT")
                .define('T', OreRegistries.TUNGSTEN_INGOT.get())
                .define('C', hv800)
                .unlockedBy("has_hv800", has(hv800))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, TransformerRegistries.VOLTAGE_TRANSFORMER_ITEM.get())
                .pattern("ICI")
                .pattern("CHH")
                .pattern("III")
                .define('I', Items.IRON_INGOT)
                .define('C', cable)
                .define('H', hv200)
                .unlockedBy("has_hv200", has(hv200))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, StorageBatteryRegistries.STORAGE_BATTERY_LV_ITEM.get())
                .pattern("ICI")
                .pattern("LRL")
                .pattern("III")
                .define('I', Items.IRON_INGOT)
                .define('C', cable)
                .define('L', OreRegistries.LEAD_INGOT.get())
                .define('R', Items.REDSTONE_BLOCK)
                .unlockedBy("has_lead", has(OreRegistries.LEAD_INGOT.get()))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, StorageBatteryRegistries.STORAGE_BATTERY_MV_ITEM.get())
                .pattern("IHI")
                .pattern("LBL")
                .pattern("III")
                .define('I', Items.IRON_INGOT)
                .define('H', hv200)
                .define('L', OreRegistries.LEAD_PLATE.get())
                .define('B', StorageBatteryRegistries.STORAGE_BATTERY_LV_ITEM.get())
                .unlockedBy("has_battery_lv", has(StorageBatteryRegistries.STORAGE_BATTERY_LV_ITEM.get()))
                .save(writer);

        // --- Thermal & Cooling ---
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, thermalCable, 6)
                .pattern("CCC")
                .pattern("III")
                .define('C', Items.COPPER_INGOT)
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ThermalRegistries.HEAT_FURNACE_ITEM.get())
                .pattern("SSS")
                .pattern("SFS")
                .pattern("STS")
                .define('S', Items.STONE_BRICKS)
                .define('F', Items.FURNACE)
                .define('T', thermalCable)
                .unlockedBy("has_thermal_cable", has(thermalCable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ThermalRegistries.COMBUSTION_CHAMBER_ITEM.get())
                .pattern("BIB")
                .pattern("I I")
                .pattern("BIB")
                .define('B', Items.BRICKS)
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_iron", has(Items.IRON_INGOT))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ThermalRegistries.HEAT_TURBINE_50V_ITEM.get())
                .pattern("ITI")
                .pattern("CSC")
                .pattern("ITI")
                .define('I', Items.IRON_INGOT)
                .define('T', thermalCable)
                .define('C', cable)
                .define('S', shaft)
                .unlockedBy("has_thermal_cable", has(thermalCable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ThermalRegistries.HEAT_TURBINE_200V_ITEM.get())
                .pattern("ITI")
                .pattern("HSH")
                .pattern("ITI")
                .define('I', Items.IRON_INGOT)
                .define('T', thermalCable)
                .define('H', hv200)
                .define('S', shaft)
                .unlockedBy("has_hv200", has(hv200))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ThermalRegistries.THERMAL_HEAT_EXCHANGER_ITEM.get())
                .pattern("IPI")
                .pattern("PTP")
                .pattern("IPI")
                .define('I', Items.IRON_INGOT)
                .define('P', FluidRegistries.FLUID_PIPE_ITEM.get())
                .define('T', thermalCable)
                .unlockedBy("has_thermal_cable", has(thermalCable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, CoolingRegistries.PASSIVE_THERMAL_DISSIPATOR_ITEM.get())
                .pattern("III")
                .pattern("CTC")
                .define('I', Items.IRON_BARS)
                .define('C', Items.COPPER_INGOT)
                .define('T', thermalCable)
                .unlockedBy("has_thermal_cable", has(thermalCable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, CoolingRegistries.ACTIVE_THERMAL_DISSIPATOR_ITEM.get())
                .pattern(" C ")
                .pattern("IPI")
                .define('C', cable)
                .define('I', Items.IRON_INGOT)
                .define('P', CoolingRegistries.PASSIVE_THERMAL_DISSIPATOR_ITEM.get())
                .unlockedBy("has_passive_dissipator", has(CoolingRegistries.PASSIVE_THERMAL_DISSIPATOR_ITEM.get()))
                .save(writer);

        // --- Mechanical ---
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, MechanicalRegistries.CRANKABLE_SHAFT_ITEM.get())
                .pattern(" S ")
                .pattern("III")
                .define('S', Items.STICK)
                .define('I', shaft)
                .unlockedBy("has_shaft", has(shaft))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, MechanicalRegistries.MECHANICAL_GENERATOR_ITEM.get())
                .pattern("IHI")
                .pattern("CSC")
                .pattern("IHI")
                .define('I', Items.IRON_INGOT)
                .define('H', hv200)
                .define('C', Items.COPPER_INGOT)
                .define('S', shaft)
                .unlockedBy("has_shaft", has(shaft))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, MechanicalRegistries.ELECTRICAL_MOTOR_ITEM.get())
                .pattern("IHI")
                .pattern("SRS")
                .pattern("IHI")
                .define('I', Items.IRON_INGOT)
                .define('H', hv200)
                .define('S', shaft)
                .define('R', Items.REDSTONE)
                .unlockedBy("has_shaft", has(shaft))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, MechanicalRegistries.CLUTCH_ITEM.get())
                .pattern(" C ")
                .pattern("SIS")
                .define('C', cable)
                .define('S', shaft)
                .define('I', Items.IRON_BLOCK)
                .unlockedBy("has_shaft", has(shaft))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, MechanicalRegistries.FLYWHEEL_ITEM.get())
                .pattern("III")
                .pattern("ISI")
                .pattern("III")
                .define('I', Items.IRON_INGOT)
                .define('S', shaft)
                .unlockedBy("has_shaft", has(shaft))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, MechanicalRegistries.TACHOMETER_ITEM.get())
                .pattern(" G ")
                .pattern("CSC")
                .define('G', Items.GLASS_PANE)
                .define('C', cable)
                .define('S', shaft)
                .unlockedBy("has_shaft", has(shaft))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, MechanicalRegistries.ROLLING_SHAFT_MACHINE_ITEM.get())
                .pattern("IPI")
                .pattern("ISI")
                .pattern("III")
                .define('I', Items.IRON_INGOT)
                .define('P', Items.PISTON)
                .define('S', shaft)
                .unlockedBy("has_shaft", has(shaft))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, MechanicalRegistries.JOINT_HUB_ITEM.get(), 2)
                .pattern(" S ")
                .pattern("SIS")
                .pattern(" S ")
                .define('S', shaft)
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_shaft", has(shaft))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, MechanicalRegistries.VERTICAL_HUB_ITEM.get(), 2)
                .pattern("SIS")
                .pattern(" S ")
                .define('S', shaft)
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_shaft", has(shaft))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, MechanicalRegistries.WIND_TURBINE_ITEM.get())
                .pattern("W W")
                .pattern(" G ")
                .pattern("W W")
                .define('W', ItemTags.PLANKS)
                .define('G', MechanicalRegistries.MECHANICAL_GENERATOR_ITEM.get())
                .unlockedBy("has_mech_gen", has(MechanicalRegistries.MECHANICAL_GENERATOR_ITEM.get()))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, MechanicalRegistries.WATER_TURBINE_ITEM.get())
                .pattern(" P ")
                .pattern("PGP")
                .pattern(" P ")
                .define('P', ItemTags.PLANKS)
                .define('G', cable)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        // --- GridNode Poles ---
        ItemLike utilityPole = GridRegistries.POLE_ITEMS.get(GridPoleVariant.UTILITY_POLE).get();
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, utilityPole, 2)
                .pattern("IHI")
                .pattern(" L ")
                .pattern(" L ")
                .define('I', Items.IRON_INGOT)
                .define('H', hv800)
                .define('L', ItemTags.LOGS)
                .unlockedBy("has_hv800", has(hv800))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, GridRegistries.POLE_ITEMS.get(GridPoleVariant.DIRECT_UTILITY_POLE).get())
                .pattern(" P ")
                .pattern(" H ")
                .define('P', utilityPole)
                .define('H', hv800)
                .unlockedBy("has_pole", has(utilityPole))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, GridRegistries.POLE_ITEMS.get(GridPoleVariant.UTILITY_POLE_TRANSFORMER).get())
                .pattern(" P ")
                .pattern(" T ")
                .define('P', utilityPole)
                .define('T', TransformerRegistries.VOLTAGE_TRANSFORMER_ITEM.get())
                .unlockedBy("has_pole", has(utilityPole))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, GridRegistries.POLE_ITEMS.get(GridPoleVariant.TRANSMISSION_TOWER).get(), 2)
                .pattern("IHI")
                .pattern(" I ")
                .pattern("I I")
                .define('I', Items.IRON_BLOCK)
                .define('H', hv3200)
                .unlockedBy("has_hv3200", has(hv3200))
                .save(writer);

        // --- Lighting (Lamp Supply, 7 Sockets, 6 Bulbs) ---
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, LightingRegistries.LAMP_SUPPLY_ITEM.get())
                .pattern("IRI")
                .pattern("GCG")
                .pattern("III")
                .define('I', Items.IRON_INGOT)
                .define('R', Items.REDSTONE)
                .define('G', Items.GOLD_INGOT)
                .define('C', cable)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        for (LampSocketVariant variant : LampSocketVariant.values()) {
            ItemLike accent = switch (variant) {
                case CLASSIC -> Items.GOLD_NUGGET;
                case SIMPLE -> Items.IRON_NUGGET;
                case FLAT -> Items.GLASS_PANE;
                case FLUORESCENT -> Items.GLOWSTONE_DUST;
                case ROBUST -> Items.IRON_BARS;
                case SCONCE -> Items.TORCH;
                case STREET_LIGHT -> Items.IRON_BLOCK;
            };
            ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, LightingRegistries.SOCKET_ITEMS.get(variant).get())
                    .pattern(" A ")
                    .pattern("ICI")
                    .define('A', accent)
                    .define('I', Items.IRON_INGOT)
                    .define('C', cable)
                    .unlockedBy("has_cable", has(cable))
                    .save(writer);
        }

        for (LampBulbSpec bulb : LampBulbSpec.values()) {
            ItemLike filament = switch (bulb) {
                case INCANDESCENT_50V -> OreRegistries.TUNGSTEN_INGOT.get();
                case CARBON_50V -> Items.COAL;
                case FLUORESCENT_50V -> OreRegistries.MERCURY.get();
                case FARMING_50V -> Items.BONE_MEAL;
                case LED_50V -> Items.GLOWSTONE_DUST;
                case HALOGEN_200V -> Items.QUARTZ;
            };
            ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, LightingRegistries.BULB_ITEMS.get(bulb).get(), 2)
                    .pattern(" G ")
                    .pattern("GFG")
                    .pattern(" I ")
                    .define('G', Items.GLASS)
                    .define('F', filament)
                    .define('I', Items.IRON_NUGGET)
                    .unlockedBy("has_glass", has(Items.GLASS))
                    .save(writer);
        }

        // --- Sensors ---
        for (SensorVariant sensor : SensorVariant.values()) {
            ItemLike probe = switch (sensor) {
                case VOLTAGE_SENSOR -> Items.GOLD_INGOT;
                case ELECTRICAL_SENSOR -> Items.COPPER_INGOT;
                case TEMPERATURE_SENSOR -> thermalCable;
                case THERMAL_SENSOR -> Items.BLAZE_POWDER;
                case LIGHT_SENSOR -> Items.DAYLIGHT_DETECTOR;
                case DAYLIGHT_SENSOR -> Items.CLOCK;
            };
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, SensorRegistries.SENSOR_ITEMS.get(sensor).get())
                    .pattern(" P ")
                    .pattern("CRC")
                    .define('P', probe)
                    .define('C', cable)
                    .define('R', Items.REDSTONE)
                    .unlockedBy("has_cable", has(cable))
                    .save(writer);
        }

        // --- Logic Gates & Signal Trimmer ---
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, LogicRegistries.SIGNAL_TRIMMER_ITEM.get())
                .pattern(" L ")
                .pattern("CRC")
                .define('L', Items.LEVER)
                .define('C', cable)
                .define('R', Items.REDSTONE)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        for (LogicGateType gate : LogicGateType.values()) {
            ItemLike keyItem = switch (gate) {
                case NOT_GATE -> Items.REDSTONE_TORCH;
                case AND_GATE -> Items.REDSTONE;
                case NAND_GATE -> Items.IRON_NUGGET;
                case OR_GATE -> Items.REPEATER;
                case NOR_GATE -> Items.GOLD_NUGGET;
                case XOR_GATE -> Items.COMPARATOR;
                case XNOR_GATE -> Items.QUARTZ;
                case SCHMITT_TRIGGER -> Items.AMETHYST_SHARD;
                case D_FLIP_FLOP -> Items.COPPER_INGOT;
                case OSCILLATOR -> Items.CLOCK;
            };
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, LogicRegistries.GATE_ITEMS.get(gate).get())
                    .pattern(" K ")
                    .pattern("CRC")
                    .pattern(" S ")
                    .define('K', keyItem)
                    .define('C', cable)
                    .define('R', Items.REDSTONE)
                    .define('S', Items.STONE_SLAB)
                    .unlockedBy("has_cable", has(cable))
                    .save(writer);
        }

        // --- Integration ---
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, IntegrationRegistries.FE_CONVERTER_ITEM.get())
                .pattern("ICI")
                .pattern("RTR")
                .pattern("IHI")
                .define('I', Items.IRON_INGOT)
                .define('C', Items.COPPER_BLOCK)
                .define('R', Items.REDSTONE_BLOCK)
                .define('T', TransformerRegistries.VOLTAGE_TRANSFORMER_ITEM.get())
                .define('H', hv200)
                .unlockedBy("has_transformer", has(TransformerRegistries.VOLTAGE_TRANSFORMER_ITEM.get()))
                .save(writer);

        // --- MQTT Telemetry ---
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, MqttRegistries.MQTT_ENERGY_METER_ITEM.get())
                .pattern(" R ")
                .pattern("CGC")
                .pattern(" I ")
                .define('R', Items.REDSTONE)
                .define('C', cable)
                .define('G', Items.GOLD_INGOT)
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, MqttRegistries.MQTT_SIGNAL_CONTROLLER_ITEM.get())
                .pattern("CRC")
                .pattern("RQR")
                .pattern("CRC")
                .define('C', cable)
                .define('R', Items.REDSTONE)
                .define('Q', Items.QUARTZ)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        // --- Core Tools, Generators & Upgrades ---
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModRegistries.MULTIMETER.get())
                .pattern(" C ")
                .pattern("RGR")
                .pattern(" I ")
                .define('C', cable)
                .define('R', Items.REDSTONE)
                .define('G', Items.GLASS_PANE)
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModRegistries.DC_GENERATOR_ITEM.get())
                .pattern(" I ")
                .pattern("CRC")
                .pattern(" I ")
                .define('I', Items.IRON_INGOT)
                .define('C', cable)
                .define('R', Items.REDSTONE_BLOCK)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModRegistries.FUEL_GENERATOR_50V_ITEM.get())
                .pattern("IPI")
                .pattern("CFC")
                .pattern("IHI")
                .define('I', Items.IRON_INGOT)
                .define('P', Items.PISTON)
                .define('C', cable)
                .define('F', Items.FURNACE)
                .define('H', Items.COPPER_INGOT)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModRegistries.FUEL_GENERATOR_200V_ITEM.get())
                .pattern("IPI")
                .pattern("HGH")
                .pattern("ICI")
                .define('I', Items.IRON_INGOT)
                .define('P', Items.PISTON)
                .define('H', hv200)
                .define('G', ModRegistries.FUEL_GENERATOR_50V_ITEM.get())
                .define('C', Items.COPPER_BLOCK)
                .unlockedBy("has_fuel_gen", has(ModRegistries.FUEL_GENERATOR_50V_ITEM.get()))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, MachineRegistries.MACHINE_BOOSTER.get())
                .pattern(" G ")
                .pattern("RCR")
                .pattern("IQI")
                .define('G', Items.GOLD_INGOT)
                .define('R', Items.REDSTONE)
                .define('C', hv200)
                .define('I', Items.IRON_INGOT)
                .define('Q', Items.QUARTZ)
                .unlockedBy("has_hv200", has(hv200))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FurnaceRegistries.THERMAL_INSULATION_ITEM.get())
                .pattern("WWW")
                .pattern("CCC")
                .pattern("WWW")
                .define('W', ItemTags.WOOL)
                .define('C', Items.CLAY_BALL)
                .unlockedBy("has_clay", has(Items.CLAY_BALL))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, FurnaceRegistries.REGULATOR_ON_OFF_1_ITEM.get())
                .pattern(" C ")
                .pattern("IRI")
                .define('C', cable)
                .define('I', Items.IRON_INGOT)
                .define('R', Items.REDSTONE_TORCH)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, FurnaceRegistries.REGULATOR_ON_OFF_10_ITEM.get())
                .pattern(" C ")
                .pattern("IRI")
                .define('C', cable)
                .define('I', Items.IRON_INGOT)
                .define('R', Items.REPEATER)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, FurnaceRegistries.REGULATOR_ANALOG_ITEM.get())
                .pattern("QCQ")
                .pattern("IRI")
                .define('Q', Items.QUARTZ)
                .define('C', cable)
                .define('I', Items.IRON_INGOT)
                .define('R', Items.COMPARATOR)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        // --- Specialized Cables & Passives (#26) ---
        for (SpecialCableTier tier : SpecialCableTier.values()) {
            ItemLike accent = switch (tier) {
                case SIGNAL -> Items.REDSTONE;
                case GROUND -> Items.LIME_DYE;
                case RS485 -> Items.GOLD_NUGGET;
                case CURRENT_LOW -> Items.IRON_NUGGET;
                case CURRENT_MEDIUM -> Items.IRON_INGOT;
                case CURRENT_HIGH -> Items.GOLD_INGOT;
            };
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, CableRegistries.SPECIAL_CABLE_ITEMS.get(tier).get(), 6)
                    .pattern("CCC")
                    .pattern(" A ")
                    .define('C', cable)
                    .define('A', accent)
                    .unlockedBy("has_cable", has(cable))
                    .save(writer);
        }

        for (PassiveDeviceType type : PassiveDeviceType.values()) {
            if (type.getCategory() == PassiveDeviceType.Category.CREATIVE_VOLTAGE
                    || type.getCategory() == PassiveDeviceType.Category.CREATIVE_CURRENT) {
                continue;
            }
            ItemLike coreItem = switch (type) {
                case CABLE_HUB -> Items.COPPER_BLOCK;
                case POWER_SOCKET -> Items.IRON_BLOCK;
                case POWER_RESISTOR -> Items.COAL;
                case RHEOSTAT -> Items.LEVER;
                case THERMISTOR -> thermalCable;
                case SIGNAL_INDUCTOR -> Items.STRING;
                case POWER_INDUCTOR -> Items.IRON_INGOT;
                case RELAY_MV -> hv200;
                case RELAY_HV -> hv800;
                case RELAY_VHV -> hv3200;
                case CURRENT_RELAY -> Items.COMPARATOR;
                case HV_SWITCH_200V -> Items.REPEATER;
                case HV_SWITCH_800V -> Items.OBSERVER;
                default -> Items.REDSTONE;
            };
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, PassivesRegistries.ITEMS_MAP.get(type).get())
                    .pattern(" K ")
                    .pattern("CRC")
                    .define('K', coreItem)
                    .define('C', cable)
                    .define('R', Items.REDSTONE)
                    .unlockedBy("has_cable", has(cable))
                    .save(writer);
        }

        // --- Advanced Machines, Special Blocks & Festive Lighting (#27) ---
        ItemLike arcClayIngot = AdvancedRegistries.ARC_CLAY_INGOT.get();
        ItemLike arcMetalIngot = AdvancedRegistries.ARC_METAL_INGOT.get();
        ItemLike arcClayBlock = AdvancedRegistries.ARC_CLAY_BLOCK_ITEM.get();
        ItemLike arcMetalBlock = AdvancedRegistries.ARC_METAL_BLOCK_ITEM.get();

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, arcClayIngot, 4)
                .pattern("CS")
                .pattern("KL")
                .define('C', Items.CLAY_BALL)
                .define('S', Items.SAND)
                .define('K', Items.COAL)
                .define('L', Items.BRICK)
                .unlockedBy("has_clay", has(Items.CLAY_BALL))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, arcClayBlock)
                .pattern("AA")
                .pattern("AA")
                .define('A', arcClayIngot)
                .unlockedBy("has_arc_clay", has(arcClayIngot))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, arcMetalIngot, 2)
                .pattern("IT")
                .pattern("TI")
                .define('I', Items.IRON_INGOT)
                .define('T', OreRegistries.TUNGSTEN_INGOT.get())
                .unlockedBy("has_tungsten", has(OreRegistries.TUNGSTEN_INGOT.get()))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, arcMetalBlock)
                .pattern("MM")
                .pattern("MM")
                .define('M', arcMetalIngot)
                .unlockedBy("has_arc_metal", has(arcMetalIngot))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, AdvancedRegistries.ARC_FURNACE_ITEM.get())
                .pattern("ACA")
                .pattern("MBM")
                .pattern("CHC")
                .define('A', arcClayBlock)
                .define('C', arcMetalIngot)
                .define('M', OreRegistries.TUNGSTEN_INGOT.get())
                .define('B', Items.BLAST_FURNACE)
                .define('H', hv800)
                .unlockedBy("has_arc_clay_block", has(arcClayBlock))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, AdvancedRegistries.FABRICATOR_ITEM.get())
                .pattern("IRI")
                .pattern("LCL")
                .pattern("IHI")
                .define('I', Items.IRON_INGOT)
                .define('R', Items.REDSTONE_BLOCK)
                .define('L', OreRegistries.LEAD_PLATE.get())
                .define('C', Items.CRAFTING_TABLE)
                .define('H', hv200)
                .unlockedBy("has_hv200", has(hv200))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, AdvancedRegistries.AUTO_MINER_ITEM.get())
                .pattern("IHI")
                .pattern("SDS")
                .pattern("IRI")
                .define('I', Items.IRON_BLOCK)
                .define('H', hv200)
                .define('S', shaft)
                .define('D', Items.DIAMOND_PICKAXE)
                .define('R', Items.REDSTONE)
                .unlockedBy("has_hv200", has(hv200))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, AdvancedRegistries.EGG_INCUBATOR_ITEM.get())
                .pattern("GGG")
                .pattern("IHI")
                .pattern("ICI")
                .define('G', Items.GLASS)
                .define('I', Items.IRON_INGOT)
                .define('H', Items.HAY_BLOCK)
                .define('C', cable)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, AdvancedRegistries.TREE_RESIN_COLLECTOR_ITEM.get())
                .pattern("IPI")
                .pattern(" B ")
                .pattern(" I ")
                .define('I', Items.IRON_INGOT)
                .define('P', ItemTags.PLANKS)
                .define('B', Items.BUCKET)
                .unlockedBy("has_iron", has(Items.IRON_INGOT))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, AdvancedRegistries.TURRET_ITEM.get())
                .pattern("MDM")
                .pattern("OHO")
                .pattern("IBI")
                .define('M', arcMetalIngot)
                .define('D', Items.DISPENSER)
                .define('O', Items.OBSERVER)
                .define('H', hv800)
                .define('I', Items.IRON_INGOT)
                .define('B', Items.IRON_BLOCK)
                .unlockedBy("has_hv800", has(hv800))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.TRANSPORTATION, AdvancedRegistries.TELEPORTER_ITEM.get())
                .pattern("OEO")
                .pattern("MHM")
                .pattern("ODO")
                .define('O', Items.OBSIDIAN)
                .define('E', Items.ENDER_PEARL)
                .define('M', arcMetalBlock)
                .define('H', hv800)
                .define('D', Items.DIAMOND)
                .unlockedBy("has_arc_metal_block", has(arcMetalBlock))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, AdvancedRegistries.LIGHT_ITEMS.get(FloodlightCore.LightSpec.BASIC_FLOODLIGHT).get())
                .pattern("GGG")
                .pattern("ILI")
                .pattern("ICI")
                .define('G', Items.GLASS)
                .define('I', Items.IRON_INGOT)
                .define('L', Items.GLOWSTONE)
                .define('C', cable)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, AdvancedRegistries.LIGHT_ITEMS.get(FloodlightCore.LightSpec.MOTORIZED_FLOODLIGHT).get())
                .pattern(" R ")
                .pattern("IFI")
                .pattern(" H ")
                .define('R', Items.REDSTONE)
                .define('I', Items.IRON_INGOT)
                .define('F', AdvancedRegistries.LIGHT_ITEMS.get(FloodlightCore.LightSpec.BASIC_FLOODLIGHT).get())
                .define('H', hv200)
                .unlockedBy("has_hv200", has(hv200))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, AdvancedRegistries.LIGHT_ITEMS.get(FloodlightCore.LightSpec.CHRISTMAS_TREE).get())
                .pattern(" G ")
                .pattern("DSD")
                .pattern(" C ")
                .define('G', Items.GOLD_NUGGET)
                .define('D', Items.GLOWSTONE_DUST)
                .define('S', Items.SPRUCE_SAPLING)
                .define('C', cable)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, AdvancedRegistries.LIGHT_ITEMS.get(FloodlightCore.LightSpec.HOLIDAY_CANDLE).get())
                .pattern(" N ")
                .pattern(" G ")
                .pattern(" C ")
                .define('N', Items.CANDLE)
                .define('G', Items.GOLD_INGOT)
                .define('C', cable)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, AdvancedRegistries.LIGHT_ITEMS.get(FloodlightCore.LightSpec.STRING_LIGHTS).get(), 4)
                .pattern("SSS")
                .pattern("DCD")
                .define('S', Items.STRING)
                .define('D', Items.GLOWSTONE_DUST)
                .define('C', cable)
                .unlockedBy("has_cable", has(cable))
                .save(writer);

        // --- Large Machines & Grid Switchgear (#28) ---
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, LargeMachinesRegistries.GRID_SWITCH_ITEM.get())
                .pattern("ILI")
                .pattern("HRH")
                .pattern("ICI")
                .define('I', Items.IRON_BLOCK)
                .define('L', Items.LEVER)
                .define('H', hv3200)
                .define('R', Items.REDSTONE)
                .define('C', Items.COPPER_BLOCK)
                .unlockedBy("has_hv3200", has(hv3200))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, LargeMachinesRegistries.GRID_TRANSFORMER_ITEM.get())
                .pattern("CHC")
                .pattern("ITI")
                .pattern("CHC")
                .define('C', Items.COPPER_BLOCK)
                .define('H', hv3200)
                .define('I', Items.IRON_BLOCK)
                .define('T', TransformerRegistries.VOLTAGE_TRANSFORMER_ITEM.get())
                .unlockedBy("has_hv3200", has(hv3200))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, LargeMachinesRegistries.LARGE_WIND_TURBINE_ITEM.get())
                .pattern("IWI")
                .pattern("SHS")
                .pattern("IBI")
                .define('I', Items.IRON_INGOT)
                .define('W', MechanicalRegistries.WIND_TURBINE_ITEM.get())
                .define('S', shaft)
                .define('H', hv200)
                .define('B', Items.IRON_BLOCK)
                .unlockedBy("has_hv200", has(hv200))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, LargeMachinesRegistries.LARGE_SHAFT_MOTOR_ITEM.get())
                .pattern("MHM")
                .pattern("SES")
                .pattern("MBM")
                .define('M', arcMetalIngot)
                .define('H', hv800)
                .define('S', shaft)
                .define('E', MechanicalRegistries.ELECTRICAL_MOTOR_ITEM.get())
                .define('B', Items.IRON_BLOCK)
                .unlockedBy("has_hv800", has(hv800))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, LargeMachinesRegistries.TURBINE_ITEMS.get(LargeTurbineCore.Kind.LARGE_STEAM_TURBINE).get())
                .pattern("CTC")
                .pattern("SFS")
                .pattern("IBI")
                .define('C', Items.COPPER_BLOCK)
                .define('T', ThermalRegistries.HEAT_TURBINE_200V_ITEM.get())
                .define('S', shaft)
                .define('F', FluidRegistries.FLUID_TANK_ITEM.get())
                .define('I', Items.IRON_INGOT)
                .define('B', Items.IRON_BLOCK)
                .unlockedBy("has_fluid_tank", has(FluidRegistries.FLUID_TANK_ITEM.get()))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, LargeMachinesRegistries.TURBINE_ITEMS.get(LargeTurbineCore.Kind.LARGE_GAS_TURBINE).get())
                .pattern("MFM")
                .pattern("SGS")
                .pattern("IBI")
                .define('M', arcMetalIngot)
                .define('F', FluidRegistries.FLUID_TANK_ITEM.get())
                .define('S', shaft)
                .define('G', ModRegistries.FUEL_GENERATOR_200V_ITEM.get())
                .define('I', Items.IRON_INGOT)
                .define('B', Items.IRON_BLOCK)
                .unlockedBy("has_arc_metal", has(arcMetalIngot))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, LargeMachinesRegistries.TURBINE_ITEMS.get(LargeTurbineCore.Kind.RADIAL_MOTOR).get())
                .pattern("IPI")
                .pattern("SFS")
                .pattern("ICI")
                .define('I', Items.IRON_INGOT)
                .define('P', Items.PISTON)
                .define('S', shaft)
                .define('F', FluidRegistries.FLUID_PIPE_ITEM.get())
                .define('C', Items.COPPER_INGOT)
                .unlockedBy("has_shaft", has(shaft))
                .save(writer);
    }
}

