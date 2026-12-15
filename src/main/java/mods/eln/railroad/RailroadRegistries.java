package mods.eln.railroad;

import mods.eln.ElnMod;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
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
 * Isolated Forge DeferredRegister declarations for the Railroad module.
 */
public final class RailroadRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> UNDER_TRACK_POWER_BLOCK = BLOCKS.register(
            "under_track_power",
            () -> new UnderTrackPowerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5f, 4.0f)
                    .sound(SoundType.METAL))
    );

    public static final RegistryObject<Item> UNDER_TRACK_POWER_ITEM = ITEMS.register(
            "under_track_power",
            () -> new BlockItem(UNDER_TRACK_POWER_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<UnderTrackPowerBlockEntity>> UNDER_TRACK_POWER_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "under_track_power",
                    () -> BlockEntityType.Builder.of(UnderTrackPowerBlockEntity::new, UNDER_TRACK_POWER_BLOCK.get()).build(null)
            );

    public static final RegistryObject<Block> OVERHEAD_LINES_BLOCK = BLOCKS.register(
            "overhead_lines",
            () -> new OverheadLinesBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5f, 4.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> OVERHEAD_LINES_ITEM = ITEMS.register(
            "overhead_lines",
            () -> new BlockItem(OVERHEAD_LINES_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<OverheadLinesBlockEntity>> OVERHEAD_LINES_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "overhead_lines",
                    () -> BlockEntityType.Builder.of(OverheadLinesBlockEntity::new, OVERHEAD_LINES_BLOCK.get()).build(null)
            );

    public static final RegistryObject<EntityType<ElectricMinecartEntity>> ELECTRIC_MINECART_ENTITY =
            ENTITY_TYPES.register(
                    "electric_minecart",
                    () -> EntityType.Builder.<ElectricMinecartEntity>of(ElectricMinecartEntity::new, MobCategory.MISC)
                            .sized(0.98f, 0.7f)
                            .clientTrackingRange(8)
                            .build("electric_minecart")
            );

    public static final RegistryObject<Item> ELECTRIC_MINECART_ITEM = ITEMS.register(
            "electric_minecart",
            () -> new ElectricMinecartItem(new Item.Properties().stacksTo(1))
    );

    private RailroadRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);
    }
}
