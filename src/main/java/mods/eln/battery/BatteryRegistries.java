package mods.eln.battery;

import mods.eln.ElnMod;
import mods.eln.core.ModRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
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
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Isolated Forge DeferredRegister declarations for the Battery &amp; Battery Charger module.
 */
public final class BatteryRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> BATTERY_CHARGER_BLOCK = BLOCKS.register(
            "battery_charger",
            () -> new BatteryChargerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5f, 4.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> BATTERY_CHARGER_ITEM = ITEMS.register(
            "battery_charger",
            () -> new BlockItem(BATTERY_CHARGER_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> PORTABLE_BATTERY_ITEM = ITEMS.register(
            "portable_battery",
            () -> new PortableBatteryItem(new Item.Properties().stacksTo(1))
    );

    public static final RegistryObject<BlockEntityType<BatteryChargerBlockEntity>> BATTERY_CHARGER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "battery_charger",
                    () -> BlockEntityType.Builder.of(
                            BatteryChargerBlockEntity::new,
                            BATTERY_CHARGER_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<MenuType<BatteryChargerMenu>> BATTERY_CHARGER_MENU =
            MENUS.register(
                    "battery_charger",
                    () -> IForgeMenuType.create(BatteryChargerMenu::new)
            );

    private BatteryRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        modEventBus.addListener(BatteryRegistries::addCreative);
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
            event.accept(BATTERY_CHARGER_ITEM);
            event.accept(PORTABLE_BATTERY_ITEM);
        }
    }

    public static void registerClient() {
        MenuScreens.register(BATTERY_CHARGER_MENU.get(), BatteryChargerScreen::new);
    }
}
