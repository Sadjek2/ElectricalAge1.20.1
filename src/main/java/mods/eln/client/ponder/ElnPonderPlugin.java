package mods.eln.client.ponder;

import mods.eln.ElnMod;
import mods.eln.advanced.AdvancedRegistries;
import mods.eln.battery.BatteryRegistries;
import mods.eln.breaker.BreakerRegistries;
import mods.eln.cable.CableRegistries;
import mods.eln.cable.SpecialCableTier;
import mods.eln.capacitor.CapacitorRegistries;
import mods.eln.cooling.CoolingRegistries;
import mods.eln.core.ModRegistries;
import mods.eln.fluid.FluidRegistries;
import mods.eln.furnace.FurnaceRegistries;
import mods.eln.fuse.FuseRegistries;
import mods.eln.gridnode.GridPoleVariant;
import mods.eln.gridnode.GridRegistries;
import mods.eln.integration.IntegrationRegistries;
import mods.eln.largemachines.LargeMachinesRegistries;
import mods.eln.lighting.LightingRegistries;
import mods.eln.logic.LogicRegistries;
import mods.eln.machines.MachineRegistries;
import mods.eln.mechanical.MechanicalRegistries;
import mods.eln.mqtt.MqttRegistries;
import mods.eln.passives.PassivesRegistries;
import mods.eln.railroad.RailroadRegistries;
import mods.eln.redstoneio.RedstoneIoRegistries;
import mods.eln.sensors.SensorRegistries;
import mods.eln.solar.SolarRegistries;
import mods.eln.storagebattery.StorageBatteryRegistries;
import mods.eln.thermal.ThermalRegistries;
import mods.eln.transformer.TransformerRegistries;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Create Ponder integration plugin registering interactive 3D guides for ElectricalAge.
 */
public final class ElnPonderPlugin implements PonderPlugin {
    public static void register() {
        PonderIndex.addPlugin(new ElnPonderPlugin());
    }

