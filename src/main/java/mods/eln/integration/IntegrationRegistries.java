package mods.eln.integration;

import mods.eln.ElnMod;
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
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Isolated Forge {@link DeferredRegister} declarations for {@code mods.eln.integration}.
 */
public final class IntegrationRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> FE_CONVERTER_BLOCK = BLOCKS.register(
            "fe_converter",
            () -> new FeConverterBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0f, 6.0f)
                    .sound(SoundType.METAL))
    );

    public static final RegistryObject<Item> FE_CONVERTER_ITEM = ITEMS.register(
            "fe_converter",
            () -> new BlockItem(FE_CONVERTER_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<FeConverterBlockEntity>> FE_CONVERTER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "fe_converter",
                    () -> BlockEntityType.Builder.of(FeConverterBlockEntity::new, FE_CONVERTER_BLOCK.get()).build(null)
            );

    public static final RegistryObject<MenuType<FeConverterMenu>> FE_CONVERTER_MENU =
            MENUS.register("fe_converter", () -> IForgeMenuType.create(FeConverterMenu::new));

    private IntegrationRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
    }

    public static void registerClient() {
        MenuScreens.register(FE_CONVERTER_MENU.get(), FeConverterScreen::new);
    }
}
