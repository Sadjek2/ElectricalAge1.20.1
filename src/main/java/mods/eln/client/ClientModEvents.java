package mods.eln.client;

import mods.eln.ElnMod;
import mods.eln.client.model.CopperCableBakedModel;
import mods.eln.client.renderer.SwitchBlockEntityRenderer;
import mods.eln.client.screen.DcGeneratorScreen;
import mods.eln.client.screen.FuelGeneratorScreen;
import mods.eln.core.ModRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Client-only Forge event subscriber for registering GUI screens and custom block geometry loaders.
 */
@Mod.EventBusSubscriber(modid = ElnMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    private ClientModEvents() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ModRegistries.FUEL_GENERATOR_MENU.get(), FuelGeneratorScreen::new);
            MenuScreens.register(ModRegistries.DC_GENERATOR_MENU.get(), DcGeneratorScreen::new);
            mods.eln.furnace.FurnaceRegistries.registerClient();
            mods.eln.relaydiode.RelayDiodeRegistries.registerClient();
            mods.eln.solar.SolarRegistries.registerClient();
            mods.eln.redstoneio.RedstoneIoRegistries.registerClient();
            mods.eln.capacitor.CapacitorRegistries.registerClient();
            mods.eln.battery.BatteryRegistries.registerClient();
            mods.eln.breaker.BreakerRegistries.registerClient();
            mods.eln.machines.MachineRegistries.registerClient();
            mods.eln.thermal.ThermalRegistries.registerClient();
            mods.eln.sensors.SensorRegistries.registerClient();
            mods.eln.mechanical.MechanicalRegistries.registerClient();
            mods.eln.lighting.LightingRegistries.registerClient();
            mods.eln.integration.IntegrationRegistries.registerClient();
            if (net.minecraftforge.fml.ModList.get().isLoaded("ponder")) {
                mods.eln.client.ponder.ElnPonderPlugin.register();
            }
        });
    }

    @SubscribeEvent
    public static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        for (ResourceLocation id : CopperCableBakedModel.getPartModels()) {
            event.register(id);
        }
        event.register(SwitchBlockEntityRenderer.SWITCH_LEVER_MODEL);
        event.register(mods.eln.solar.SolarPanelBlockEntityRenderer.SMALL_ROTATING_PANEL_MODEL);
        event.register(mods.eln.solar.SolarPanelBlockEntityRenderer.BIG_ROTATING_PANEL_MODEL);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModRegistries.NODE_BLOCK_ENTITY.get(), SwitchBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(
                mods.eln.solar.SolarRegistries.SOLAR_PANEL_BLOCK_ENTITY.get(),
                mods.eln.solar.SolarPanelBlockEntityRenderer::new
        );
        event.registerBlockEntityRenderer(
                mods.eln.mechanical.MechanicalRegistries.SIMPLE_SHAFT_BLOCK_ENTITY.get(),
                mods.eln.client.renderer.ShaftBlockEntityRenderer::new
        );
        event.registerBlockEntityRenderer(
                mods.eln.mechanical.MechanicalRegistries.CRANKABLE_SHAFT_BLOCK_ENTITY.get(),
                mods.eln.client.renderer.ShaftBlockEntityRenderer::new
        );
        event.registerBlockEntityRenderer(
                mods.eln.mechanical.MechanicalRegistries.FLYWHEEL_BLOCK_ENTITY.get(),
                mods.eln.client.renderer.ShaftBlockEntityRenderer::new
        );
        event.registerBlockEntityRenderer(
                mods.eln.mechanical.MechanicalRegistries.WIND_TURBINE_BLOCK_ENTITY.get(),
                mods.eln.client.renderer.WindTurbineBlockEntityRenderer.Small::new
        );
        event.registerBlockEntityRenderer(
                mods.eln.largemachines.LargeMachinesRegistries.LARGE_WIND_TURBINE_BLOCK_ENTITY.get(),
                mods.eln.client.renderer.WindTurbineBlockEntityRenderer.Large::new
        );
        event.registerBlockEntityRenderer(
                mods.eln.mechanical.MechanicalRegistries.WATER_TURBINE_BLOCK_ENTITY.get(),
                mods.eln.client.renderer.WaterTurbineBlockEntityRenderer::new
        );
        mods.eln.gridnode.GridRegistries.registerRenderers(event);
        event.registerEntityRenderer(
                mods.eln.railroad.RailroadRegistries.ELECTRIC_MINECART_ENTITY.get(),
                mods.eln.railroad.ElectricMinecartRenderer::new
        );
        event.registerEntityRenderer(
                mods.eln.entity.EntityRegistries.REPLICATOR.get(),
                mods.eln.entity.ReplicatorRenderer::new
        );
    }

    @SubscribeEvent
    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(
                mods.eln.entity.ReplicatorModel.LAYER_LOCATION,
                mods.eln.entity.ReplicatorModel::createBodyLayer
        );
    }

    @SubscribeEvent
    public static void onRegisterGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register("copper_cable", new CopperCableBakedModel.Loader());
    }
}
