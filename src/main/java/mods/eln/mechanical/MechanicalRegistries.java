package mods.eln.mechanical;

import mods.eln.ElnMod;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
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
 * Isolated Forge DeferredRegister declarations for the Mechanical module.
 */
public final class MechanicalRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> SIMPLE_SHAFT_BLOCK = BLOCKS.register(
            "simple_shaft",
            () -> new SimpleShaftBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.0f, 3.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> SIMPLE_SHAFT_ITEM = ITEMS.register(
            "simple_shaft",
            () -> new BlockItem(SIMPLE_SHAFT_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<SimpleShaftBlockEntity>> SIMPLE_SHAFT_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "simple_shaft",
                    () -> BlockEntityType.Builder.of(
                            SimpleShaftBlockEntity::new,
                            SIMPLE_SHAFT_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<Block> CRANKABLE_SHAFT_BLOCK = BLOCKS.register(
            "crankable_shaft",
            () -> new CrankableShaftBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0f, 3.0f)
                    .sound(SoundType.WOOD)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> CRANKABLE_SHAFT_ITEM = ITEMS.register(
            "crankable_shaft",
            () -> new BlockItem(CRANKABLE_SHAFT_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<CrankableShaftBlockEntity>> CRANKABLE_SHAFT_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "crankable_shaft",
                    () -> BlockEntityType.Builder.of(
                            CrankableShaftBlockEntity::new,
                            CRANKABLE_SHAFT_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<Block> MECHANICAL_GENERATOR_BLOCK = BLOCKS.register(
            "mechanical_generator",
            () -> new MechanicalGeneratorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0f, 5.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> MECHANICAL_GENERATOR_ITEM = ITEMS.register(
            "mechanical_generator",
            () -> new BlockItem(MECHANICAL_GENERATOR_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<MechanicalGeneratorBlockEntity>> MECHANICAL_GENERATOR_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "mechanical_generator",
                    () -> BlockEntityType.Builder.of(
                            MechanicalGeneratorBlockEntity::new,
                            MECHANICAL_GENERATOR_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<Block> CLUTCH_BLOCK = BLOCKS.register(
            "clutch",
            () -> new ClutchBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5f, 4.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> CLUTCH_ITEM = ITEMS.register(
            "clutch",
            () -> new BlockItem(CLUTCH_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<ClutchBlockEntity>> CLUTCH_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "clutch",
                    () -> BlockEntityType.Builder.of(ClutchBlockEntity::new, CLUTCH_BLOCK.get()).build(null)
            );

    public static final RegistryObject<Block> WIND_TURBINE_BLOCK = BLOCKS.register(
            "wind_turbine",
            () -> new WindTurbineBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.5f, 5.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> WIND_TURBINE_ITEM = ITEMS.register(
            "wind_turbine",
            () -> new BlockItem(WIND_TURBINE_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<WindTurbineBlockEntity>> WIND_TURBINE_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "wind_turbine",
                    () -> BlockEntityType.Builder.of(WindTurbineBlockEntity::new, WIND_TURBINE_BLOCK.get()).build(null)
            );

    public static final RegistryObject<Block> WATER_TURBINE_BLOCK = BLOCKS.register(
            "water_turbine",
            () -> new WaterTurbineBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(3.0f, 4.0f)
                    .sound(SoundType.WOOD)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> WATER_TURBINE_ITEM = ITEMS.register(
            "water_turbine",
            () -> new BlockItem(WATER_TURBINE_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<WaterTurbineBlockEntity>> WATER_TURBINE_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "water_turbine",
                    () -> BlockEntityType.Builder.of(WaterTurbineBlockEntity::new, WATER_TURBINE_BLOCK.get()).build(null)
            );

    private MechanicalRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
    }
}
