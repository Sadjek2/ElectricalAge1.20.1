package mods.eln.advanced;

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

import java.util.EnumMap;
import java.util.Map;

/**
 * Isolated Forge {@link DeferredRegister} declarations for {@code mods.eln.advanced} (#27).
 */
public final class AdvancedRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);

    // --- Materials ---
    public static final RegistryObject<Block> ARC_CLAY_BLOCK = BLOCKS.register("arc_clay_block",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.CLAY).strength(2.0f, 4.0f).sound(SoundType.STONE)));
    public static final RegistryObject<Item> ARC_CLAY_BLOCK_ITEM = ITEMS.register("arc_clay_block",
            () -> new BlockItem(ARC_CLAY_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> ARC_METAL_BLOCK = BLOCKS.register("arc_metal_block",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 8.0f).sound(SoundType.METAL)));
    public static final RegistryObject<Item> ARC_METAL_BLOCK_ITEM = ITEMS.register("arc_metal_block",
            () -> new BlockItem(ARC_METAL_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Item> ARC_CLAY_INGOT = ITEMS.register("arc_clay_ingot",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ARC_METAL_INGOT = ITEMS.register("arc_metal_ingot",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TREE_RESIN = ITEMS.register("tree_resin",
            () -> new Item(new Item.Properties()));

    // --- Advanced machines & special blocks ---
    public static final RegistryObject<Block> ARC_FURNACE_BLOCK = BLOCKS.register("arc_furnace_800v",
            () -> new ArcFurnaceBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 6.0f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> ARC_FURNACE_ITEM = ITEMS.register("arc_furnace_800v",
            () -> new BlockItem(ARC_FURNACE_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<ArcFurnaceBlockEntity>> ARC_FURNACE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("arc_furnace_800v", () -> BlockEntityType.Builder.of(ArcFurnaceBlockEntity::new, ARC_FURNACE_BLOCK.get()).build(null));

    public static final RegistryObject<Block> FABRICATOR_BLOCK = BLOCKS.register("fabricator",
            () -> new FabricatorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6.0f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> FABRICATOR_ITEM = ITEMS.register("fabricator",
            () -> new BlockItem(FABRICATOR_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<FabricatorBlockEntity>> FABRICATOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("fabricator", () -> BlockEntityType.Builder.of(FabricatorBlockEntity::new, FABRICATOR_BLOCK.get()).build(null));

    public static final RegistryObject<Block> AUTO_MINER_BLOCK = BLOCKS.register("auto_miner",
            () -> new AutoMinerBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 6.0f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> AUTO_MINER_ITEM = ITEMS.register("auto_miner",
            () -> new BlockItem(AUTO_MINER_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<AutoMinerBlockEntity>> AUTO_MINER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("auto_miner", () -> BlockEntityType.Builder.of(AutoMinerBlockEntity::new, AUTO_MINER_BLOCK.get()).build(null));

    public static final RegistryObject<Block> EGG_INCUBATOR_BLOCK = BLOCKS.register("egg_incubator",
            () -> new EggIncubatorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5f, 5.0f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> EGG_INCUBATOR_ITEM = ITEMS.register("egg_incubator",
            () -> new BlockItem(EGG_INCUBATOR_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<EggIncubatorBlockEntity>> EGG_INCUBATOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("egg_incubator", () -> BlockEntityType.Builder.of(EggIncubatorBlockEntity::new, EGG_INCUBATOR_BLOCK.get()).build(null));

    public static final RegistryObject<Block> TREE_RESIN_COLLECTOR_BLOCK = BLOCKS.register("tree_resin_collector",
            () -> new TreeResinCollectorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 4.0f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> TREE_RESIN_COLLECTOR_ITEM = ITEMS.register("tree_resin_collector",
            () -> new BlockItem(TREE_RESIN_COLLECTOR_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<TreeResinCollectorBlockEntity>> TREE_RESIN_COLLECTOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("tree_resin_collector", () -> BlockEntityType.Builder.of(TreeResinCollectorBlockEntity::new, TREE_RESIN_COLLECTOR_BLOCK.get()).build(null));

    public static final RegistryObject<Block> TURRET_BLOCK = BLOCKS.register("defence_turret_800v",
            () -> new TurretBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0f, 8.0f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> TURRET_ITEM = ITEMS.register("defence_turret_800v",
            () -> new BlockItem(TURRET_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<TurretBlockEntity>> TURRET_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("defence_turret_800v", () -> BlockEntityType.Builder.of(TurretBlockEntity::new, TURRET_BLOCK.get()).build(null));

    public static final RegistryObject<Block> TELEPORTER_BLOCK = BLOCKS.register("teleporter",
            () -> new TeleporterBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0f, 8.0f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> TELEPORTER_ITEM = ITEMS.register("teleporter",
            () -> new BlockItem(TELEPORTER_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<TeleporterBlockEntity>> TELEPORTER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("teleporter", () -> BlockEntityType.Builder.of(TeleporterBlockEntity::new, TELEPORTER_BLOCK.get()).build(null));

    // --- Floodlights & Festive decorative lighting ---
    public static final Map<FloodlightCore.LightSpec, RegistryObject<Block>> LIGHT_BLOCKS =
            new EnumMap<>(FloodlightCore.LightSpec.class);
    public static final Map<FloodlightCore.LightSpec, RegistryObject<Item>> LIGHT_ITEMS =
            new EnumMap<>(FloodlightCore.LightSpec.class);
    public static final Map<FloodlightCore.LightSpec, RegistryObject<BlockEntityType<FloodlightBlockEntity>>> LIGHT_BLOCK_ENTITIES =
            new EnumMap<>(FloodlightCore.LightSpec.class);

    static {
        for (FloodlightCore.LightSpec spec : FloodlightCore.LightSpec.values()) {
            RegistryObject<Block> block = BLOCKS.register(spec.id(),
                    () -> new FloodlightBlock(spec, BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(2.0f, 4.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()));
            LIGHT_BLOCKS.put(spec, block);

            RegistryObject<Item> item = ITEMS.register(spec.id(),
                    () -> new BlockItem(block.get(), new Item.Properties()));
            LIGHT_ITEMS.put(spec, item);

            RegistryObject<BlockEntityType<FloodlightBlockEntity>> be = BLOCK_ENTITIES.register(spec.id(),
                    () -> BlockEntityType.Builder.of(FloodlightBlockEntity::new, block.get()).build(null));
            LIGHT_BLOCK_ENTITIES.put(spec, be);
        }
    }

    private AdvancedRegistries() {
    }

    public static BlockEntityType<FloodlightBlockEntity> getLightBlockEntityType(FloodlightCore.LightSpec spec) {
        return LIGHT_BLOCK_ENTITIES.get(spec).get();
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
    }
}
