package mods.eln.passives;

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
 * Isolated Forge {@link DeferredRegister} declarations for {@code mods.eln.passives}.
 */
public final class PassivesRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);

    public static final Map<PassiveDeviceType, RegistryObject<Block>> BLOCKS_MAP =
            new EnumMap<>(PassiveDeviceType.class);
    public static final Map<PassiveDeviceType, RegistryObject<Item>> ITEMS_MAP =
            new EnumMap<>(PassiveDeviceType.class);
    public static final Map<PassiveDeviceType, RegistryObject<BlockEntityType<PassiveDeviceBlockEntity>>> BE_MAP =
            new EnumMap<>(PassiveDeviceType.class);

    static {
        for (PassiveDeviceType type : PassiveDeviceType.values()) {
            RegistryObject<Block> block = BLOCKS.register(type.getId(),
                    () -> new PassiveDeviceBlock(type, BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL).strength(2.0f, 4.0f).sound(SoundType.METAL).noOcclusion()));
            RegistryObject<Item> item = ITEMS.register(type.getId(),
                    () -> new BlockItem(block.get(), new Item.Properties()));
            RegistryObject<BlockEntityType<PassiveDeviceBlockEntity>> be = BLOCK_ENTITIES.register(type.getId(),
                    () -> BlockEntityType.Builder.of(PassiveDeviceBlockEntity::new, block.get()).build(null));
            BLOCKS_MAP.put(type, block);
            ITEMS_MAP.put(type, item);
            BE_MAP.put(type, be);
        }
    }

    private PassivesRegistries() {
    }

    public static BlockEntityType<PassiveDeviceBlockEntity> getBlockEntityType(PassiveDeviceType type) {
        return BE_MAP.get(type).get();
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
    }
}
