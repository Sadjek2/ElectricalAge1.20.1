package mods.eln.core;

import mods.eln.ElnMod;
import mods.eln.blocks.TestCableBlock;
import mods.eln.items.MultimeterItem;
import mods.eln.node.ElnNodeBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Central Forge DeferredRegister declarations for ElectricalAge 1.20.1.
 */
public final class ModRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ElnMod.MOD_ID);

    public static final RegistryObject<Block> TEST_CABLE_BLOCK = BLOCKS.register(
            "test_cable",
            () -> new TestCableBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.0f, 3.0f)
                    .sound(SoundType.METAL))
    );

    public static final RegistryObject<Item> TEST_CABLE_ITEM = ITEMS.register(
            "test_cable",
            () -> new BlockItem(TEST_CABLE_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> MULTIMETER = ITEMS.register(
            "multimeter",
            () -> new MultimeterItem(new Item.Properties().stacksTo(1))
    );

    public static final RegistryObject<BlockEntityType<ElnNodeBlockEntity>> NODE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "node",
                    () -> BlockEntityType.Builder.of(ElnNodeBlockEntity::new, TEST_CABLE_BLOCK.get()).build(null)
            );

    public static final RegistryObject<CreativeModeTab> MAIN_TAB = CREATIVE_MODE_TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.eln"))
                    .icon(() -> new ItemStack(MULTIMETER.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(MULTIMETER.get());
                        output.accept(TEST_CABLE_ITEM.get());
                    })
                    .build()
    );

    private ModRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);
    }
}
