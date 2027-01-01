package mods.eln.client.ponder;

import mods.eln.advanced.AdvancedRegistries;
import mods.eln.advanced.FloodlightCore;
import mods.eln.battery.BatteryRegistries;
import mods.eln.blocks.FuelGeneratorBlock;
import mods.eln.breaker.BreakerRegistries;
import mods.eln.cable.CableRegistries;
import mods.eln.cable.SpecialCableTier;
import mods.eln.capacitor.CapacitorRegistries;
import mods.eln.cooling.CoolingRegistries;
import mods.eln.core.ModRegistries;
import mods.eln.fluid.FluidRegistries;
import mods.eln.furnace.FurnaceRegistries;
import mods.eln.fuse.FuseRegistries;
import mods.eln.integration.IntegrationRegistries;
import mods.eln.largemachines.LargeMachinesRegistries;
import mods.eln.largemachines.LargeTurbineCore;
import mods.eln.lighting.LampSocketBlock;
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
import mods.eln.sensors.SensorRegistries;
import mods.eln.sensors.SensorVariant;
import mods.eln.solar.SolarRegistries;
import mods.eln.storagebattery.StorageBatteryRegistries;
import mods.eln.transformer.TransformerRegistries;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * Interactive 3D Create Ponder scenes for key ElectricalAge subsystems.
 */
public final class ElnPonderScenes {
    private ElnPonderScenes() {
    }

