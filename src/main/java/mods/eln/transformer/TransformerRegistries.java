package mods.eln.transformer;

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
 * for the Voltage Transformer module.
 */
public final class TransformerRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> VOLTAGE_TRANSFORMER_BLOCK = BLOCKS.register(
            "voltage_transformer",
            () -> new TransformerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0f, 5.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> VOLTAGE_TRANSFORMER_ITEM = ITEMS.register(
            "voltage_transformer",
            () -> new BlockItem(VOLTAGE_TRANSFORMER_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<TransformerBlockEntity>> VOLTAGE_TRANSFORMER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "voltage_transformer",
                    () -> BlockEntityType.Builder.of(
                            TransformerBlockEntity::new,
                            VOLTAGE_TRANSFORMER_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<MenuType<TransformerMenu>> VOLTAGE_TRANSFORMER_MENU =
            MENUS.register(
                    "voltage_transformer",
                    () -> IForgeMenuType.create(TransformerMenu::new)
            );

    private TransformerRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        modEventBus.addListener(TransformerRegistries::addCreative);
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
            event.accept(VOLTAGE_TRANSFORMER_ITEM);
        }
    }

    @Mod.EventBusSubscriber(modid = ElnMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ClientEvents {
        private ClientEvents() {
        }

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> MenuScreens.register(VOLTAGE_TRANSFORMER_MENU.get(), TransformerScreen::new));
        }
    }
}
