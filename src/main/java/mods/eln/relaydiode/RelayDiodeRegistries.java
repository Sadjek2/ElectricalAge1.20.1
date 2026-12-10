package mods.eln.relaydiode;

import mods.eln.ElnMod;
import mods.eln.core.ModRegistries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Isolated Forge DeferredRegister declarations for Diode and ElectricalRelay modules.
 */
public final class RelayDiodeRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> DIODE_BLOCK = BLOCKS.register(
            "diode",
            () -> new DiodeBlock(DiodeTier.DIODE_10A, defaultProperties())
    );
    public static final RegistryObject<Block> DIODE_25A_BLOCK = BLOCKS.register(
            "diode_25a",
            () -> new DiodeBlock(DiodeTier.DIODE_25A, defaultProperties())
    );
    public static final RegistryObject<Block> DIODE_SIGNAL_BLOCK = BLOCKS.register(
            "diode_signal",
            () -> new DiodeBlock(DiodeTier.SIGNAL, defaultProperties())
    );

    public static final RegistryObject<Block> ELECTRICAL_RELAY_BLOCK = BLOCKS.register(
            "electrical_relay",
            () -> new ElectricalRelayBlock(ElectricalRelayTier.LV_50V, defaultProperties())
    );
    public static final RegistryObject<Block> ELECTRICAL_RELAY_SIGNAL_BLOCK = BLOCKS.register(
            "electrical_relay_signal",
            () -> new ElectricalRelayBlock(ElectricalRelayTier.SIGNAL, defaultProperties())
    );

    public static final RegistryObject<Item> DIODE_ITEM = ITEMS.register(
            "diode",
            () -> new BlockItem(DIODE_BLOCK.get(), new Item.Properties())
    );
    public static final RegistryObject<Item> DIODE_25A_ITEM = ITEMS.register(
            "diode_25a",
            () -> new BlockItem(DIODE_25A_BLOCK.get(), new Item.Properties())
    );
    public static final RegistryObject<Item> DIODE_SIGNAL_ITEM = ITEMS.register(
            "diode_signal",
            () -> new BlockItem(DIODE_SIGNAL_BLOCK.get(), new Item.Properties())
    );
    public static final RegistryObject<Item> ELECTRICAL_RELAY_ITEM = ITEMS.register(
            "electrical_relay",
            () -> new BlockItem(ELECTRICAL_RELAY_BLOCK.get(), new Item.Properties())
    );
    public static final RegistryObject<Item> ELECTRICAL_RELAY_SIGNAL_ITEM = ITEMS.register(
            "electrical_relay_signal",
            () -> new BlockItem(ELECTRICAL_RELAY_SIGNAL_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<DiodeBlockEntity>> DIODE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "diode",
                    () -> BlockEntityType.Builder.of(
                            DiodeBlockEntity::new,
                            DIODE_BLOCK.get(),
                            DIODE_25A_BLOCK.get(),
                            DIODE_SIGNAL_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<BlockEntityType<ElectricalRelayBlockEntity>> ELECTRICAL_RELAY_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "electrical_relay",
                    () -> BlockEntityType.Builder.of(
                            ElectricalRelayBlockEntity::new,
                            ELECTRICAL_RELAY_BLOCK.get(),
                            ELECTRICAL_RELAY_SIGNAL_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<MenuType<ElectricalRelayMenu>> ELECTRICAL_RELAY_MENU =
            MENUS.register(
                    "electrical_relay",
                    () -> IForgeMenuType.create(ElectricalRelayMenu::new)
            );

    private RelayDiodeRegistries() {
    }

    private static BlockBehaviour.Properties defaultProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(2.0f, 3.0f)
                .sound(SoundType.METAL)
                .noOcclusion();
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        modEventBus.addListener(RelayDiodeRegistries::onCommonSetup);
        modEventBus.addListener(RelayDiodeRegistries::onBuildCreativeTab);
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(RelayDiodeNetwork::register);
    }

    private static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(ModRegistries.MAIN_TAB.getKey())) {
            event.accept(DIODE_ITEM.get());
            event.accept(DIODE_25A_ITEM.get());
            event.accept(DIODE_SIGNAL_ITEM.get());
            event.accept(ELECTRICAL_RELAY_ITEM.get());
            event.accept(ELECTRICAL_RELAY_SIGNAL_ITEM.get());
        }
    }

    public static void registerClient() {
        net.minecraft.client.gui.screens.MenuScreens.register(
                ELECTRICAL_RELAY_MENU.get(),
                ElectricalRelayScreen::new
        );
    }
}
