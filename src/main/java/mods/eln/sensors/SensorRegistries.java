package mods.eln.sensors;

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
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

/**
 * Isolated Forge {@link DeferredRegister} declarations for all 6 sensor blocks,
 * their items, {@link BlockEntityType}s, and {@link SensorMenu}.
 */
public final class SensorRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final Map<SensorVariant, RegistryObject<Block>> SENSOR_BLOCKS =
            new EnumMap<>(SensorVariant.class);
    public static final Map<SensorVariant, RegistryObject<Item>> SENSOR_ITEMS =
            new EnumMap<>(SensorVariant.class);
    public static final Map<SensorVariant, RegistryObject<BlockEntityType<SensorBlockEntity>>> SENSOR_BLOCK_ENTITIES =
            new EnumMap<>(SensorVariant.class);

    static {
        for (SensorVariant variant : SensorVariant.values()) {
            RegistryObject<Block> block = BLOCKS.register(
                    variant.registryName(),
                    () -> new SensorBlock(variant, BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(2.0f, 4.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion())
            );
            SENSOR_BLOCKS.put(variant, block);

            RegistryObject<Item> item = ITEMS.register(
                    variant.registryName(),
                    () -> new BlockItem(block.get(), new Item.Properties())
            );
            SENSOR_ITEMS.put(variant, item);

            RegistryObject<BlockEntityType<SensorBlockEntity>> beType = BLOCK_ENTITIES.register(
                    variant.registryName(),
                    () -> BlockEntityType.Builder.of(SensorBlockEntity::new, block.get()).build(null)
            );
            SENSOR_BLOCK_ENTITIES.put(variant, beType);
        }
    }

    public static final RegistryObject<MenuType<SensorMenu>> SENSOR_MENU =
            MENUS.register("sensor", () -> IForgeMenuType.create(SensorMenu::new));

    private SensorRegistries() {
    }

    public static BlockEntityType<SensorBlockEntity> getBlockEntityType(SensorVariant variant) {
        return SENSOR_BLOCK_ENTITIES.get(variant).get();
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
    }

    public static void registerClient() {
        MenuScreens.register(SENSOR_MENU.get(), SensorScreen::new);
    }
}