    @Override
    public String getModId() {
        return ElnMod.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(
                        ThermalRegistries.HEAT_FURNACE_ITEM.getId(),
                        ThermalRegistries.HEAT_TURBINE_50V_ITEM.getId(),
                        ThermalRegistries.HEAT_TURBINE_200V_ITEM.getId(),
                        ThermalRegistries.THERMAL_HEAT_EXCHANGER_ITEM.getId(),
                        ThermalRegistries.THERMAL_CABLE_ITEM.getId()
                )
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "thermal_power_chain"), ElnPonderScenes::thermalPowerChain);

        helper.forComponents(
                        FluidRegistries.FLUID_TANK_ITEM.getId(),
                        FluidRegistries.FLUID_PIPE_ITEM.getId()
                )
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "fluid_closed_loop"), ElnPonderScenes::fluidClosedLoop);

        helper.forComponents(
                        ModRegistries.FUEL_GENERATOR_50V_ITEM.getId(),
                        ModRegistries.FUEL_GENERATOR_200V_ITEM.getId()
                )
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "fuel_generator_guide"), ElnPonderScenes::fuelGeneratorGuide);

        List<ResourceLocation> lightingIds = new ArrayList<>();
        lightingIds.add(LightingRegistries.LAMP_SUPPLY_ITEM.getId());
        LightingRegistries.SOCKET_ITEMS.values().forEach(r -> lightingIds.add(r.getId()));
        LightingRegistries.BULB_ITEMS.values().forEach(r -> lightingIds.add(r.getId()));
        helper.forComponents(lightingIds)
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "lighting_wireless_guide"), ElnPonderScenes::lightingWirelessGuide);

        helper.forComponents(
                        GridRegistries.POLE_ITEMS.get(GridPoleVariant.UTILITY_POLE).getId(),
                        GridRegistries.POLE_ITEMS.get(GridPoleVariant.UTILITY_POLE_TRANSFORMER).getId(),
                        GridRegistries.POLE_ITEMS.get(GridPoleVariant.DIRECT_UTILITY_POLE).getId(),
                        GridRegistries.POLE_ITEMS.get(GridPoleVariant.TRANSMISSION_TOWER).getId()
                )
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "grid_pole_guide"), ElnPonderScenes::gridPoleGuide);

        helper.forComponents(
                        MechanicalRegistries.SIMPLE_SHAFT_ITEM.getId(),
                        MechanicalRegistries.CRANKABLE_SHAFT_ITEM.getId(),
                        MechanicalRegistries.MECHANICAL_GENERATOR_ITEM.getId(),
                        MechanicalRegistries.CLUTCH_ITEM.getId(),
                        MechanicalRegistries.FLYWHEEL_ITEM.getId(),
                        MechanicalRegistries.ELECTRICAL_MOTOR_ITEM.getId(),
                        MechanicalRegistries.WIND_TURBINE_ITEM.getId(),
                        MechanicalRegistries.WATER_TURBINE_ITEM.getId()
                )
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "mechanical_shaft_guide"), ElnPonderScenes::mechanicalShaftGuide);

        List<ResourceLocation> logicAndSignalIds = new ArrayList<>();
        LogicRegistries.GATE_ITEMS.values().forEach(r -> logicAndSignalIds.add(r.getId()));
        logicAndSignalIds.add(LogicRegistries.SIGNAL_TRIMMER_ITEM.getId());
        SensorRegistries.SENSOR_ITEMS.values().forEach(r -> logicAndSignalIds.add(r.getId()));
        logicAndSignalIds.add(RedstoneIoRegistries.ELECTRICAL_REDSTONE_INPUT_ITEM.getId());
        logicAndSignalIds.add(RedstoneIoRegistries.ELECTRICAL_REDSTONE_OUTPUT_ITEM.getId());
        logicAndSignalIds.add(CableRegistries.SPECIAL_CABLE_ITEMS.get(SpecialCableTier.SIGNAL).getId());
        helper.forComponents(logicAndSignalIds)
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "logic_and_signals_guide"), ElnPonderScenes::logicAndSignalsGuide);

        List<ResourceLocation> passivesIds = new ArrayList<>();
        PassivesRegistries.ITEMS_MAP.values().forEach(r -> passivesIds.add(r.getId()));
        helper.forComponents(passivesIds)
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "passives_and_switching_guide"), ElnPonderScenes::passivesAndSwitchingGuide);

        helper.forComponents(
                        RailroadRegistries.UNDER_TRACK_POWER_ITEM.getId(),
                        RailroadRegistries.OVERHEAD_LINES_ITEM.getId(),
                        RailroadRegistries.ELECTRIC_MINECART_ITEM.getId(),
                        IntegrationRegistries.FE_CONVERTER_ITEM.getId(),
                        MqttRegistries.MQTT_ENERGY_METER_ITEM.getId(),
                        MqttRegistries.MQTT_SIGNAL_CONTROLLER_ITEM.getId()
                )
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "railroad_and_integration_guide"), ElnPonderScenes::railroadAndIntegrationGuide);

        helper.forComponents(
                        TransformerRegistries.VOLTAGE_TRANSFORMER_ITEM.getId(),
                        BreakerRegistries.ELECTRICAL_BREAKER_ITEM.getId(),
                        FuseRegistries.ELECTRICAL_FUSE_HOLDER_ITEM.getId(),
                        FuseRegistries.ELECTRICAL_FUSE_10A_50V.getId(),
                        FuseRegistries.ELECTRICAL_FUSE_20A_50V.getId(),
                        FuseRegistries.ELECTRICAL_FUSE_25A_200V.getId(),
                        FuseRegistries.ELECTRICAL_FUSE_40A_800V.getId(),
                        CableRegistries.HV_CABLE_200V_ITEM.getId(),
                        CableRegistries.HV_CABLE_800V_ITEM.getId(),
                        CableRegistries.HV_CABLE_3200V_ITEM.getId()
                )
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "voltage_protection_guide"), ElnPonderScenes::voltageProtectionGuide);

        helper.forComponents(
                        StorageBatteryRegistries.STORAGE_BATTERY_LV_ITEM.getId(),
                        StorageBatteryRegistries.STORAGE_BATTERY_MV_ITEM.getId(),
                        BatteryRegistries.BATTERY_CHARGER_ITEM.getId(),
                        BatteryRegistries.PORTABLE_BATTERY_ITEM.getId(),
                        CapacitorRegistries.POWER_CAPACITOR_ITEM.getId()
                )
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "energy_storage_guide"), ElnPonderScenes::energyStorageGuide);

        helper.forComponents(
                        SolarRegistries.SOLAR_PANEL_SMALL_ITEM.getId(),
                        SolarRegistries.SOLAR_PANEL_SMALL_ROTATING_ITEM.getId(),
                        SolarRegistries.SOLAR_PANEL_2X3_ITEM.getId(),
                        SolarRegistries.SOLAR_PANEL_2X3_ROTATING_ITEM.getId(),
                        SolarRegistries.SOLAR_TRACKER_ITEM.getId(),
                        CoolingRegistries.PASSIVE_THERMAL_DISSIPATOR_ITEM.getId(),
                        CoolingRegistries.ACTIVE_THERMAL_DISSIPATOR_ITEM.getId()
                )
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "solar_cooling_guide"), ElnPonderScenes::solarCoolingGuide);

        List<ResourceLocation> machineIds = new ArrayList<>();
        MachineRegistries.MACHINE_ITEMS.values().forEach(r -> machineIds.add(r.getId()));
        machineIds.add(MachineRegistries.MACHINE_BOOSTER.getId());
        machineIds.add(MechanicalRegistries.ROLLING_SHAFT_MACHINE_ITEM.getId());
        machineIds.add(FurnaceRegistries.ELECTRICAL_FURNACE_ITEM.getId());
        FurnaceRegistries.HEATING_ELEMENTS.values().forEach(r -> machineIds.add(r.getId()));
        machineIds.add(FurnaceRegistries.THERMAL_INSULATION_ITEM.getId());
        machineIds.add(FurnaceRegistries.REGULATOR_ON_OFF_1_ITEM.getId());
        machineIds.add(FurnaceRegistries.REGULATOR_ON_OFF_10_ITEM.getId());
        machineIds.add(FurnaceRegistries.REGULATOR_ANALOG_ITEM.getId());
        helper.forComponents(machineIds)
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "electrical_machines_guide"), ElnPonderScenes::electricalMachinesGuide);

        helper.forComponents(
                        AdvancedRegistries.ARC_FURNACE_ITEM.getId(),
                        AdvancedRegistries.FABRICATOR_ITEM.getId(),
                        AdvancedRegistries.AUTO_MINER_ITEM.getId(),
                        AdvancedRegistries.TURRET_ITEM.getId(),
                        AdvancedRegistries.TELEPORTER_ITEM.getId()
                )
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "advanced_hv_machines_guide"), ElnPonderScenes::advancedHvMachinesGuide);

        List<ResourceLocation> bioLightIds = new ArrayList<>();
        bioLightIds.add(AdvancedRegistries.EGG_INCUBATOR_ITEM.getId());
        bioLightIds.add(AdvancedRegistries.TREE_RESIN_COLLECTOR_ITEM.getId());
        bioLightIds.add(AdvancedRegistries.TREE_RESIN.getId());
        AdvancedRegistries.LIGHT_ITEMS.values().forEach(r -> bioLightIds.add(r.getId()));
        helper.forComponents(bioLightIds)
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "bio_and_floodlight_guide"), ElnPonderScenes::bioAndFloodlightGuide);

        List<ResourceLocation> largeMachineIds = new ArrayList<>();
        largeMachineIds.add(LargeMachinesRegistries.GRID_SWITCH_ITEM.getId());
        largeMachineIds.add(LargeMachinesRegistries.GRID_TRANSFORMER_ITEM.getId());
        largeMachineIds.add(LargeMachinesRegistries.LARGE_WIND_TURBINE_ITEM.getId());
        largeMachineIds.add(LargeMachinesRegistries.LARGE_SHAFT_MOTOR_ITEM.getId());
        LargeMachinesRegistries.TURBINE_ITEMS.values().forEach(r -> largeMachineIds.add(r.getId()));
        helper.forComponents(largeMachineIds)
                .addStoryBoard(new ResourceLocation(ElnMod.MOD_ID, "large_machines_guide"), ElnPonderScenes::largeMachinesGuide);
    }
}
