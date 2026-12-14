package mods.eln.fuse;

import mods.eln.ElnMod;
import mods.eln.core.ModRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Isolated Forge DeferredRegister declarations for the Electrical Fuse module.
 */
public final class FuseRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> ELECTRICAL_FUSE_HOLDER_BLOCK = BLOCKS.register(
            "electrical_fuse_holder",
            () -> new ElectricalFuseHolderBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.0f, 3.5f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> ELECTRICAL_FUSE_HOLDER_ITEM = ITEMS.register(
            "electrical_fuse_holder",
            () -> new BlockItem(ELECTRICAL_FUSE_HOLDER_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> ELECTRICAL_FUSE_10A_50V = ITEMS.register(
            "electrical_fuse_10a_50v",
            () -> new ElectricalFuseItem(FuseTier.FUSE_10A_50V, new Item.Properties())
    );

    public static final RegistryObject<Item> ELECTRICAL_FUSE_20A_50V = ITEMS.register(
            "electrical_fuse_20a_50v",
            () -> new ElectricalFuseItem(FuseTier.FUSE_20A_50V, new Item.Properties())
    );

    public static final RegistryObject<Item> ELECTRICAL_FUSE_25A_200V = ITEMS.register(
            "electrical_fuse_25a_200v",
            () -> new ElectricalFuseItem(FuseTier.FUSE_25A_200V, new Item.Properties())
    );

    public static final RegistryObject<Item> ELECTRICAL_FUSE_40A_800V = ITEMS.register(
            "electrical_fuse_40a_800v",
            () -> new ElectricalFuseItem(FuseTier.FUSE_40A_800V, new Item.Properties())
    );

    public static final RegistryObject<Item> BLOWN_ELECTRICAL_FUSE = ITEMS.register(
            "blown_electrical_fuse",
            () -> new BlownElectricalFuseItem(new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<ElectricalFuseHolderBlockEntity>> ELECTRICAL_FUSE_HOLDER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "electrical_fuse_holder",
                    () -> BlockEntityType.Builder.of(
                            ElectricalFuseHolderBlockEntity::new,
                            ELECTRICAL_FUSE_HOLDER_BLOCK.get()
                    ).build(null)
            );

    private FuseRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        modEventBus.addListener(FuseRegistries::addCreative);
    }

    /**
     * Creates an {@link ItemStack} representing either a blown fuse or an intact fuse of {@code tier}.
     */
    public static ItemStack createFuseStack(FuseTier tier, boolean blown) {
        if (blown) {
            return new ItemStack(BLOWN_ELECTRICAL_FUSE.get());
        }
        return switch (tier) {
            case FUSE_10A_50V -> new ItemStack(ELECTRICAL_FUSE_10A_50V.get());
            case FUSE_20A_50V -> new ItemStack(ELECTRICAL_FUSE_20A_50V.get());
            case FUSE_25A_200V -> new ItemStack(ELECTRICAL_FUSE_25A_200V.get());
            case FUSE_40A_800V -> new ItemStack(ELECTRICAL_FUSE_40A_800V.get());
        };
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
            event.accept(ELECTRICAL_FUSE_HOLDER_ITEM);
            event.accept(ELECTRICAL_FUSE_10A_50V);
            event.accept(ELECTRICAL_FUSE_20A_50V);
            event.accept(ELECTRICAL_FUSE_25A_200V);
            event.accept(ELECTRICAL_FUSE_40A_800V);
            event.accept(BLOWN_ELECTRICAL_FUSE);
        }
    }
}
