package mods.eln;

import com.mojang.logging.LogUtils;
import mods.eln.core.ElnCommand;
import mods.eln.core.ElnConfig;
import mods.eln.core.ModRegistries;
import mods.eln.network.ElnNetwork;
import mods.eln.node.WorldCircuitManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Main entry point for ElectricalAge (Minecraft 1.20.1 Forge port).
 */
@Mod(ElnMod.MOD_ID)
public final class ElnMod {
    public static final String MOD_ID = "eln";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ElnMod() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, ElnConfig.SPEC);
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModRegistries.register(modEventBus);
        mods.eln.furnace.FurnaceRegistries.register(modEventBus);
        mods.eln.relaydiode.RelayDiodeRegistries.register(modEventBus);
        mods.eln.solar.SolarRegistries.register(modEventBus);
        mods.eln.redstoneio.RedstoneIoRegistries.register(modEventBus);
        mods.eln.capacitor.CapacitorRegistries.register(modEventBus);
        mods.eln.wiki.WikiRegistries.register(modEventBus);
        mods.eln.ore.OreRegistries.register(modEventBus);
        mods.eln.battery.BatteryRegistries.register(modEventBus);
        mods.eln.breaker.BreakerRegistries.register(modEventBus);
        mods.eln.mechanical.MechanicalRegistries.register(modEventBus);
        mods.eln.transformer.TransformerRegistries.register(modEventBus);
        mods.eln.storagebattery.StorageBatteryRegistries.register(modEventBus);
        mods.eln.cooling.CoolingRegistries.register(modEventBus);
        mods.eln.cable.CableRegistries.register(modEventBus);
        mods.eln.sound.SoundRegistries.register(modEventBus);
        mods.eln.fuse.FuseRegistries.register(modEventBus);
        mods.eln.machines.MachineRegistries.register(modEventBus);
        mods.eln.thermal.ThermalRegistries.register(modEventBus);
        mods.eln.sensors.SensorRegistries.register(modEventBus);
        mods.eln.gridnode.GridRegistries.register(modEventBus);
        mods.eln.fluid.FluidRegistries.register(modEventBus);
        mods.eln.ghost.GhostRegistries.register(modEventBus);
        mods.eln.railroad.RailroadRegistries.register(modEventBus);
        mods.eln.entity.EntityRegistries.register(modEventBus);
        mods.eln.lighting.LightingRegistries.register(modEventBus);
        mods.eln.logic.LogicRegistries.register(modEventBus);
        mods.eln.mqtt.MqttRegistries.register(modEventBus);
        mods.eln.passives.PassivesRegistries.register(modEventBus);
        mods.eln.integration.IntegrationRegistries.register(modEventBus);
        mods.eln.advanced.AdvancedRegistries.register(modEventBus);
        mods.eln.largemachines.LargeMachinesRegistries.register(modEventBus);
        mods.eln.items.ItemsRegistries.register(modEventBus);
        mods.eln.meters.MetersRegistries.register(modEventBus);
        mods.eln.analog.AnalogRegistries.register(modEventBus);
        mods.eln.wireless.WirelessRegistries.register(modEventBus);
        modEventBus.addListener(this::onCommonSetup);
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(WorldCircuitManager.class);
        LOGGER.info("ElectricalAge 1.20.1 initialized.");
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ElnNetwork::register);
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        ElnCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        mods.eln.mqtt.MqttClientService.stopWorker();
        mods.eln.wireless.WirelessNetwork.clearAll();
    }
}
