package mods.eln.core;

import mods.eln.ElnMod;
import mods.eln.blocks.CopperCableBlock;
import mods.eln.blocks.DcGeneratorBlock;
import mods.eln.blocks.FuelGeneratorBlock;
import mods.eln.blocks.LampBlock;
import mods.eln.blocks.SwitchBlock;
import mods.eln.blocks.TestCapacitorBlock;
import mods.eln.blocks.TestTransformerBlock;
import mods.eln.items.MultimeterItem;
import mods.eln.menu.DcGeneratorMenu;
import mods.eln.menu.FuelGeneratorMenu;
import mods.eln.node.ElnNodeBlockEntity;
import mods.eln.node.FuelGeneratorBlockEntity;
import mods.eln.sim.FuelGeneratorLogic;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Central Forge DeferredRegister declarations for ElectricalAge 1.20.1.
 */
public final class ModRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ElnMod.MOD_ID);
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<MenuType<FuelGeneratorMenu>> FUEL_GENERATOR_MENU = MENUS.register(
            "fuel_generator",
            () -> IForgeMenuType.create(FuelGeneratorMenu::new)
    );

    public static final RegistryObject<MenuType<DcGeneratorMenu>> DC_GENERATOR_MENU = MENUS.register(
            "dc_generator",
            () -> IForgeMenuType.create(DcGeneratorMenu::new)
    );

    public static final RegistryObject<SoundEvent> FUEL_GENERATOR_SOUND = SOUND_EVENTS.register(
            "fuel_generator",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ElnMod.MOD_ID, "fuel_generator"))
    );

    public static final RegistryObject<Block> FUEL_GENERATOR_50V_BLOCK = BLOCKS.register(
            "fuel_generator_50v",
            () -> new FuelGeneratorBlock(
                    FuelGeneratorLogic.Tier.LV_50V,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(3.5f, 6.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()
            )
    );

    public static final RegistryObject<Block> FUEL_GENERATOR_200V_BLOCK = BLOCKS.register(
            "fuel_generator_200v",
            () -> new FuelGeneratorBlock(
                    FuelGeneratorLogic.Tier.MV_200V,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(4.0f, 7.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()
            )
    );

    public static final RegistryObject<Block> DC_GENERATOR_BLOCK = BLOCKS.register(
            "dc_generator",
            () -> new DcGeneratorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0f, 5.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Block> COPPER_CABLE_BLOCK = BLOCKS.register(
            "copper_cable",
            () -> new CopperCableBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(1.0f, 2.0f)
                    .sound(SoundType.COPPER)
                    .noOcclusion())
    );

    public static final RegistryObject<Block> SWITCH_BLOCK = BLOCKS.register(
            "switch_block",
            () -> new SwitchBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.0f, 3.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Block> LAMP_BLOCK = BLOCKS.register(
            "lamp",
            () -> new LampBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_YELLOW)
                    .strength(1.5f, 2.0f)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(LampBlock.LIGHT_LEVEL)))
    );

    public static final RegistryObject<Block> TEST_TRANSFORMER_BLOCK = BLOCKS.register(
            "test_transformer",
            () -> new TestTransformerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0f, 5.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Block> TEST_CAPACITOR_BLOCK = BLOCKS.register(
            "test_capacitor",
            () -> new TestCapacitorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5f, 4.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> FUEL_GENERATOR_50V_ITEM = ITEMS.register(
            "fuel_generator_50v",
            () -> new BlockItem(FUEL_GENERATOR_50V_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> FUEL_GENERATOR_200V_ITEM = ITEMS.register(
            "fuel_generator_200v",
            () -> new BlockItem(FUEL_GENERATOR_200V_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> DC_GENERATOR_ITEM = ITEMS.register(
            "dc_generator",
            () -> new BlockItem(DC_GENERATOR_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> COPPER_CABLE_ITEM = ITEMS.register(
            "copper_cable",
            () -> new BlockItem(COPPER_CABLE_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> SWITCH_ITEM = ITEMS.register(
            "switch_block",
            () -> new BlockItem(SWITCH_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> LAMP_ITEM = ITEMS.register(
            "lamp",
            () -> new BlockItem(LAMP_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> TEST_TRANSFORMER_ITEM = ITEMS.register(
            "test_transformer",
            () -> new BlockItem(TEST_TRANSFORMER_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> TEST_CAPACITOR_ITEM = ITEMS.register(
            "test_capacitor",
            () -> new BlockItem(TEST_CAPACITOR_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> MULTIMETER = ITEMS.register(
            "multimeter",
            () -> new MultimeterItem(new Item.Properties().stacksTo(1))
    );

    public static final RegistryObject<BlockEntityType<ElnNodeBlockEntity>> NODE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "node",
                    () -> BlockEntityType.Builder.of(
                            ElnNodeBlockEntity::new,
                            DC_GENERATOR_BLOCK.get(),
                            COPPER_CABLE_BLOCK.get(),
                            SWITCH_BLOCK.get(),
                            LAMP_BLOCK.get(),
                            TEST_TRANSFORMER_BLOCK.get(),
                            TEST_CAPACITOR_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<BlockEntityType<FuelGeneratorBlockEntity>> FUEL_GENERATOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "fuel_generator",
                    () -> BlockEntityType.Builder.of(
                            FuelGeneratorBlockEntity::new,
                            FUEL_GENERATOR_50V_BLOCK.get(),
                            FUEL_GENERATOR_200V_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<CreativeModeTab> MAIN_TAB = CREATIVE_MODE_TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.eln"))
                    .icon(() -> new ItemStack(mods.eln.cable.CableRegistries.HV_CABLE_200V_ITEM.get()))
                    .displayItems((parameters, output) -> {
                        // Cables, hubs & sockets
                        output.accept(COPPER_CABLE_ITEM.get());
                        output.accept(mods.eln.cable.CableRegistries.HV_CABLE_200V_ITEM.get());
                        output.accept(mods.eln.cable.CableRegistries.HV_CABLE_800V_ITEM.get());
                        output.accept(mods.eln.cable.CableRegistries.HV_CABLE_3200V_ITEM.get());
                        for (mods.eln.cable.SpecialCableTier tier : mods.eln.cable.SpecialCableTier.values()) {
                            output.accept(mods.eln.cable.CableRegistries.SPECIAL_CABLE_ITEMS.get(tier).get());
                        }
                        output.accept(mods.eln.passives.PassivesRegistries.ITEMS_MAP.get(mods.eln.passives.PassiveDeviceType.CABLE_HUB).get());
                        output.accept(mods.eln.passives.PassivesRegistries.ITEMS_MAP.get(mods.eln.passives.PassiveDeviceType.POWER_SOCKET).get());

                        // Switching, protection & power semiconductors
                        output.accept(SWITCH_ITEM.get());
                        output.accept(mods.eln.passives.PassivesRegistries.ITEMS_MAP.get(mods.eln.passives.PassiveDeviceType.HV_SWITCH_200V).get());
                        output.accept(mods.eln.passives.PassivesRegistries.ITEMS_MAP.get(mods.eln.passives.PassiveDeviceType.HV_SWITCH_800V).get());
                        output.accept(mods.eln.breaker.BreakerRegistries.ELECTRICAL_BREAKER_ITEM.get());
                        output.accept(mods.eln.fuse.FuseRegistries.ELECTRICAL_FUSE_HOLDER_ITEM.get());
                        output.accept(mods.eln.fuse.FuseRegistries.ELECTRICAL_FUSE_10A_50V.get());
                        output.accept(mods.eln.fuse.FuseRegistries.ELECTRICAL_FUSE_20A_50V.get());
                        output.accept(mods.eln.fuse.FuseRegistries.ELECTRICAL_FUSE_25A_200V.get());
                        output.accept(mods.eln.fuse.FuseRegistries.ELECTRICAL_FUSE_40A_800V.get());
                        output.accept(mods.eln.fuse.FuseRegistries.BLOWN_ELECTRICAL_FUSE.get());
                        output.accept(mods.eln.relaydiode.RelayDiodeRegistries.DIODE_ITEM.get());
                        output.accept(mods.eln.relaydiode.RelayDiodeRegistries.DIODE_25A_ITEM.get());
                        output.accept(mods.eln.relaydiode.RelayDiodeRegistries.ELECTRICAL_RELAY_ITEM.get());
                        output.accept(mods.eln.passives.PassivesRegistries.ITEMS_MAP.get(mods.eln.passives.PassiveDeviceType.RELAY_MV).get());
                        output.accept(mods.eln.passives.PassivesRegistries.ITEMS_MAP.get(mods.eln.passives.PassiveDeviceType.RELAY_HV).get());
                        output.accept(mods.eln.passives.PassivesRegistries.ITEMS_MAP.get(mods.eln.passives.PassiveDeviceType.RELAY_VHV).get());

                        // Conversion, storage & cooling
                        output.accept(mods.eln.transformer.TransformerRegistries.VOLTAGE_TRANSFORMER_ITEM.get());
                        output.accept(mods.eln.capacitor.CapacitorRegistries.POWER_CAPACITOR_ITEM.get());
                        output.accept(mods.eln.storagebattery.StorageBatteryRegistries.STORAGE_BATTERY_LV_ITEM.get());
                        output.accept(mods.eln.storagebattery.StorageBatteryRegistries.STORAGE_BATTERY_MV_ITEM.get());
                        output.accept(mods.eln.battery.BatteryRegistries.BATTERY_CHARGER_ITEM.get());
                        output.accept(mods.eln.battery.BatteryRegistries.PORTABLE_BATTERY_ITEM.get());
                        output.accept(mods.eln.integration.IntegrationRegistries.FE_CONVERTER_ITEM.get());
                        output.accept(mods.eln.cooling.CoolingRegistries.PASSIVE_THERMAL_DISSIPATOR_ITEM.get());
                        output.accept(mods.eln.cooling.CoolingRegistries.ACTIVE_THERMAL_DISSIPATOR_ITEM.get());

                        // Generators, solar, thermal & fluids
                        output.accept(FUEL_GENERATOR_50V_ITEM.get());
                        output.accept(FUEL_GENERATOR_200V_ITEM.get());
                        output.accept(DC_GENERATOR_ITEM.get());
                        output.accept(mods.eln.solar.SolarRegistries.SOLAR_PANEL_SMALL_ITEM.get());
                        output.accept(mods.eln.solar.SolarRegistries.SOLAR_PANEL_SMALL_ROTATING_ITEM.get());
                        output.accept(mods.eln.solar.SolarRegistries.SOLAR_PANEL_2X3_ITEM.get());
                        output.accept(mods.eln.solar.SolarRegistries.SOLAR_PANEL_2X3_ROTATING_ITEM.get());
                        output.accept(mods.eln.thermal.ThermalRegistries.THERMAL_CABLE_ITEM.get());
                        output.accept(mods.eln.thermal.ThermalRegistries.HEAT_FURNACE_ITEM.get());
                        output.accept(mods.eln.thermal.ThermalRegistries.COMBUSTION_CHAMBER_ITEM.get());
                        output.accept(mods.eln.thermal.ThermalRegistries.HEAT_TURBINE_50V_ITEM.get());
                        output.accept(mods.eln.thermal.ThermalRegistries.HEAT_TURBINE_200V_ITEM.get());
                        output.accept(mods.eln.thermal.ThermalRegistries.THERMAL_HEAT_EXCHANGER_ITEM.get());
                        output.accept(mods.eln.fluid.FluidRegistries.FLUID_TANK_ITEM.get());
                        output.accept(mods.eln.fluid.FluidRegistries.FLUID_PIPE_ITEM.get());
                        output.accept(mods.eln.fluid.FluidRegistries.HOT_WATER_BUCKET.get());
                        output.accept(mods.eln.fluid.FluidRegistries.COLD_WATER_BUCKET.get());
                        output.accept(mods.eln.fluid.FluidRegistries.GASOLINE_BUCKET.get());
                        output.accept(mods.eln.fluid.FluidRegistries.DIESEL_BUCKET.get());
                        output.accept(mods.eln.fluid.FluidRegistries.STEAM_BUCKET.get());

                        // Overhead grid poles & HV grid equipment
                        for (mods.eln.gridnode.GridPoleVariant variant : mods.eln.gridnode.GridPoleVariant.values()) {
                            var item = mods.eln.gridnode.GridRegistries.POLE_ITEMS.get(variant);
                            if (item != null) {
                                output.accept(item.get());
                            }
                        }
                        output.accept(mods.eln.largemachines.LargeMachinesRegistries.GRID_SWITCH_ITEM.get());
                        output.accept(mods.eln.largemachines.LargeMachinesRegistries.GRID_TRANSFORMER_ITEM.get());

                        // Mechanical transmission & large turbines/motors
                        output.accept(mods.eln.mechanical.MechanicalRegistries.SIMPLE_SHAFT_ITEM.get());
                        output.accept(mods.eln.mechanical.MechanicalRegistries.CRANKABLE_SHAFT_ITEM.get());
                        output.accept(mods.eln.mechanical.MechanicalRegistries.CLUTCH_ITEM.get());
                        output.accept(mods.eln.mechanical.MechanicalRegistries.MECHANICAL_GENERATOR_ITEM.get());
                        output.accept(mods.eln.mechanical.MechanicalRegistries.WIND_TURBINE_ITEM.get());
                        output.accept(mods.eln.mechanical.MechanicalRegistries.WATER_TURBINE_ITEM.get());
                        output.accept(mods.eln.mechanical.MechanicalRegistries.JOINT_HUB_ITEM.get());
                        output.accept(mods.eln.mechanical.MechanicalRegistries.VERTICAL_HUB_ITEM.get());
                        output.accept(mods.eln.mechanical.MechanicalRegistries.FLYWHEEL_ITEM.get());
                        output.accept(mods.eln.mechanical.MechanicalRegistries.ELECTRICAL_MOTOR_ITEM.get());
                        output.accept(mods.eln.mechanical.MechanicalRegistries.TACHOMETER_ITEM.get());
                        output.accept(mods.eln.mechanical.MechanicalRegistries.ROLLING_SHAFT_MACHINE_ITEM.get());
                        output.accept(mods.eln.largemachines.LargeMachinesRegistries.LARGE_WIND_TURBINE_ITEM.get());
                        output.accept(mods.eln.largemachines.LargeMachinesRegistries.LARGE_SHAFT_MOTOR_ITEM.get());
                        mods.eln.largemachines.LargeMachinesRegistries.TURBINE_ITEMS.values().forEach(i -> output.accept(i.get()));
                    })
                    .build()
    );

    public static final RegistryObject<CreativeModeTab> SIGNAL_TAB = CREATIVE_MODE_TABS.register(
            "signal",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.eln.signal"))
                    .icon(() -> new ItemStack(mods.eln.relaydiode.RelayDiodeRegistries.ELECTRICAL_RELAY_SIGNAL_ITEM.get()))
                    .displayItems((parameters, output) -> {
                        // Signal sources, gates & redstone IO
                        output.accept(mods.eln.logic.LogicRegistries.SIGNAL_TRIMMER_ITEM.get());
                        mods.eln.logic.LogicRegistries.GATE_ITEMS.values().forEach(item -> output.accept(item.get()));
                        mods.eln.analog.AnalogRegistries.ITEMS_MAP.values().forEach(item -> output.accept(item.get()));
                        output.accept(mods.eln.redstoneio.RedstoneIoRegistries.ELECTRICAL_REDSTONE_INPUT_ITEM.get());
                        output.accept(mods.eln.redstoneio.RedstoneIoRegistries.ELECTRICAL_REDSTONE_OUTPUT_ITEM.get());
                        output.accept(mods.eln.relaydiode.RelayDiodeRegistries.DIODE_SIGNAL_ITEM.get());
                        output.accept(mods.eln.relaydiode.RelayDiodeRegistries.ELECTRICAL_RELAY_SIGNAL_ITEM.get());

                        // Sensors
                        for (mods.eln.sensors.SensorVariant variant : mods.eln.sensors.SensorVariant.values()) {
                            var item = mods.eln.sensors.SensorRegistries.SENSOR_ITEMS.get(variant);
                            if (item != null) {
                                output.accept(item.get());
                            }
                        }

                        // Passives, current relay & creative sources
                        output.accept(mods.eln.passives.PassivesRegistries.ITEMS_MAP.get(mods.eln.passives.PassiveDeviceType.POWER_RESISTOR).get());
                        output.accept(mods.eln.passives.PassivesRegistries.ITEMS_MAP.get(mods.eln.passives.PassiveDeviceType.RHEOSTAT).get());
                        output.accept(mods.eln.passives.PassivesRegistries.ITEMS_MAP.get(mods.eln.passives.PassiveDeviceType.THERMISTOR).get());
                        output.accept(mods.eln.passives.PassivesRegistries.ITEMS_MAP.get(mods.eln.passives.PassiveDeviceType.SIGNAL_INDUCTOR).get());
                        output.accept(mods.eln.passives.PassivesRegistries.ITEMS_MAP.get(mods.eln.passives.PassiveDeviceType.POWER_INDUCTOR).get());
                        output.accept(mods.eln.passives.PassivesRegistries.ITEMS_MAP.get(mods.eln.passives.PassiveDeviceType.CURRENT_RELAY).get());
                        output.accept(mods.eln.passives.PassivesRegistries.ITEMS_MAP.get(mods.eln.passives.PassiveDeviceType.CREATIVE_VOLTAGE_SOURCE).get());
                        output.accept(mods.eln.passives.PassivesRegistries.ITEMS_MAP.get(mods.eln.passives.PassiveDeviceType.CREATIVE_CURRENT_SOURCE).get());

                        // MQTT telemetry
                        output.accept(mods.eln.mqtt.MqttRegistries.MQTT_ENERGY_METER_ITEM.get());
                        output.accept(mods.eln.mqtt.MqttRegistries.MQTT_SIGNAL_CONTROLLER_ITEM.get());

                        // Meters & indication (#29a)
                        mods.eln.meters.MetersRegistries.ITEMS_MAP.values().forEach(i -> output.accept(i.get()));

                        // Wireless communication (#29c)
                        mods.eln.wireless.WirelessRegistries.ITEMS_MAP.values().forEach(i -> output.accept(i.get()));
                    })
                    .build()
    );

    public static final RegistryObject<CreativeModeTab> MACHINES_TAB = CREATIVE_MODE_TABS.register(
            "machines",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.eln.machines"))
                    .icon(() -> new ItemStack(mods.eln.furnace.FurnaceRegistries.ELECTRICAL_FURNACE_ITEM.get()))
                    .displayItems((parameters, output) -> {
                        // Furnace & upgrades
                        output.accept(mods.eln.furnace.FurnaceRegistries.ELECTRICAL_FURNACE_ITEM.get());
                        for (mods.eln.furnace.HeatingElementSpec spec : mods.eln.furnace.HeatingElementSpec.values()) {
                            RegistryObject<Item> item = mods.eln.furnace.FurnaceRegistries.HEATING_ELEMENTS.get(spec);
                            if (item != null) {
                                output.accept(item.get());
                            }
                        }
                        output.accept(mods.eln.furnace.FurnaceRegistries.THERMAL_INSULATION_ITEM.get());
                        output.accept(mods.eln.furnace.FurnaceRegistries.REGULATOR_ON_OFF_1_ITEM.get());
                        output.accept(mods.eln.furnace.FurnaceRegistries.REGULATOR_ON_OFF_10_ITEM.get());
                        output.accept(mods.eln.furnace.FurnaceRegistries.REGULATOR_ANALOG_ITEM.get());

                        // Processing machines
                        for (mods.eln.machines.MachineVariant variant : mods.eln.machines.MachineVariant.values()) {
                            RegistryObject<Item> item = mods.eln.machines.MachineRegistries.MACHINE_ITEMS.get(variant);
                            if (item != null) {
                                output.accept(item.get());
                            }
                        }
                        output.accept(mods.eln.machines.MachineRegistries.MACHINE_BOOSTER.get());

                        // Advanced 200V / 800V devices
                        output.accept(mods.eln.advanced.AdvancedRegistries.ARC_FURNACE_ITEM.get());
                        output.accept(mods.eln.advanced.AdvancedRegistries.FABRICATOR_ITEM.get());
                        output.accept(mods.eln.advanced.AdvancedRegistries.AUTO_MINER_ITEM.get());
                        output.accept(mods.eln.advanced.AdvancedRegistries.EGG_INCUBATOR_ITEM.get());
                        output.accept(mods.eln.advanced.AdvancedRegistries.TREE_RESIN_COLLECTOR_ITEM.get());
                        output.accept(mods.eln.advanced.AdvancedRegistries.TURRET_ITEM.get());
                        output.accept(mods.eln.advanced.AdvancedRegistries.TELEPORTER_ITEM.get());

                        // Lighting & festive
                        output.accept(LAMP_ITEM.get());
                        output.accept(mods.eln.lighting.LightingRegistries.LAMP_SUPPLY_ITEM.get());
                        mods.eln.lighting.LightingRegistries.SOCKET_ITEMS.values().forEach(item -> output.accept(item.get()));
                        mods.eln.lighting.LightingRegistries.BULB_ITEMS.values().forEach(item -> output.accept(item.get()));
                        mods.eln.advanced.AdvancedRegistries.LIGHT_ITEMS.values().forEach(i -> output.accept(i.get()));

                        // Electric railroad
                        output.accept(mods.eln.railroad.RailroadRegistries.UNDER_TRACK_POWER_ITEM.get());
                        output.accept(mods.eln.railroad.RailroadRegistries.OVERHEAD_LINES_ITEM.get());
                        output.accept(mods.eln.railroad.RailroadRegistries.ELECTRIC_MINECART_ITEM.get());
                    })
                    .build()
    );

    public static final RegistryObject<CreativeModeTab> RESOURCES_TAB = CREATIVE_MODE_TABS.register(
            "resources",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.eln.resources"))
                    .icon(() -> new ItemStack(MULTIMETER.get()))
                    .displayItems((parameters, output) -> {
                        // Tools & handbook
                        output.accept(mods.eln.wiki.WikiRegistries.ELN_WIKI_BOOK.get());
                        output.accept(MULTIMETER.get());
                        output.accept(mods.eln.items.ItemsRegistries.WIRE_CUTTERS.get());
                        output.accept(mods.eln.items.ItemsRegistries.SETTINGS_COPIER.get());
                        output.accept(mods.eln.items.ItemsRegistries.ORE_SCANNER.get());
                        output.accept(mods.eln.items.ItemsRegistries.ELECTRIC_DRILL.get());
                        output.accept(mods.eln.items.ItemsRegistries.ELECTRIC_WRENCH.get());
                        output.accept(mods.eln.items.ItemsRegistries.ELECTRIC_CHAINSAW.get());
                        output.accept(mods.eln.solar.SolarRegistries.SOLAR_TRACKER_ITEM.get());
                        output.accept(mods.eln.entity.EntityRegistries.REPLICATOR_SPAWN_EGG.get());

                        // Ores, ingots, dusts & plates
                        output.accept(mods.eln.ore.OreRegistries.LEAD_ORE_ITEM.get());
                        output.accept(mods.eln.ore.OreRegistries.DEEPSLATE_LEAD_ORE_ITEM.get());
                        output.accept(mods.eln.ore.OreRegistries.TUNGSTEN_ORE_ITEM.get());
                        output.accept(mods.eln.ore.OreRegistries.DEEPSLATE_TUNGSTEN_ORE_ITEM.get());
                        output.accept(mods.eln.ore.OreRegistries.CINNABAR_ORE_ITEM.get());
                        output.accept(mods.eln.ore.OreRegistries.DEEPSLATE_CINNABAR_ORE_ITEM.get());
                        output.accept(mods.eln.ore.OreRegistries.RAW_LEAD.get());
                        output.accept(mods.eln.ore.OreRegistries.RAW_TUNGSTEN.get());
                        output.accept(mods.eln.ore.OreRegistries.LEAD_INGOT.get());
                        output.accept(mods.eln.ore.OreRegistries.TUNGSTEN_INGOT.get());
                        output.accept(mods.eln.ore.OreRegistries.LEAD_DUST.get());
                        output.accept(mods.eln.ore.OreRegistries.TUNGSTEN_DUST.get());
                        output.accept(mods.eln.ore.OreRegistries.CINNABAR_DUST.get());
                        output.accept(mods.eln.ore.OreRegistries.LEAD_PLATE.get());
                        output.accept(mods.eln.ore.OreRegistries.TUNGSTEN_PLATE.get());
                        output.accept(mods.eln.ore.OreRegistries.MERCURY.get());

                        // Intermediate materials
                        output.accept(mods.eln.capacitor.CapacitorRegistries.DIELECTRIC_ITEM.get());
                        output.accept(mods.eln.advanced.AdvancedRegistries.ARC_CLAY_BLOCK_ITEM.get());
                        output.accept(mods.eln.advanced.AdvancedRegistries.ARC_METAL_BLOCK_ITEM.get());
                        output.accept(mods.eln.advanced.AdvancedRegistries.ARC_CLAY_INGOT.get());
                        output.accept(mods.eln.advanced.AdvancedRegistries.ARC_METAL_INGOT.get());
                        output.accept(mods.eln.advanced.AdvancedRegistries.TREE_RESIN.get());
                    })
                    .build()
    );

    private ModRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);
        SOUND_EVENTS.register(modEventBus);
        MENUS.register(modEventBus);
    }
}
