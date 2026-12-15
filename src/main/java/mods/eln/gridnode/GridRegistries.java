package mods.eln.gridnode;

import mods.eln.ElnMod;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

/**
 * Isolated Forge {@link DeferredRegister} declarations for all 4 high-voltage grid poles/towers.
 */
public final class GridRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);

    public static final Map<GridPoleVariant, RegistryObject<Block>> POLE_BLOCKS =
            new EnumMap<>(GridPoleVariant.class);
    public static final Map<GridPoleVariant, RegistryObject<Item>> POLE_ITEMS =
            new EnumMap<>(GridPoleVariant.class);
    public static final Map<GridPoleVariant, RegistryObject<BlockEntityType<GridPoleBlockEntity>>> POLE_BLOCK_ENTITIES =
            new EnumMap<>(GridPoleVariant.class);

    static {
        for (GridPoleVariant variant : GridPoleVariant.values()) {
            RegistryObject<Block> block = BLOCKS.register(
                    variant.registryName(),
                    () -> new GridPoleBlock(variant, BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(3.0f, 6.0f)
                            .sound(variant == GridPoleVariant.TRANSMISSION_TOWER ? SoundType.METAL : SoundType.WOOD)
                            .noOcclusion())
            );
            POLE_BLOCKS.put(variant, block);

            RegistryObject<Item> item = ITEMS.register(
                    variant.registryName(),
                    () -> new BlockItem(block.get(), new Item.Properties())
            );
            POLE_ITEMS.put(variant, item);

            RegistryObject<BlockEntityType<GridPoleBlockEntity>> beType = BLOCK_ENTITIES.register(
                    variant.registryName(),
                    () -> BlockEntityType.Builder.of(GridPoleBlockEntity::new, block.get()).build(null)
            );
            POLE_BLOCK_ENTITIES.put(variant, beType);
        }
    }

    private GridRegistries() {
    }

    public static BlockEntityType<GridPoleBlockEntity> getBlockEntityType(GridPoleVariant variant) {
        return POLE_BLOCK_ENTITIES.get(variant).get();
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        for (GridPoleVariant variant : GridPoleVariant.values()) {
            event.registerBlockEntityRenderer(POLE_BLOCK_ENTITIES.get(variant).get(), GridPoleBlockEntityRenderer::new);
        }
    }
}
