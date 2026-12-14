package mods.eln.storagebattery;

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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Isolated Forge DeferredRegister declarations and client screen registration
 * for the Stationary Storage Battery module.
 */
public final class StorageBatteryRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> STORAGE_BATTERY_LV_BLOCK = BLOCKS.register(
            StorageBatteryTier.LV_50V.getRegistryName(),
            () -> new StorageBatteryBlock(
                    StorageBatteryTier.LV_50V,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(3.0f, 5.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()
            )
    );

    public static final RegistryObject<Block> STORAGE_BATTERY_MV_BLOCK = BLOCKS.register(
            StorageBatteryTier.MV_200V.getRegistryName(),
            () -> new StorageBatteryBlock(
                    StorageBatteryTier.MV_200V,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(3.5f, 6.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()
            )
    );

    public static final RegistryObject<Item> STORAGE_BATTERY_LV_ITEM = ITEMS.register(
            StorageBatteryTier.LV_50V.getRegistryName(),
            () -> new BlockItem(STORAGE_BATTERY_LV_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> STORAGE_BATTERY_MV_ITEM = ITEMS.register(
            StorageBatteryTier.MV_200V.getRegistryName(),
            () -> new BlockItem(STORAGE_BATTERY_MV_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<StorageBatteryBlockEntity>> STORAGE_BATTERY_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "storage_battery",
                    () -> BlockEntityType.Builder.of(
                            StorageBatteryBlockEntity::new,
                            STORAGE_BATTERY_LV_BLOCK.get(),
                            STORAGE_BATTERY_MV_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<MenuType<StorageBatteryMenu>> STORAGE_BATTERY_MENU =
            MENUS.register(
                    "storage_battery",
                    () -> IForgeMenuType.create(StorageBatteryMenu::new)
            );

    private StorageBatteryRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        modEventBus.addListener(StorageBatteryRegistries::addCreative);
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
            event.accept(STORAGE_BATTERY_LV_ITEM);
            event.accept(STORAGE_BATTERY_MV_ITEM);
        }
    }

    @Mod.EventBusSubscriber(modid = ElnMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ClientEvents {
        private ClientEvents() {
        }

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> MenuScreens.register(STORAGE_BATTERY_MENU.get(), StorageBatteryScreen::new));
        }
    }
}
