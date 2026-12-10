package mods.eln.capacitor;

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
 * Isolated Forge DeferredRegister declarations for the Power Capacitor module.
 */
public final class CapacitorRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> POWER_CAPACITOR_BLOCK = BLOCKS.register(
            "power_capacitor",
            () -> new PowerCapacitorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5f, 4.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> POWER_CAPACITOR_ITEM = ITEMS.register(
            "power_capacitor",
            () -> new BlockItem(POWER_CAPACITOR_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> DIELECTRIC_ITEM = ITEMS.register(
            "power_capacitor_dielectric",
            () -> new DielectricItem(new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<PowerCapacitorBlockEntity>> POWER_CAPACITOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "power_capacitor",
                    () -> BlockEntityType.Builder.of(
                            PowerCapacitorBlockEntity::new,
                            POWER_CAPACITOR_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<MenuType<PowerCapacitorMenu>> POWER_CAPACITOR_MENU =
            MENUS.register(
                    "power_capacitor",
                    () -> IForgeMenuType.create(PowerCapacitorMenu::new)
            );

    private CapacitorRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        modEventBus.addListener(CapacitorRegistries::addCreative);
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
            event.accept(POWER_CAPACITOR_ITEM);
            event.accept(DIELECTRIC_ITEM);
        }
    }

    public static void registerClient() {
        MenuScreens.register(POWER_CAPACITOR_MENU.get(), PowerCapacitorScreen::new);
    }
}
