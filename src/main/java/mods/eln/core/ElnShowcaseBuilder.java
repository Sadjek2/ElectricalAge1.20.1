package mods.eln.core;

import mods.eln.advanced.AdvancedRegistries;
import mods.eln.battery.BatteryRegistries;
import mods.eln.blocks.SwitchBlock;
import mods.eln.breaker.BreakerRegistries;
import mods.eln.cable.CableRegistries;
import mods.eln.capacitor.CapacitorRegistries;
import mods.eln.cooling.CoolingRegistries;
import mods.eln.fluid.FluidRegistries;
import mods.eln.furnace.FurnaceRegistries;
import mods.eln.fuse.FuseRegistries;
import mods.eln.gridnode.GridPoleVariant;
import mods.eln.gridnode.GridRegistries;
import mods.eln.integration.IntegrationRegistries;
import mods.eln.largemachines.LargeMachinesRegistries;
import mods.eln.lighting.LampSocketVariant;
import mods.eln.lighting.LightingRegistries;
import mods.eln.logic.LogicGateType;
import mods.eln.logic.LogicRegistries;
import mods.eln.machines.MachineRegistries;
import mods.eln.machines.MachineVariant;
import mods.eln.mechanical.MechanicalRegistries;
import mods.eln.mqtt.MqttRegistries;
import mods.eln.passives.PassiveDeviceType;
import mods.eln.passives.PassivesRegistries;
import mods.eln.railroad.RailroadRegistries;
import mods.eln.redstoneio.RedstoneIoRegistries;
import mods.eln.relaydiode.RelayDiodeRegistries;
import mods.eln.sensors.SensorRegistries;
import mods.eln.sensors.SensorVariant;
import mods.eln.solar.SolarRegistries;
import mods.eln.storagebattery.StorageBatteryRegistries;
import mods.eln.thermal.ThermalRegistries;
import mods.eln.transformer.TransformerRegistries;
import mods.eln.wiki.WikiRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Builds an interactive 7-station ElectricalAge presentation park in-world via {@code /eln showcase}.
 */
public final class ElnShowcaseBuilder {
    private static final int PARK_WIDTH = 44;
    private static final int PARK_DEPTH = 28;
    private static final int CLEAR_HEIGHT = 10;

    private ElnShowcaseBuilder() {
    }

    /**
     * Builds the exhibition park starting at {@code origin} (south-west corner at floor level {@code y - 1}).
     */
    public static void buildShowcase(ServerLevel level, BlockPos origin, ServerPlayer caller) {
        buildBasePlatform(level, origin);

        buildStand1BasicCircuit(level, origin.offset(2, 0, 2));
        buildStand2ThermalAndFluid(level, origin.offset(13, 0, 2));
        buildStand3SolarAndStorage(level, origin.offset(24, 0, 2));
        buildStand4MechanicsAndMachines(level, origin.offset(34, 0, 2));

        buildStand5HighVoltageGrid(level, origin.offset(2, 0, 15));
        buildStand6LogicAndSensors(level, origin.offset(16, 0, 15));
        buildStand7LightingRailroadAndIntegrations(level, origin.offset(30, 0, 15));

        if (caller != null) {
            givePresenterKit(caller);
        }
    }

