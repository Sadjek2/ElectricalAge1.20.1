package mods.eln.redstoneio;

import mods.eln.ElnMod;
import mods.eln.core.ModRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Isolated Forge DeferredRegister declarations for ElectricalRedstoneInput and ElectricalRedstoneOutput.
 */
public final class RedstoneIoRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> ELECTRICAL_REDSTONE_INPUT_BLOCK = BLOCKS.register(
            "electrical_redstone_input",
            () -> new ElectricalRedstoneInputBlock(defaultProperties())
    );
    public static final RegistryObject<Block> ELECTRICAL_REDSTONE_OUTPUT_BLOCK = BLOCKS.register(
            "electrical_redstone_output",
            () -> new ElectricalRedstoneOutputBlock(defaultProperties())
    );

    public static final RegistryObject<Item> ELECTRICAL_REDSTONE_INPUT_ITEM = ITEMS.register(
            "electrical_redstone_input",
            () -> new BlockItem(ELECTRICAL_REDSTONE_INPUT_BLOCK.get(), new Item.Properties())
    );
    public static final RegistryObject<Item> ELECTRICAL_REDSTONE_OUTPUT_ITEM = ITEMS.register(
            "electrical_redstone_output",
            () -> new BlockItem(ELECTRICAL_REDSTONE_OUTPUT_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<ElectricalRedstoneInputBlockEntity>> ELECTRICAL_REDSTONE_INPUT_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "electrical_redstone_input",
                    () -> BlockEntityType.Builder.of(
                            ElectricalRedstoneInputBlockEntity::new,
                            ELECTRICAL_REDSTONE_INPUT_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<BlockEntityType<ElectricalRedstoneOutputBlockEntity>> ELECTRICAL_REDSTONE_OUTPUT_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "electrical_redstone_output",
                    () -> BlockEntityType.Builder.of(
                            ElectricalRedstoneOutputBlockEntity::new,
                            ELECTRICAL_REDSTONE_OUTPUT_BLOCK.get()
                    ).build(null)
            );

    private RedstoneIoRegistries() {
    }

    private static BlockBehaviour.Properties defaultProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(1.5f, 3.0f)
                .sound(SoundType.METAL)
                .noOcclusion();
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        modEventBus.addListener(RedstoneIoRegistries::onBuildCreativeTab);
    }

    private static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(ModRegistries.MAIN_TAB.getKey())) {
            event.accept(ELECTRICAL_REDSTONE_INPUT_ITEM.get());
            event.accept(ELECTRICAL_REDSTONE_OUTPUT_ITEM.get());
        }
    }

    public static void registerClient() {
        // Blocks use static forge:obj JSON models; no custom BER or MenuScreen needed.
    }
}
