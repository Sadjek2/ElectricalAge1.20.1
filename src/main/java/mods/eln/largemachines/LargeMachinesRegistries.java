package mods.eln.largemachines;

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
 * Isolated Forge {@link DeferredRegister} declarations for {@code mods.eln.largemachines} (#28).
 */
public final class LargeMachinesRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> GRID_SWITCH_BLOCK = BLOCKS.register("grid_switch",
            () -> new GridSwitchBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 6.0f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> GRID_SWITCH_ITEM = ITEMS.register("grid_switch",
            () -> new BlockItem(GRID_SWITCH_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<GridSwitchBlockEntity>> GRID_SWITCH_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("grid_switch", () -> BlockEntityType.Builder.of(GridSwitchBlockEntity::new, GRID_SWITCH_BLOCK.get()).build(null));

    public static final RegistryObject<Block> GRID_TRANSFORMER_BLOCK = BLOCKS.register("grid_transformer",
            () -> new GridTransformerBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0f, 8.0f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> GRID_TRANSFORMER_ITEM = ITEMS.register("grid_transformer",
            () -> new BlockItem(GRID_TRANSFORMER_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<GridTransformerBlockEntity>> GRID_TRANSFORMER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("grid_transformer", () -> BlockEntityType.Builder.of(GridTransformerBlockEntity::new, GRID_TRANSFORMER_BLOCK.get()).build(null));

    public static final RegistryObject<Block> LARGE_WIND_TURBINE_BLOCK = BLOCKS.register("large_wind_turbine",
            () -> new LargeWindTurbineBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0f, 8.0f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> LARGE_WIND_TURBINE_ITEM = ITEMS.register("large_wind_turbine",
            () -> new BlockItem(LARGE_WIND_TURBINE_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<LargeWindTurbineBlockEntity>> LARGE_WIND_TURBINE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("large_wind_turbine", () -> BlockEntityType.Builder.of(LargeWindTurbineBlockEntity::new, LARGE_WIND_TURBINE_BLOCK.get()).build(null));

    public static final RegistryObject<Block> LARGE_SHAFT_MOTOR_BLOCK = BLOCKS.register("large_shaft_motor",
            () -> new LargeShaftMotorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0f, 8.0f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> LARGE_SHAFT_MOTOR_ITEM = ITEMS.register("large_shaft_motor",
            () -> new BlockItem(LARGE_SHAFT_MOTOR_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<LargeShaftMotorBlockEntity>> LARGE_SHAFT_MOTOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("large_shaft_motor", () -> BlockEntityType.Builder.of(LargeShaftMotorBlockEntity::new, LARGE_SHAFT_MOTOR_BLOCK.get()).build(null));

    public static final Map<LargeTurbineCore.Kind, RegistryObject<Block>> TURBINE_BLOCKS =
            new EnumMap<>(LargeTurbineCore.Kind.class);
    public static final Map<LargeTurbineCore.Kind, RegistryObject<Item>> TURBINE_ITEMS =
            new EnumMap<>(LargeTurbineCore.Kind.class);
    public static final Map<LargeTurbineCore.Kind, RegistryObject<BlockEntityType<LargeTurbineBlockEntity>>> TURBINE_BLOCK_ENTITIES =
            new EnumMap<>(LargeTurbineCore.Kind.class);

    static {
        for (LargeTurbineCore.Kind kind : LargeTurbineCore.Kind.values()) {
            RegistryObject<Block> block = BLOCKS.register(kind.id(),
                    () -> new LargeTurbineBlock(kind, BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(4.0f, 8.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()));
            TURBINE_BLOCKS.put(kind, block);

            RegistryObject<Item> item = ITEMS.register(kind.id(),
                    () -> new BlockItem(block.get(), new Item.Properties()));
            TURBINE_ITEMS.put(kind, item);

            RegistryObject<BlockEntityType<LargeTurbineBlockEntity>> be = BLOCK_ENTITIES.register(kind.id(),
                    () -> BlockEntityType.Builder.of(LargeTurbineBlockEntity::new, block.get()).build(null));
            TURBINE_BLOCK_ENTITIES.put(kind, be);
        }
    }

    private LargeMachinesRegistries() {
    }

    public static BlockEntityType<LargeTurbineBlockEntity> getTurbineBlockEntityType(LargeTurbineCore.Kind kind) {
        return TURBINE_BLOCK_ENTITIES.get(kind).get();
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
    }
}