    public static void thermalPowerChain(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("thermal_power_chain", "Heat Furnace, Turbine & Heat Exchanger");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos furnacePos = util.grid().at(1, 1, 3);
        BlockPos hotCablePos = util.grid().at(2, 1, 3);
        BlockPos turbinePos = util.grid().at(3, 1, 3);
        BlockPos coldCablePos = util.grid().at(4, 1, 3);
        BlockPos exchangerPos = util.grid().at(5, 1, 3);
        BlockPos pipeTopPos = util.grid().at(5, 2, 3);
        BlockPos tankTopPos = util.grid().at(5, 3, 3);
        BlockPos wirePos = util.grid().at(3, 1, 4);

        scene.idle(10);
        scene.world().showSection(util.select().position(furnacePos), Direction.DOWN);
        scene.world().showSection(util.select().position(hotCablePos), Direction.DOWN);
        scene.world().showSection(util.select().position(turbinePos), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(70)
                .text("Heat Furnace sends thermal energy from its back port through Thermal Cable to the Turbine's hot side.")
                .pointAt(util.vector().topOf(hotCablePos))
                .colored(PonderPalette.RED)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().position(wirePos), Direction.NORTH);
        scene.overlay().showText(60)
                .text("Electrical power is output from the front and back faces of the Heat Turbine.")
                .pointAt(util.vector().centerOf(wirePos))
                .colored(PonderPalette.OUTPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(70);

        scene.world().showSection(util.select().position(coldCablePos), Direction.DOWN);
        scene.world().showSection(util.select().position(exchangerPos), Direction.DOWN);
        scene.world().showSection(util.select().position(pipeTopPos), Direction.DOWN);
        scene.world().showSection(util.select().position(tankTopPos), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(80)
                .text("Connect the Thermal Heat Exchanger's back port to the Turbine's cold side to maintain О”T and generate electricity.")
                .pointAt(util.vector().topOf(exchangerPos))
                .colored(PonderPalette.BLUE)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(85);
        scene.markAsFinished();
    }

    public static void fluidClosedLoop(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("fluid_closed_loop", "Fluid Tank Auto-Output & Pipes");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos tankPos = util.grid().at(3, 1, 3);
        BlockPos pipeUpPos = util.grid().at(3, 2, 3);
        BlockPos exchangerPos = util.grid().at(3, 3, 3);
        BlockPos pipeSidePos = util.grid().at(4, 1, 3);

        scene.world().showSection(util.select().position(tankPos), Direction.DOWN);
        scene.world().showSection(util.select().position(pipeUpPos), Direction.DOWN);
        scene.world().showSection(util.select().position(exchangerPos), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showControls(util.vector().topOf(tankPos), Pointing.DOWN, 60)
                .rightClick()
                .whileSneaking();
        scene.overlay().showText(75)
                .text("Shift + Right-Click a specific face of a Fluid Tank with an empty hand to toggle Auto-Output only on that face.")
                .pointAt(util.vector().topOf(tankPos))
                .colored(PonderPalette.GREEN)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(85);

        scene.world().showSection(util.select().position(pipeSidePos), Direction.WEST);
        scene.overlay().showText(75)
                .text("Other faces without Auto-Output freely accept returning fluid (such as cooled Cold Water) without fighting the output.")
                .pointAt(util.vector().centerOf(pipeSidePos))
                .colored(PonderPalette.INPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }

    public static void fuelGeneratorGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("fuel_generator_guide", "Gasoline Fuel Generator");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos genPos = util.grid().at(3, 1, 3);
        BlockPos pipePos = util.grid().at(2, 1, 3);
        BlockPos cablePos = util.grid().at(4, 1, 3);

        scene.world().showSection(util.select().position(genPos), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showControls(util.vector().topOf(genPos), Pointing.DOWN, 60)
                .rightClick()
                .withItem(new ItemStack(FluidRegistries.GASOLINE_BUCKET.get()));
        scene.overlay().showText(70)
                .text("Refuel the Fuel Generator with Gasoline (or compatible light fuels) via buckets, GUI slot, or Fluid Pipes.")
                .pointAt(util.vector().topOf(genPos))
                .colored(PonderPalette.OUTPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().position(pipePos), Direction.EAST);
        scene.world().showSection(util.select().position(cablePos), Direction.WEST);
        scene.world().modifyBlock(genPos, s -> s.setValue(FuelGeneratorBlock.POWERED, true), false);

        scene.overlay().showText(70)
                .text("Toggle ON via GUI or Shift + Right-Click. Keep load between 50% and 110% for peak fuel efficiency.")
                .pointAt(util.vector().centerOf(cablePos))
                .colored(PonderPalette.GREEN)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(75);
        scene.markAsFinished();
    }

    public static void lightingWirelessGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("lighting_wireless_guide", "Lamp Supply & Wireless Sockets");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos supplyPos = util.grid().at(2, 1, 3);
        BlockPos socket1Pos = util.grid().at(4, 1, 2);
        BlockPos socket2Pos = util.grid().at(4, 1, 4);

        scene.world().showSection(util.select().fromTo(1, 1, 2, 4, 1, 4), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(70)
                .text("Power the Lamp Supply with 50V or 200V cables. It manages 3 wireless lighting channels.")
                .pointAt(util.vector().topOf(supplyPos))
                .colored(PonderPalette.INPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.overlay().showControls(util.vector().topOf(socket1Pos), Pointing.DOWN, 55)
                .rightClick()
                .withItem(new ItemStack(LightingRegistries.BULB_ITEMS.values().iterator().next().get()));
        scene.world().modifyBlock(socket1Pos, s -> s.setValue(LampSocketBlock.LIT, true).setValue(LampSocketBlock.LIGHT_LEVEL, 14), false);
        scene.world().modifyBlock(socket2Pos, s -> s.setValue(LampSocketBlock.LIT, true).setValue(LampSocketBlock.LIGHT_LEVEL, 14), false);

        scene.overlay().showText(80)
                .text("Insert BOTH a compatible Bulb and a Copper Cable (wire) into the Lamp Socket, then set it to Lamp Supply mode.")
                .pointAt(util.vector().topOf(socket2Pos))
                .colored(PonderPalette.GREEN)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(85);
        scene.markAsFinished();
    }

    public static void gridPoleGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("grid_pole_guide", "High-Voltage Overhead Power Lines");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos pole1Pos = util.grid().at(1, 1, 3);
        BlockPos pole2Pos = util.grid().at(5, 1, 3);
        BlockPos baseCablePos = util.grid().at(1, 1, 4);

        scene.world().showSection(util.select().position(pole1Pos), Direction.DOWN);
        scene.world().showSection(util.select().position(pole2Pos), Direction.DOWN);
        scene.world().showSection(util.select().position(baseCablePos), Direction.NORTH);
        scene.idle(15);

        scene.overlay().showText(75)
                .text("Connect ground cables to the base of Direct Utility Poles or Transformer Poles.")
                .pointAt(util.vector().centerOf(baseCablePos))
                .colored(PonderPalette.INPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.overlay().showLine(PonderPalette.FAST,
                util.vector().of(1.5, 2.8, 3.5),
                util.vector().of(5.5, 2.8, 3.5),
                75);
        scene.overlay().showText(75)
                .text("Right-click two poles in sequence with HV Cable (with line-of-sight) to string overhead power lines.")
                .pointAt(util.vector().of(3.5, 2.8, 3.5))
                .colored(PonderPalette.OUTPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }

    public static void mechanicalShaftGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("mechanical_shaft_guide", "Shafts, Clutch & Dynamo Generator");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos flywheelPos = util.grid().at(3, 1, 3);
        BlockPos genPos = util.grid().at(4, 1, 3);

        scene.world().showSection(util.select().fromTo(1, 1, 3, 5, 1, 3), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(75)
                .text("Connect Shafts, Flywheels, and Clutches in a line to transmit rotational torque up to 250 rad/s.")
                .pointAt(util.vector().topOf(flywheelPos))
                .colored(PonderPalette.MEDIUM)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.overlay().showText(75)
                .text("The Mechanical Generator converts shaft energy into 200V DC power; Clutches engage via 0вЂ“5V signal or Shift+Right-Click pin.")
                .pointAt(util.vector().topOf(genPos))
                .colored(PonderPalette.OUTPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }

    public static void logicAndSignalsGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("logic_and_signals_guide", "0вЂ“5V Analog Logic, Trimmer & Sensors");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos trimmerPos = util.grid().at(1, 1, 3);
        BlockPos sigCable1Pos = util.grid().at(2, 1, 3);
        BlockPos gatePos = util.grid().at(3, 1, 3);
        BlockPos sigCable2Pos = util.grid().at(4, 1, 3);
        BlockPos redstoneOutPos = util.grid().at(5, 1, 3);
        BlockPos redstoneInPos = util.grid().at(1, 1, 5);
        BlockPos sensorPos = util.grid().at(3, 1, 5);

        scene.world().setBlock(trimmerPos, LogicRegistries.SIGNAL_TRIMMER_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(sigCable1Pos, CableRegistries.SPECIAL_CABLE_BLOCKS.get(SpecialCableTier.SIGNAL).get().defaultBlockState(), false);
        scene.world().setBlock(gatePos, LogicRegistries.GATE_BLOCKS.get(LogicGateType.NOT_GATE).get().defaultBlockState(), false);
        scene.world().setBlock(sigCable2Pos, CableRegistries.SPECIAL_CABLE_BLOCKS.get(SpecialCableTier.SIGNAL).get().defaultBlockState(), false);
        scene.world().setBlock(redstoneOutPos, RedstoneIoRegistries.ELECTRICAL_REDSTONE_OUTPUT_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(redstoneInPos, RedstoneIoRegistries.ELECTRICAL_REDSTONE_INPUT_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(sensorPos, SensorRegistries.SENSOR_BLOCKS.get(SensorVariant.VOLTAGE_SENSOR).get().defaultBlockState(), false);

        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 1, 3, 5, 1, 3), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(75)
                .text("Signal Trimmer outputs a calibrated 0.0вЂ“5.0 V signal through Signal Cable to Logic Gates and Relays.")
                .pointAt(util.vector().topOf(trimmerPos))
                .colored(PonderPalette.INPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.overlay().showText(75)
                .text("Logic Gates treat >= 2.5 V as HIGH (5.0 V output) and < 2.5 V as LOW (0.0 V), driving Redstone Output or Relays.")
                .pointAt(util.vector().topOf(gatePos))
                .colored(PonderPalette.GREEN)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().position(redstoneInPos), Direction.DOWN);
        scene.world().showSection(util.select().position(sensorPos), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(80)
                .text("Sensors (Voltage, Current, Temperature, Light) and Redstone Input convert world/grid values into 0вЂ“5 V analog signals.")
                .pointAt(util.vector().topOf(sensorPos))
                .colored(PonderPalette.OUTPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(85);
        scene.markAsFinished();
    }

    public static void passivesAndSwitchingGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("passives_and_switching_guide", "Passives, Cable Hubs, Relays & HV Switches");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos hubPos = util.grid().at(1, 1, 3);
        BlockPos resistorPos = util.grid().at(2, 1, 3);
        BlockPos rheostatPos = util.grid().at(3, 1, 3);
        BlockPos relayPos = util.grid().at(4, 1, 3);
        BlockPos switchPos = util.grid().at(5, 1, 3);
        BlockPos socketPos = util.grid().at(1, 1, 5);

        scene.world().setBlock(hubPos, PassivesRegistries.BLOCKS_MAP.get(PassiveDeviceType.CABLE_HUB).get().defaultBlockState(), false);
        scene.world().setBlock(resistorPos, PassivesRegistries.BLOCKS_MAP.get(PassiveDeviceType.POWER_RESISTOR).get().defaultBlockState(), false);
        scene.world().setBlock(rheostatPos, PassivesRegistries.BLOCKS_MAP.get(PassiveDeviceType.RHEOSTAT).get().defaultBlockState(), false);
        scene.world().setBlock(relayPos, PassivesRegistries.BLOCKS_MAP.get(PassiveDeviceType.RELAY_HV).get().defaultBlockState(), false);
        scene.world().setBlock(switchPos, PassivesRegistries.BLOCKS_MAP.get(PassiveDeviceType.HV_SWITCH_800V).get().defaultBlockState(), false);
        scene.world().setBlock(socketPos, PassivesRegistries.BLOCKS_MAP.get(PassiveDeviceType.POWER_SOCKET).get().defaultBlockState(), false);

        scene.idle(10);
        scene.world().showSection(util.select().position(hubPos), Direction.DOWN);
        scene.world().showSection(util.select().position(socketPos), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(75)
                .text("Cable Hub splits a line into multiple isolated branches without voltage drop; Power Socket exposes a safe tap point.")
                .pointAt(util.vector().topOf(hubPos))
                .colored(PonderPalette.INPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(2, 1, 3, 3, 1, 3), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(75)
                .text("Power Resistors, Rheostats (0вЂ“5V controlled), Thermistors, and Inductors shape current and smooth transients.")
                .pointAt(util.vector().topOf(rheostatPos))
                .colored(PonderPalette.MEDIUM)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(4, 1, 3, 5, 1, 3), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(80)
                .text("Use MV/HV/VHV Relays, Current Relays, and HV Switches (200V/800V) to safely switch high-voltage loads.")
                .pointAt(util.vector().topOf(switchPos))
                .colored(PonderPalette.RED)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(85);
        scene.markAsFinished();
    }

    public static void railroadAndIntegrationGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("railroad_and_integration_guide", "Electric Railroad, FE Converter & MQTT");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos underTrackPos = util.grid().at(2, 1, 2);
        BlockPos railPos = util.grid().at(2, 2, 2);
        BlockPos overheadPos = util.grid().at(2, 3, 2);
        BlockPos feConvPos = util.grid().at(4, 1, 2);
        BlockPos mqttMeterPos = util.grid().at(2, 1, 4);
        BlockPos mqttSignalPos = util.grid().at(4, 1, 4);

        scene.world().setBlock(underTrackPos, RailroadRegistries.UNDER_TRACK_POWER_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(railPos, Blocks.RAIL.defaultBlockState(), false);
        scene.world().setBlock(overheadPos, RailroadRegistries.OVERHEAD_LINES_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(feConvPos, IntegrationRegistries.FE_CONVERTER_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(mqttMeterPos, MqttRegistries.MQTT_ENERGY_METER_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(mqttSignalPos, MqttRegistries.MQTT_SIGNAL_CONTROLLER_BLOCK.get().defaultBlockState(), false);

        scene.idle(10);
        scene.world().showSection(util.select().fromTo(2, 1, 2, 2, 3, 2), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(75)
                .text("Power Electric Minecarts (10 kJ buffer) via Under-Track Power below rails or Overhead Lines above them.")
                .pointAt(util.vector().topOf(overheadPos))
                .colored(PonderPalette.OUTPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().position(feConvPos), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(75)
                .text("FE Converter bridges ElectricalAge (200V) and Forge Energy mods bidirectionally at 2.5 FE/J (90% efficiency).")
                .pointAt(util.vector().topOf(feConvPos))
                .colored(PonderPalette.GREEN)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().position(mqttMeterPos), Direction.DOWN);
        scene.world().showSection(util.select().position(mqttSignalPos), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(80)
                .text("MQTT Energy Meter and 4-Port Signal Controller publish grid telemetry and receive remote 0вЂ“5 V commands when enabled in config.")
                .pointAt(util.vector().topOf(mqttSignalPos))
                .colored(PonderPalette.INPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(85);
        scene.markAsFinished();
    }


    public static void voltageProtectionGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("voltage_protection_guide", "Transformers, Breakers & Fuses");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos hvCablePos = util.grid().at(1, 1, 3);
        BlockPos transformerPos = util.grid().at(2, 1, 3);
        BlockPos lvCable1Pos = util.grid().at(3, 1, 3);
        BlockPos breakerPos = util.grid().at(4, 1, 3);
        BlockPos fusePos = util.grid().at(5, 1, 3);

        scene.world().setBlock(hvCablePos, CableRegistries.HV_CABLE_200V_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(transformerPos, TransformerRegistries.VOLTAGE_TRANSFORMER_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(lvCable1Pos, ModRegistries.COPPER_CABLE_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(breakerPos, BreakerRegistries.ELECTRICAL_BREAKER_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(fusePos, FuseRegistries.ELECTRICAL_FUSE_HOLDER_BLOCK.get().defaultBlockState(), false);

        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 1, 3, 2, 1, 3), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(75)
                .text("Voltage Transformer converts between 50V, 200V, and 800V grids. Always step down HV before 50V machines.")
                .pointAt(util.vector().topOf(transformerPos))
                .colored(PonderPalette.INPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(3, 1, 3, 5, 1, 3), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(75)
                .text("Electrical Breaker trips automatically on overcurrent or thermal overload and can be toggled in its panel.")
                .pointAt(util.vector().topOf(breakerPos))
                .colored(PonderPalette.OUTPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.overlay().showControls(util.vector().topOf(fusePos), Pointing.DOWN, 60)
                .rightClick()
                .withItem(new ItemStack(FuseRegistries.ELECTRICAL_FUSE_10A_50V.get()));
        scene.overlay().showText(75)
                .text("Insert a rated Fuse into the Fuse Holder: it melts safely to protect downstream devices from short circuits.")
                .pointAt(util.vector().topOf(fusePos))
                .colored(PonderPalette.RED)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }

    public static void energyStorageGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("energy_storage_guide", "Batteries, Chargers & Power Capacitors");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos genPos = util.grid().at(1, 1, 3);
        BlockPos cable1Pos = util.grid().at(2, 1, 3);
        BlockPos batteryPos = util.grid().at(3, 1, 3);
        BlockPos capPos = util.grid().at(4, 1, 3);
        BlockPos chargerPos = util.grid().at(5, 1, 3);

        scene.world().setBlock(genPos, ModRegistries.FUEL_GENERATOR_50V_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(cable1Pos, ModRegistries.COPPER_CABLE_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(batteryPos, StorageBatteryRegistries.STORAGE_BATTERY_LV_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(capPos, CapacitorRegistries.POWER_CAPACITOR_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(chargerPos, BatteryRegistries.BATTERY_CHARGER_BLOCK.get().defaultBlockState(), false);

        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 1, 3, 3, 1, 3), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(75)
                .text("Storage Batteries (50V / 200V) store surplus DC energy and supply the grid when generators stop.")
                .pointAt(util.vector().topOf(batteryPos))
                .colored(PonderPalette.GREEN)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().position(capPos), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(70)
                .text("Power Capacitors smooth out sudden voltage spikes and brief load surges in your circuit.")
                .pointAt(util.vector().topOf(capPos))
                .colored(PonderPalette.OUTPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(75);

        scene.world().showSection(util.select().position(chargerPos), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(chargerPos), Pointing.DOWN, 55)
                .rightClick()
                .withItem(new ItemStack(BatteryRegistries.PORTABLE_BATTERY_ITEM.get()));
        scene.overlay().showText(75)
                .text("Battery Charger recharges up to 4 Portable Batteries for handheld tools and field equipment.")
                .pointAt(util.vector().topOf(chargerPos))
                .colored(PonderPalette.INPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }

    public static void solarCoolingGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("solar_cooling_guide", "Solar Panels & Thermal Dissipators");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos solarPos = util.grid().at(2, 1, 3);
        BlockPos cablePos = util.grid().at(3, 1, 3);
        BlockPos passiveCoolPos = util.grid().at(4, 1, 3);
        BlockPos activeCoolPos = util.grid().at(5, 1, 3);

        scene.world().setBlock(solarPos, SolarRegistries.SOLAR_PANEL_SMALL_ROTATING_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(cablePos, ModRegistries.COPPER_CABLE_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(passiveCoolPos, CoolingRegistries.PASSIVE_THERMAL_DISSIPATOR_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(activeCoolPos, CoolingRegistries.ACTIVE_THERMAL_DISSIPATOR_BLOCK.get().defaultBlockState(), false);

        scene.idle(10);
        scene.world().showSection(util.select().fromTo(2, 1, 3, 3, 1, 3), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(75)
                .text("Solar Panels generate clean DC power from sky light. Rotating models track the sun automatically for higher yield.")
                .pointAt(util.vector().topOf(solarPos))
                .colored(PonderPalette.OUTPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(4, 1, 3, 5, 1, 3), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(80)
                .text("Thermal Dissipators (Passive & Active) cool adjacent hot cables or machines. Active coolers use extra power for faster cooling.")
                .pointAt(util.vector().topOf(activeCoolPos))
                .colored(PonderPalette.BLUE)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(85);
        scene.markAsFinished();
    }

    public static void electricalMachinesGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("electrical_machines_guide", "Electrical Machines, Furnace & Rolling Mill");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos maceratorPos = util.grid().at(1, 1, 3);
        BlockPos cablePos = util.grid().at(2, 1, 3);
        BlockPos furnacePos = util.grid().at(3, 1, 3);
        BlockPos shaftPos = util.grid().at(4, 1, 3);
        BlockPos rollingPos = util.grid().at(5, 1, 3);

        scene.world().setBlock(maceratorPos, MachineRegistries.MACHINE_BLOCKS.get(MachineVariant.MACERATOR_50V).get().defaultBlockState(), false);
        scene.world().setBlock(cablePos, ModRegistries.COPPER_CABLE_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(furnacePos, FurnaceRegistries.ELECTRICAL_FURNACE_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(shaftPos, MechanicalRegistries.SIMPLE_SHAFT_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(rollingPos, MechanicalRegistries.ROLLING_SHAFT_MACHINE_BLOCK.get().defaultBlockState(), false);

        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 1, 3, 3, 1, 3), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showControls(util.vector().topOf(maceratorPos), Pointing.DOWN, 55)
                .rightClick()
                .withItem(new ItemStack(MachineRegistries.MACHINE_BOOSTER.get()));
        scene.overlay().showText(75)
                .text("Macerator, Compressor, Plate Machine & Magnetizer come in 50V and 200V tiers. Insert Machine Boosters for faster processing.")
                .pointAt(util.vector().topOf(maceratorPos))
                .colored(PonderPalette.OUTPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.overlay().showText(75)
                .text("Electrical Furnace accepts Heating Elements, Thermal Insulation, and Regulators to control temperature and save energy.")
                .pointAt(util.vector().topOf(furnacePos))
                .colored(PonderPalette.RED)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(4, 1, 3, 5, 1, 3), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(75)
                .text("Rolling Shaft Machine presses ingots into plates using mechanical shaft torque instead of direct electricity.")
                .pointAt(util.vector().topOf(rollingPos))
                .colored(PonderPalette.MEDIUM)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }

    public static void advancedHvMachinesGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("advanced_hv_machines_guide", "800V Arc Furnace, Fabricator & Teleporter");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos hvCablePos = util.grid().at(1, 1, 3);
        BlockPos arcPos = util.grid().at(2, 1, 3);
        BlockPos fabPos = util.grid().at(3, 1, 3);
        BlockPos minerPos = util.grid().at(4, 1, 3);
        BlockPos turretPos = util.grid().at(5, 1, 3);
        BlockPos telePos = util.grid().at(3, 1, 5);

        scene.world().setBlock(hvCablePos, CableRegistries.HV_CABLE_800V_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(arcPos, AdvancedRegistries.ARC_FURNACE_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(fabPos, AdvancedRegistries.FABRICATOR_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(minerPos, AdvancedRegistries.AUTO_MINER_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(turretPos, AdvancedRegistries.TURRET_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(telePos, AdvancedRegistries.TELEPORTER_BLOCK.get().defaultBlockState(), false);

        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 1, 3, 3, 1, 3), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(75)
                .text("800V Arc Furnace smelts high-tier alloys using HV power. 200V Fabricator automates crafting recipes.")
                .pointAt(util.vector().topOf(arcPos))
                .colored(PonderPalette.RED)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(4, 1, 3, 5, 1, 3), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(75)
                .text("200V AutoMiner excavates ores below it, while the 800V Defence Turret protects your base from hostile mobs.")
                .pointAt(util.vector().topOf(minerPos))
                .colored(PonderPalette.OUTPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().position(telePos), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(75)
                .text("800V Experimental Teleporter links across dimensions or distances using matching channel numbers (0вЂ“9).")
                .pointAt(util.vector().topOf(telePos))
                .colored(PonderPalette.BLUE)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }

    public static void bioAndFloodlightGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("bio_and_floodlight_guide", "Resin Collector, Incubator & Floodlights");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos logPos = util.grid().at(1, 1, 3);
        BlockPos logTopPos = util.grid().at(1, 2, 3);
        BlockPos resinPos = util.grid().at(2, 1, 3);
        BlockPos incubatorPos = util.grid().at(4, 1, 3);
        BlockPos floodPos = util.grid().at(5, 1, 3);

        scene.world().setBlock(logPos, Blocks.OAK_LOG.defaultBlockState(), false);
        scene.world().setBlock(logTopPos, Blocks.OAK_LOG.defaultBlockState(), false);
        scene.world().setBlock(resinPos, AdvancedRegistries.TREE_RESIN_COLLECTOR_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(incubatorPos, AdvancedRegistries.EGG_INCUBATOR_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(floodPos, AdvancedRegistries.LIGHT_BLOCKS.get(FloodlightCore.LightSpec.BASIC_FLOODLIGHT).get().defaultBlockState(), false);

        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 1, 3, 2, 2, 3), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(75)
                .text("Place Tree Resin Collector directly against a living tree log to passively harvest Tree Resin for rubber and insulation.")
                .pointAt(util.vector().topOf(resinPos))
                .colored(PonderPalette.GREEN)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(4, 1, 3, 5, 1, 3), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(75)
                .text("50V Egg Incubator hatches eggs with steady heat; 50V/200V Floodlights & Festive Lights illuminate wide areas.")
                .pointAt(util.vector().topOf(floodPos))
                .colored(PonderPalette.OUTPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }

    public static void largeMachinesGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("large_machines_guide", "Large Turbines, Motors & Grid Switchgear");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos gridSwitchPos = util.grid().at(1, 1, 2);
        BlockPos gridTransPos = util.grid().at(3, 1, 2);
        BlockPos largeWindPos = util.grid().at(5, 1, 2);
        BlockPos steamTurbinePos = util.grid().at(1, 1, 4);
        BlockPos shaftPos = util.grid().at(2, 1, 4);
        BlockPos largeMotorPos = util.grid().at(3, 1, 4);
        BlockPos gasTurbinePos = util.grid().at(5, 1, 4);

        scene.world().setBlock(gridSwitchPos, LargeMachinesRegistries.GRID_SWITCH_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(gridTransPos, LargeMachinesRegistries.GRID_TRANSFORMER_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(largeWindPos, LargeMachinesRegistries.LARGE_WIND_TURBINE_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(steamTurbinePos, LargeMachinesRegistries.TURBINE_BLOCKS.get(LargeTurbineCore.Kind.LARGE_STEAM_TURBINE).get().defaultBlockState(), false);
        scene.world().setBlock(shaftPos, MechanicalRegistries.SIMPLE_SHAFT_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(largeMotorPos, LargeMachinesRegistries.LARGE_SHAFT_MOTOR_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(gasTurbinePos, LargeMachinesRegistries.TURBINE_BLOCKS.get(LargeTurbineCore.Kind.LARGE_GAS_TURBINE).get().defaultBlockState(), false);

        scene.world().showSection(util.select().fromTo(1, 1, 2, 3, 1, 2), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(75)
                .text("51.2 kV Grid Switch isolates HV transmission trunks (manual or 0–5V signal), while Grid Transformer converts 120 kV <-> 30 kV.")
                .pointAt(util.vector().topOf(gridTransPos))
                .colored(PonderPalette.BLUE)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(1, 1, 4, 5, 1, 4), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(75)
                .text("Large Steam/Gas Turbines and Radial Motors inject high torque into Shaft Networks; 800V / 10 kW Large Shaft Motor converts HV power to rotation.")
                .pointAt(util.vector().topOf(steamTurbinePos))
                .colored(PonderPalette.GREEN)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().position(largeWindPos), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(70)
                .text("200V / 10 kW Large Wind Turbine generates industrial power on open high ground — pair with HV Cables and Transformers.")
                .pointAt(util.vector().topOf(largeWindPos))
                .colored(PonderPalette.OUTPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(75);
        scene.markAsFinished();
    }
}
