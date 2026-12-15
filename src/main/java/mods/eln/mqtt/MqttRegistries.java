package mods.eln.mqtt;

import mods.eln.ElnMod;
import mods.eln.core.ElnConfig;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Isolated Forge {@link DeferredRegister} declarations for {@code mods.eln.mqtt}.
 */
public final class MqttRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> MQTT_ENERGY_METER_BLOCK = BLOCKS.register("mqtt_energy_meter",
            () -> new MqttEnergyMeterBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(2.0f, 4.0f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> MQTT_ENERGY_METER_ITEM = ITEMS.register("mqtt_energy_meter",
            () -> new BlockItem(MQTT_ENERGY_METER_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<MqttEnergyMeterBlockEntity>> MQTT_ENERGY_METER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("mqtt_energy_meter",
                    () -> BlockEntityType.Builder.of(MqttEnergyMeterBlockEntity::new, MQTT_ENERGY_METER_BLOCK.get()).build(null));
    public static final RegistryObject<MenuType<MqttEnergyMeterMenu>> MQTT_ENERGY_METER_MENU =
            MENUS.register("mqtt_energy_meter", () -> IForgeMenuType.create(MqttEnergyMeterMenu::new));

    public static final RegistryObject<Block> MQTT_SIGNAL_CONTROLLER_BLOCK = BLOCKS.register("mqtt_signal_controller",
            () -> new MqttSignalControllerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(2.0f, 4.0f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> MQTT_SIGNAL_CONTROLLER_ITEM = ITEMS.register("mqtt_signal_controller",
            () -> new BlockItem(MQTT_SIGNAL_CONTROLLER_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<MqttSignalControllerBlockEntity>> MQTT_SIGNAL_CONTROLLER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("mqtt_signal_controller",
                    () -> BlockEntityType.Builder.of(MqttSignalControllerBlockEntity::new, MQTT_SIGNAL_CONTROLLER_BLOCK.get()).build(null));
    public static final RegistryObject<MenuType<MqttSignalControllerMenu>> MQTT_SIGNAL_CONTROLLER_MENU =
            MENUS.register("mqtt_signal_controller", () -> IForgeMenuType.create(MqttSignalControllerMenu::new));

    private MqttRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        modEventBus.addListener(MqttRegistries::onCommonSetup);
        modEventBus.addListener(MqttRegistries::onConfigLoading);
        modEventBus.addListener(MqttRegistries::onConfigReloading);
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            MqttNetwork.register();
            ElnConfig.applyMqttConfig();
        });
    }

    private static void onConfigLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == ElnConfig.SPEC) {
            ElnConfig.applyMqttConfig();
        }
    }

    private static void onConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == ElnConfig.SPEC) {
            ElnConfig.applyMqttConfig();
        }
    }

    @Mod.EventBusSubscriber(modid = ElnMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ClientEvents {
        private ClientEvents() {
        }

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                MenuScreens.register(MQTT_ENERGY_METER_MENU.get(), MqttEnergyMeterScreen::new);
                MenuScreens.register(MQTT_SIGNAL_CONTROLLER_MENU.get(), MqttSignalControllerScreen::new);
            });
        }
    }
}
