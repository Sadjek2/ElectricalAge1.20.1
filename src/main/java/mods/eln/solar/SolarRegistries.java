package mods.eln.solar;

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
 * Isolated Forge DeferredRegister declarations for the Solar Panel & Solar Tracker module.
 */
public final class SolarRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> SOLAR_PANEL_SMALL_BLOCK = BLOCKS.register(
            SolarPanelTier.SMALL.registryName,
            () -> new SolarPanelBlock(SolarPanelTier.SMALL, defaultProperties())
    );
    public static final RegistryObject<Block> SOLAR_PANEL_SMALL_ROTATING_BLOCK = BLOCKS.register(
            SolarPanelTier.SMALL_ROTATING.registryName,
            () -> new SolarPanelBlock(SolarPanelTier.SMALL_ROTATING, defaultProperties())
    );
    public static final RegistryObject<Block> SOLAR_PANEL_2X3_BLOCK = BLOCKS.register(
            SolarPanelTier.BIG_2X3.registryName,
            () -> new SolarPanelBlock(SolarPanelTier.BIG_2X3, defaultProperties())
    );
    public static final RegistryObject<Block> SOLAR_PANEL_2X3_ROTATING_BLOCK = BLOCKS.register(
            SolarPanelTier.BIG_2X3_ROTATING.registryName,
            () -> new SolarPanelBlock(SolarPanelTier.BIG_2X3_ROTATING, defaultProperties())
    );
    public static final RegistryObject<Block> SOLAR_PANEL_GHOST_BLOCK = BLOCKS.register(
            "solar_panel_ghost",
            () -> new SolarPanelGhostBlock(defaultProperties().noLootTable())
    );

    public static final RegistryObject<Item> SOLAR_PANEL_SMALL_ITEM = ITEMS.register(
            SolarPanelTier.SMALL.registryName,
            () -> new BlockItem(SOLAR_PANEL_SMALL_BLOCK.get(), new Item.Properties())
    );
    public static final RegistryObject<Item> SOLAR_PANEL_SMALL_ROTATING_ITEM = ITEMS.register(
            SolarPanelTier.SMALL_ROTATING.registryName,
            () -> new BlockItem(SOLAR_PANEL_SMALL_ROTATING_BLOCK.get(), new Item.Properties())
    );
    public static final RegistryObject<Item> SOLAR_PANEL_2X3_ITEM = ITEMS.register(
            SolarPanelTier.BIG_2X3.registryName,
            () -> new BlockItem(SOLAR_PANEL_2X3_BLOCK.get(), new Item.Properties())
    );
    public static final RegistryObject<Item> SOLAR_PANEL_2X3_ROTATING_ITEM = ITEMS.register(
            SolarPanelTier.BIG_2X3_ROTATING.registryName,
            () -> new BlockItem(SOLAR_PANEL_2X3_ROTATING_BLOCK.get(), new Item.Properties())
    );
    public static final RegistryObject<Item> SOLAR_TRACKER_ITEM = ITEMS.register(
            "solar_tracker",
            () -> new SolarTrackerItem(new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<SolarPanelBlockEntity>> SOLAR_PANEL_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "solar_panel",
                    () -> BlockEntityType.Builder.of(
                            SolarPanelBlockEntity::new,
                            SOLAR_PANEL_SMALL_BLOCK.get(),
                            SOLAR_PANEL_SMALL_ROTATING_BLOCK.get(),
                            SOLAR_PANEL_2X3_BLOCK.get(),
                            SOLAR_PANEL_2X3_ROTATING_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<BlockEntityType<SolarPanelGhostBlockEntity>> SOLAR_PANEL_GHOST_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "solar_panel_ghost",
                    () -> BlockEntityType.Builder.of(
                            SolarPanelGhostBlockEntity::new,
                            SOLAR_PANEL_GHOST_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<MenuType<SolarPanelMenu>> SOLAR_PANEL_MENU =
            MENUS.register(
                    "solar_panel",
                    () -> IForgeMenuType.create(SolarPanelMenu::new)
            );

    private SolarRegistries() {
    }

    private static BlockBehaviour.Properties defaultProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(2.5f, 4.0f)
                .sound(SoundType.METAL)
                .noOcclusion();
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        modEventBus.addListener(SolarRegistries::onCommonSetup);
        modEventBus.addListener(SolarRegistries::onBuildCreativeTab);
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(SolarNetwork::register);
    }

    private static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(ModRegistries.MAIN_TAB.getKey())) {
            event.accept(SOLAR_PANEL_SMALL_ITEM.get());
            event.accept(SOLAR_PANEL_SMALL_ROTATING_ITEM.get());
            event.accept(SOLAR_PANEL_2X3_ITEM.get());
            event.accept(SOLAR_PANEL_2X3_ROTATING_ITEM.get());
            event.accept(SOLAR_TRACKER_ITEM.get());
        }
    }

    public static void registerClient() {
        net.minecraft.client.gui.screens.MenuScreens.register(
                SOLAR_PANEL_MENU.get(),
                SolarPanelScreen::new
        );
    }
}
