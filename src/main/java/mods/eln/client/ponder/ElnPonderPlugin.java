package mods.eln.client.ponder;

import mods.eln.ElnMod;
import mods.eln.core.ModRegistries;
import mods.eln.fluid.FluidRegistries;
import mods.eln.gridnode.GridPoleVariant;
import mods.eln.gridnode.GridRegistries;
import mods.eln.lighting.LightingRegistries;
import mods.eln.mechanical.MechanicalRegistries;
import mods.eln.thermal.ThermalRegistries;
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
    }
}
