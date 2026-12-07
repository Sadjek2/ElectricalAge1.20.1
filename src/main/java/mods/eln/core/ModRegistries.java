package mods.eln.core;

import mods.eln.ElnMod;
import mods.eln.blocks.CopperCableBlock;
import mods.eln.blocks.DcGeneratorBlock;
import mods.eln.blocks.FuelGeneratorBlock;
import mods.eln.blocks.LampBlock;
import mods.eln.blocks.SwitchBlock;
import mods.eln.blocks.TestCapacitorBlock;
import mods.eln.blocks.TestTransformerBlock;
import mods.eln.items.MultimeterItem;
import mods.eln.menu.DcGeneratorMenu;
import mods.eln.menu.FuelGeneratorMenu;
import mods.eln.node.ElnNodeBlockEntity;
import mods.eln.node.FuelGeneratorBlockEntity;
import mods.eln.sim.FuelGeneratorLogic;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<MenuType<FuelGeneratorMenu>> FUEL_GENERATOR_MENU = MENUS.register(
            "fuel_generator",
            () -> IForgeMenuType.create(FuelGeneratorMenu::new)
    );

    public static final RegistryObject<MenuType<DcGeneratorMenu>> DC_GENERATOR_MENU = MENUS.register(
            "dc_generator",
            () -> IForgeMenuType.create(DcGeneratorMenu::new)
    );

    public static final RegistryObject<SoundEvent> FUEL_GENERATOR_SOUND = SOUND_EVENTS.register(
            "fuel_generator",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ElnMod.MOD_ID, "fuel_generator"))
    );

    public static final RegistryObject<Block> FUEL_GENERATOR_50V_BLOCK = BLOCKS.register(
            "fuel_generator_50v",
            () -> new FuelGeneratorBlock(
                    FuelGeneratorLogic.Tier.LV_50V,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(3.5f, 6.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()
            )
    );

    public static final RegistryObject<Block> FUEL_GENERATOR_200V_BLOCK = BLOCKS.register(
            "fuel_generator_200v",
            () -> new FuelGeneratorBlock(
                    FuelGeneratorLogic.Tier.MV_200V,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(4.0f, 7.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()
            )
    );

    public static final RegistryObject<Block> DC_GENERATOR_BLOCK = BLOCKS.register(
            "dc_generator",
            () -> new DcGeneratorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0f, 5.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Block> COPPER_CABLE_BLOCK = BLOCKS.register(
            "copper_cable",
            () -> new CopperCableBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(1.0f, 2.0f)
                    .sound(SoundType.COPPER)
                    .noOcclusion())
    );

    public static final RegistryObject<Block> SWITCH_BLOCK = BLOCKS.register(
            "switch_block",
            () -> new SwitchBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.0f, 3.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Block> LAMP_BLOCK = BLOCKS.register(
            "lamp",
            () -> new LampBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_YELLOW)
                    .strength(1.5f, 2.0f)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(LampBlock.LIGHT_LEVEL)))
    );

    public static final RegistryObject<Block> TEST_TRANSFORMER_BLOCK = BLOCKS.register(
            "test_transformer",
            () -> new TestTransformerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0f, 5.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Block> TEST_CAPACITOR_BLOCK = BLOCKS.register(
            "test_capacitor",
            () -> new TestCapacitorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5f, 4.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> FUEL_GENERATOR_50V_ITEM = ITEMS.register(
            "fuel_generator_50v",
            () -> new BlockItem(FUEL_GENERATOR_50V_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> FUEL_GENERATOR_200V_ITEM = ITEMS.register(
            "fuel_generator_200v",
            () -> new BlockItem(FUEL_GENERATOR_200V_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> DC_GENERATOR_ITEM = ITEMS.register(
            "dc_generator",
            () -> new BlockItem(DC_GENERATOR_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> COPPER_CABLE_ITEM = ITEMS.register(
            "copper_cable",
            () -> new BlockItem(COPPER_CABLE_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> SWITCH_ITEM = ITEMS.register(
            "switch_block",
            () -> new BlockItem(SWITCH_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> LAMP_ITEM = ITEMS.register(
            "lamp",
            () -> new BlockItem(LAMP_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> TEST_TRANSFORMER_ITEM = ITEMS.register(
            "test_transformer",
            () -> new BlockItem(TEST_TRANSFORMER_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> TEST_CAPACITOR_ITEM = ITEMS.register(
            "test_capacitor",
            () -> new BlockItem(TEST_CAPACITOR_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> MULTIMETER = ITEMS.register(
            "multimeter",
            () -> new MultimeterItem(new Item.Properties().stacksTo(1))
    );

    public static final RegistryObject<BlockEntityType<ElnNodeBlockEntity>> NODE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "node",
                    () -> BlockEntityType.Builder.of(
                            ElnNodeBlockEntity::new,
                            DC_GENERATOR_BLOCK.get(),
                            COPPER_CABLE_BLOCK.get(),
                            SWITCH_BLOCK.get(),
                            LAMP_BLOCK.get(),
                            TEST_TRANSFORMER_BLOCK.get(),
                            TEST_CAPACITOR_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<BlockEntityType<FuelGeneratorBlockEntity>> FUEL_GENERATOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "fuel_generator",
                    () -> BlockEntityType.Builder.of(
                            FuelGeneratorBlockEntity::new,
                            FUEL_GENERATOR_50V_BLOCK.get(),
                            FUEL_GENERATOR_200V_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<CreativeModeTab> MAIN_TAB = CREATIVE_MODE_TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.eln"))
                    .icon(() -> new ItemStack(MULTIMETER.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(MULTIMETER.get());
                        output.accept(FUEL_GENERATOR_50V_ITEM.get());
                        output.accept(FUEL_GENERATOR_200V_ITEM.get());
                        output.accept(DC_GENERATOR_ITEM.get());
                        output.accept(COPPER_CABLE_ITEM.get());
                        output.accept(SWITCH_ITEM.get());
                        output.accept(LAMP_ITEM.get());
                        output.accept(TEST_TRANSFORMER_ITEM.get());
                        output.accept(TEST_CAPACITOR_ITEM.get());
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
        SOUND_EVENTS.register(modEventBus);
        MENUS.register(modEventBus);
    }
}