    private static void buildBasePlatform(ServerLevel level, BlockPos origin) {
        for (int dx = 0; dx < PARK_WIDTH; dx++) {
            for (int dz = 0; dz < PARK_DEPTH; dz++) {
                BlockPos floorPos = origin.offset(dx, -1, dz);
                boolean border = dx == 0 || dz == 0 || dx == PARK_WIDTH - 1 || dz == PARK_DEPTH - 1;
                boolean walkway = dz == 12 || dz == 13;
                boolean lightSpot = (dx % 8 == 4) && (dz == 12 || dz == 2 || dz == 25);

                Block floorBlock;
                if (lightSpot) {
                    floorBlock = Blocks.SEA_LANTERN;
                } else if (border) {
                    floorBlock = Blocks.WAXED_COPPER_BLOCK;
                } else if (walkway) {
                    floorBlock = Blocks.DEEPSLATE_TILES;
                } else {
                    floorBlock = Blocks.SMOOTH_STONE;
                }
                level.setBlock(floorPos, floorBlock.defaultBlockState(), 3);

                for (int dy = 0; dy <= CLEAR_HEIGHT; dy++) {
                    level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
    }

    private static void buildStand1BasicCircuit(ServerLevel level, BlockPos base) {
        placePad(level, base, 9, 8, Blocks.POLISHED_ANDESITE);
        placeSign(level, base.offset(0, 0, 0),
                "1. Базовая цепь", "Закон Ома (50В)", "Генератор -> Кабель", "Рубильник -> Лампа");

        place(level, base.offset(1, 0, 3), ModRegistries.DC_GENERATOR_BLOCK.get().defaultBlockState());
        placeCableLine(level, base.offset(2, 0, 3), Direction.EAST, 2);
        BlockState sw = withProp(ModRegistries.SWITCH_BLOCK.get().defaultBlockState(), SwitchBlock.CLOSED, true);
        place(level, base.offset(4, 0, 3), sw);
        placeCableLine(level, base.offset(5, 0, 3), Direction.EAST, 1);
        place(level, base.offset(6, 0, 3), BreakerRegistries.ELECTRICAL_BREAKER_BLOCK.get().defaultBlockState(), Direction.EAST);
        place(level, base.offset(7, 0, 3), ModRegistries.LAMP_BLOCK.get().defaultBlockState());

        place(level, base.offset(2, 0, 5), ModRegistries.FUEL_GENERATOR_50V_BLOCK.get().defaultBlockState(), Direction.SOUTH);
        place(level, base.offset(4, 0, 5), PassivesRegistries.BLOCKS_MAP.get(PassiveDeviceType.POWER_RESISTOR).get().defaultBlockState());
        place(level, base.offset(6, 0, 5), PassivesRegistries.BLOCKS_MAP.get(PassiveDeviceType.RHEOSTAT).get().defaultBlockState());
    }

    private static void buildStand2ThermalAndFluid(ServerLevel level, BlockPos base) {
        placePad(level, base, 9, 8, Blocks.POLISHED_GRANITE);
        placeSign(level, base.offset(0, 0, 0),
                "2. Тепло и Жидкости", "Печь -> Турбина", "Теплообменник", "Трубы и Резервуар");

        place(level, base.offset(1, 0, 3), ThermalRegistries.HEAT_FURNACE_BLOCK.get().defaultBlockState(), Direction.EAST);
        place(level, base.offset(2, 0, 3), ThermalRegistries.THERMAL_CABLE_BLOCK.get().defaultBlockState());
        place(level, base.offset(3, 0, 3), ThermalRegistries.HEAT_TURBINE_50V_BLOCK.get().defaultBlockState(), Direction.EAST);
        place(level, base.offset(4, 0, 3), ThermalRegistries.THERMAL_CABLE_BLOCK.get().defaultBlockState());
        place(level, base.offset(5, 0, 3), ThermalRegistries.THERMAL_HEAT_EXCHANGER_BLOCK.get().defaultBlockState(), Direction.WEST);
        place(level, base.offset(6, 0, 3), FluidRegistries.FLUID_PIPE_BLOCK.get().defaultBlockState());
        place(level, base.offset(7, 0, 3), FluidRegistries.FLUID_TANK_BLOCK.get().defaultBlockState());

        place(level, base.offset(3, 0, 5), CoolingRegistries.PASSIVE_THERMAL_DISSIPATOR_BLOCK.get().defaultBlockState());
        place(level, base.offset(5, 0, 5), CoolingRegistries.ACTIVE_THERMAL_DISSIPATOR_BLOCK.get().defaultBlockState());
    }

    private static void buildStand3SolarAndStorage(ServerLevel level, BlockPos base) {
        placePad(level, base, 8, 8, Blocks.POLISHED_DIORITE);
        placeSign(level, base.offset(0, 0, 0),
                "3. Солнце и АКБ", "Панели и Зарядка", "Конденсатор", "Предохранитель/Диод");

        place(level, base.offset(1, 0, 2), SolarRegistries.SOLAR_PANEL_SMALL_BLOCK.get().defaultBlockState());
        place(level, base.offset(3, 0, 2), SolarRegistries.SOLAR_PANEL_SMALL_ROTATING_BLOCK.get().defaultBlockState());
        place(level, base.offset(5, 0, 2), SolarRegistries.SOLAR_PANEL_2X3_BLOCK.get().defaultBlockState());

        place(level, base.offset(1, 0, 5), BatteryRegistries.BATTERY_CHARGER_BLOCK.get().defaultBlockState(), Direction.SOUTH);
        place(level, base.offset(2, 0, 5), StorageBatteryRegistries.STORAGE_BATTERY_LV_BLOCK.get().defaultBlockState(), Direction.SOUTH);
        place(level, base.offset(3, 0, 5), CapacitorRegistries.POWER_CAPACITOR_BLOCK.get().defaultBlockState(), Direction.SOUTH);
        place(level, base.offset(5, 0, 5), FuseRegistries.ELECTRICAL_FUSE_HOLDER_BLOCK.get().defaultBlockState(), Direction.SOUTH);
        place(level, base.offset(6, 0, 5), RelayDiodeRegistries.DIODE_BLOCK.get().defaultBlockState(), Direction.EAST);
    }

    private static void buildStand4MechanicsAndMachines(ServerLevel level, BlockPos base) {
        placePad(level, base, 8, 8, Blocks.POLISHED_DEEPSLATE);
        placeSign(level, base.offset(0, 0, 0),
                "4. Механика и Станки", "Сеть валов + Маховик", "Динамо и Тахометр", "Станки 50В / Печь");

        place(level, base.offset(1, 0, 2), MechanicalRegistries.CRANKABLE_SHAFT_BLOCK.get().defaultBlockState(), Direction.EAST);
        place(level, base.offset(2, 0, 2), MechanicalRegistries.SIMPLE_SHAFT_BLOCK.get().defaultBlockState(), Direction.EAST);
        place(level, base.offset(3, 0, 2), MechanicalRegistries.FLYWHEEL_BLOCK.get().defaultBlockState(), Direction.EAST);
        place(level, base.offset(4, 0, 2), MechanicalRegistries.TACHOMETER_BLOCK.get().defaultBlockState(), Direction.EAST);
        place(level, base.offset(5, 0, 2), MechanicalRegistries.MECHANICAL_GENERATOR_BLOCK.get().defaultBlockState(), Direction.EAST);
        place(level, base.offset(6, 0, 2), MechanicalRegistries.ROLLING_SHAFT_MACHINE_BLOCK.get().defaultBlockState(), Direction.SOUTH);

        place(level, base.offset(1, 0, 5), FurnaceRegistries.ELECTRICAL_FURNACE_BLOCK.get().defaultBlockState(), Direction.SOUTH);
        place(level, base.offset(3, 0, 5), MachineRegistries.MACHINE_BLOCKS.get(MachineVariant.MACERATOR_50V).get().defaultBlockState(), Direction.SOUTH);
        place(level, base.offset(5, 0, 5), MachineRegistries.MACHINE_BLOCKS.get(MachineVariant.COMPRESSOR_50V).get().defaultBlockState(), Direction.SOUTH);
        place(level, base.offset(6, 0, 5), MachineRegistries.MACHINE_BLOCKS.get(MachineVariant.PLATE_MACHINE_50V).get().defaultBlockState(), Direction.SOUTH);
    }

    private static void buildStand5HighVoltageGrid(ServerLevel level, BlockPos base) {
        placePad(level, base, 12, 10, Blocks.POLISHED_BASALT);
        placeSign(level, base.offset(0, 0, 0),
                "5. ЛЭП и 200-800В", "Трансформатор", "Опоры ЛЭП 40/96м", "Дуговая печь/Турбина");

        place(level, base.offset(1, 0, 3), ModRegistries.FUEL_GENERATOR_200V_BLOCK.get().defaultBlockState(), Direction.EAST);
        place(level, base.offset(2, 0, 3), CableRegistries.HV_CABLE_200V_BLOCK.get().defaultBlockState());
        place(level, base.offset(3, 0, 3), TransformerRegistries.VOLTAGE_TRANSFORMER_BLOCK.get().defaultBlockState(), Direction.EAST);
        place(level, base.offset(4, 0, 3), CableRegistries.HV_CABLE_800V_BLOCK.get().defaultBlockState());

        place(level, base.offset(2, 0, 6), GridRegistries.POLE_BLOCKS.get(GridPoleVariant.UTILITY_POLE).get().defaultBlockState());
        place(level, base.offset(6, 0, 6), GridRegistries.POLE_BLOCKS.get(GridPoleVariant.UTILITY_POLE_TRANSFORMER).get().defaultBlockState());
        place(level, base.offset(10, 0, 6), GridRegistries.POLE_BLOCKS.get(GridPoleVariant.TRANSMISSION_TOWER).get().defaultBlockState());

        place(level, base.offset(6, 0, 3), LargeMachinesRegistries.GRID_SWITCH_BLOCK.get().defaultBlockState());
        place(level, base.offset(8, 0, 3), LargeMachinesRegistries.GRID_TRANSFORMER_BLOCK.get().defaultBlockState());
        place(level, base.offset(10, 0, 3), AdvancedRegistries.ARC_FURNACE_BLOCK.get().defaultBlockState(), Direction.SOUTH);
    }

    private static void buildStand6LogicAndSensors(ServerLevel level, BlockPos base) {
        placePad(level, base, 12, 10, Blocks.QUARTZ_BLOCK);
        placeSign(level, base.offset(0, 0, 0),
                "6. Логика 0-5В", "Задатчик и Датчики", "Логические вентили", "Реле и Redstone I/O");

        place(level, base.offset(1, 0, 3), LogicRegistries.SIGNAL_TRIMMER_BLOCK.get().defaultBlockState(), Direction.DOWN);
        place(level, base.offset(2, 0, 3), SensorRegistries.SENSOR_BLOCKS.get(SensorVariant.DAYLIGHT_SENSOR).get().defaultBlockState(), Direction.DOWN);
        place(level, base.offset(3, 0, 3), SensorRegistries.SENSOR_BLOCKS.get(SensorVariant.VOLTAGE_SENSOR).get().defaultBlockState(), Direction.DOWN);

        place(level, base.offset(5, 0, 3), LogicRegistries.GATE_BLOCKS.get(LogicGateType.AND_GATE).get().defaultBlockState(), Direction.DOWN);
        place(level, base.offset(6, 0, 3), LogicRegistries.GATE_BLOCKS.get(LogicGateType.NOT_GATE).get().defaultBlockState(), Direction.DOWN);
        place(level, base.offset(7, 0, 3), LogicRegistries.GATE_BLOCKS.get(LogicGateType.OSCILLATOR).get().defaultBlockState(), Direction.DOWN);

        place(level, base.offset(5, 0, 6), RelayDiodeRegistries.ELECTRICAL_RELAY_SIGNAL_BLOCK.get().defaultBlockState(), Direction.EAST);
        place(level, base.offset(7, 0, 6), RedstoneIoRegistries.ELECTRICAL_REDSTONE_OUTPUT_BLOCK.get().defaultBlockState(), Direction.EAST);
        place(level, base.offset(8, 0, 6), Blocks.REDSTONE_LAMP.defaultBlockState());
    }

    private static void buildStand7LightingRailroadAndIntegrations(ServerLevel level, BlockPos base) {
        placePad(level, base, 12, 10, Blocks.CHISELED_STONE_BRICKS);
        placeSign(level, base.offset(0, 0, 0),
                "7. Свет, Ж/Д и Сеть", "LampSupply + Лампы", "Электро-рельсы", "FE Конвертер и MQTT");

        place(level, base.offset(1, 0, 2), LightingRegistries.LAMP_SUPPLY_BLOCK.get().defaultBlockState(), Direction.SOUTH);
        place(level, base.offset(3, 0, 2), LightingRegistries.SOCKET_BLOCKS.get(LampSocketVariant.STREET_LIGHT).get().defaultBlockState(), Direction.DOWN);
        place(level, base.offset(4, 0, 2), LightingRegistries.SOCKET_BLOCKS.get(LampSocketVariant.FLUORESCENT).get().defaultBlockState(), Direction.DOWN);

        place(level, base.offset(7, 0, 2), IntegrationRegistries.FE_CONVERTER_BLOCK.get().defaultBlockState(), Direction.SOUTH);
        place(level, base.offset(9, 0, 2), MqttRegistries.MQTT_ENERGY_METER_BLOCK.get().defaultBlockState(), Direction.SOUTH);
        place(level, base.offset(10, 0, 2), MqttRegistries.MQTT_SIGNAL_CONTROLLER_BLOCK.get().defaultBlockState(), Direction.SOUTH);

        for (int x = 1; x <= 6; x++) {
            place(level, base.offset(x, 0, 6), RailroadRegistries.UNDER_TRACK_POWER_BLOCK.get().defaultBlockState());
            place(level, base.offset(x, 1, 6), Blocks.RAIL.defaultBlockState());
            place(level, base.offset(x, 3, 6), RailroadRegistries.OVERHEAD_LINES_BLOCK.get().defaultBlockState());
        }
    }

    private static void placePad(ServerLevel level, BlockPos base, int width, int depth, Block material) {
        for (int dx = 0; dx < width; dx++) {
            for (int dz = 0; dz < depth; dz++) {
                level.setBlock(base.offset(dx, -1, dz), material.defaultBlockState(), 3);
            }
        }
    }

    private static void placeCableLine(ServerLevel level, BlockPos start, Direction dir, int count) {
        BlockState cableState = ModRegistries.COPPER_CABLE_BLOCK.get().defaultBlockState();
        for (int i = 0; i < count; i++) {
            place(level, start.relative(dir, i), cableState);
        }
    }

    private static void place(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, 3);
    }

    private static void place(ServerLevel level, BlockPos pos, BlockState state, Direction dir) {
        BlockState adjusted = withFacing(state, dir);
        level.setBlock(pos, adjusted, 3);
    }

    private static BlockState withFacing(BlockState state, Direction dir) {
        if (state.hasProperty(BlockStateProperties.FACING)) {
            return state.setValue(BlockStateProperties.FACING, dir);
        }
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && dir.getAxis().isHorizontal()) {
            return state.setValue(BlockStateProperties.HORIZONTAL_FACING, dir);
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState withProp(BlockState state, Property<T> prop, T value) {
        return state.hasProperty(prop) ? state.setValue(prop, value) : state;
    }

    private static void placeSign(ServerLevel level, BlockPos pos, String l1, String l2, String l3, String l4) {
        BlockState signState = Blocks.OAK_SIGN.defaultBlockState()
                .setValue(StandingSignBlock.ROTATION, 8);
        level.setBlock(pos, signState, 3);
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof SignBlockEntity sign) {
            SignText text = sign.getFrontText()
                    .setMessage(0, Component.literal(l1))
                    .setMessage(1, Component.literal(l2))
                    .setMessage(2, Component.literal(l3))
                    .setMessage(3, Component.literal(l4));
            sign.setText(text, true);
            sign.setChanged();
        }
    }

    private static void givePresenterKit(ServerPlayer player) {
        player.getInventory().add(new ItemStack(ModRegistries.MULTIMETER.get()));
        player.getInventory().add(new ItemStack(WikiRegistries.ELN_WIKI_BOOK.get()));
        player.getInventory().add(new ItemStack(BatteryRegistries.PORTABLE_BATTERY_ITEM.get()));
        player.getInventory().add(new ItemStack(CableRegistries.HV_CABLE_800V_ITEM.get(), 16));
    }
}
