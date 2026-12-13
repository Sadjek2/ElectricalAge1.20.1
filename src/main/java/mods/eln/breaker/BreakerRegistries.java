package mods.eln.breaker;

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
 * Isolated Forge DeferredRegister declarations for the Electrical Breaker module.
 */
public final class BreakerRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> ELECTRICAL_BREAKER_BLOCK = BLOCKS.register(
            "electrical_breaker",
            () -> new ElectricalBreakerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5f, 4.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> ELECTRICAL_BREAKER_ITEM = ITEMS.register(
            "electrical_breaker",
            () -> new BlockItem(ELECTRICAL_BREAKER_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<ElectricalBreakerBlockEntity>> ELECTRICAL_BREAKER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "electrical_breaker",
                    () -> BlockEntityType.Builder.of(
                            ElectricalBreakerBlockEntity::new,
                            ELECTRICAL_BREAKER_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<MenuType<ElectricalBreakerMenu>> ELECTRICAL_BREAKER_MENU =
            MENUS.register(
                    "electrical_breaker",
                    () -> IForgeMenuType.create(ElectricalBreakerMenu::new)
            );

    private BreakerRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        modEventBus.addListener(BreakerRegistries::addCreative);
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
            event.accept(ELECTRICAL_BREAKER_ITEM);
        }
    }

    public static void registerClient() {
        MenuScreens.register(ELECTRICAL_BREAKER_MENU.get(), ElectricalBreakerScreen::new);
    }
}
