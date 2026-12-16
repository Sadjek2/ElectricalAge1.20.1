package mods.eln.logic;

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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

/**
 * Isolated Forge {@link DeferredRegister} declarations for logic gates and signal trimmer.
 */
public final class LogicRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final Map<LogicGateType, RegistryObject<Block>> GATE_BLOCKS = new EnumMap<>(LogicGateType.class);
    public static final Map<LogicGateType, RegistryObject<Item>> GATE_ITEMS = new EnumMap<>(LogicGateType.class);
    public static final Map<LogicGateType, RegistryObject<BlockEntityType<LogicGateBlockEntity>>> GATE_BLOCK_ENTITIES =
            new EnumMap<>(LogicGateType.class);

    static {
        for (LogicGateType type : LogicGateType.values()) {
            RegistryObject<Block> block = BLOCKS.register(type.getId(), () -> new LogicGateBlock(type,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(1.5f, 3.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()));
            RegistryObject<Item> item = ITEMS.register(type.getId(),
                    () -> new BlockItem(block.get(), new Item.Properties()));
            RegistryObject<BlockEntityType<LogicGateBlockEntity>> be = BLOCK_ENTITIES.register(type.getId(),
                    () -> BlockEntityType.Builder.of(LogicGateBlockEntity::new, block.get()).build(null));
            GATE_BLOCKS.put(type, block);
            GATE_ITEMS.put(type, item);
            GATE_BLOCK_ENTITIES.put(type, be);
        }
    }

    public static final RegistryObject<Block> SIGNAL_TRIMMER_BLOCK = BLOCKS.register("signal_trimmer",
            () -> new SignalTrimmerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(1.5f, 3.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion()));

    public static final RegistryObject<Item> SIGNAL_TRIMMER_ITEM = ITEMS.register("signal_trimmer",
            () -> new BlockItem(SIGNAL_TRIMMER_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<BlockEntityType<SignalTrimmerBlockEntity>> SIGNAL_TRIMMER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("signal_trimmer",
                    () -> BlockEntityType.Builder.of(SignalTrimmerBlockEntity::new, SIGNAL_TRIMMER_BLOCK.get()).build(null));

    public static final RegistryObject<MenuType<SignalTrimmerMenu>> SIGNAL_TRIMMER_MENU =
            MENUS.register("signal_trimmer", () -> IForgeMenuType.create(SignalTrimmerMenu::new));

    private LogicRegistries() {
    }

    public static BlockEntityType<LogicGateBlockEntity> getGateBlockEntityType(LogicGateType type) {
        return GATE_BLOCK_ENTITIES.get(type).get();
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        modEventBus.addListener(LogicRegistries::onCommonSetup);
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(LogicNetwork::register);
    }

    @Mod.EventBusSubscriber(modid = ElnMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ClientEvents {
        private ClientEvents() {
        }

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> MenuScreens.register(SIGNAL_TRIMMER_MENU.get(), SignalTrimmerScreen::new));
        }
    }
}
