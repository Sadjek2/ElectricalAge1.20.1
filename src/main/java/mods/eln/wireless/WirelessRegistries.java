package mods.eln.wireless;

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
 * Isolated Forge {@link DeferredRegister} declarations for {@code mods.eln.wireless} (#29c).
 */
public final class WirelessRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);

    public static final Map<WirelessDeviceType, RegistryObject<Block>> BLOCKS_MAP =
            new EnumMap<>(WirelessDeviceType.class);
    public static final Map<WirelessDeviceType, RegistryObject<Item>> ITEMS_MAP =
            new EnumMap<>(WirelessDeviceType.class);
    public static final Map<WirelessDeviceType, RegistryObject<BlockEntityType<WirelessDeviceBlockEntity>>> BE_MAP =
            new EnumMap<>(WirelessDeviceType.class);

    static {
        for (WirelessDeviceType type : WirelessDeviceType.values()) {
            RegistryObject<Block> block = BLOCKS.register(type.getId(),
                    () -> new WirelessDeviceBlock(type, BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(2.0f, 3.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()));
            BLOCKS_MAP.put(type, block);

            ITEMS_MAP.put(type, ITEMS.register(type.getId(),
                    () -> new BlockItem(block.get(), new Item.Properties())));

            if (type != WirelessDeviceType.WIRELESS_ANTENNA) {
                BE_MAP.put(type, BLOCK_ENTITIES.register(type.getId(),
                        () -> BlockEntityType.Builder.of(WirelessDeviceBlockEntity::new, block.get()).build(null)));
            }
        }
    }

    private WirelessRegistries() {
    }

    public static BlockEntityType<WirelessDeviceBlockEntity> getBlockEntityType(WirelessDeviceType type) {
        return BE_MAP.get(type).get();
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
    }
}
