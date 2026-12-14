package mods.eln.cooling;

import mods.eln.ElnMod;
import mods.eln.core.ModRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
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
 * Isolated Forge DeferredRegister declarations for the cooling module
 * (passive and active thermal dissipators).
 */
public final class CoolingRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> PASSIVE_THERMAL_DISSIPATOR_BLOCK = BLOCKS.register(
            "thermal_dissipator_passive",
            () -> new ThermalDissipatorBlock(
                    ThermalDissipatorCore.Mode.PASSIVE,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(2.5f, 4.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()
            )
    );

    public static final RegistryObject<Item> PASSIVE_THERMAL_DISSIPATOR_ITEM = ITEMS.register(
            "thermal_dissipator_passive",
            () -> new BlockItem(PASSIVE_THERMAL_DISSIPATOR_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<ThermalDissipatorBlockEntity>> PASSIVE_THERMAL_DISSIPATOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "thermal_dissipator_passive",
                    () -> BlockEntityType.Builder.of(
                            (pos, state) -> new ThermalDissipatorBlockEntity(
                                    ThermalDissipatorCore.Mode.PASSIVE, pos, state),
                            PASSIVE_THERMAL_DISSIPATOR_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<Block> ACTIVE_THERMAL_DISSIPATOR_BLOCK = BLOCKS.register(
            "thermal_dissipator_active",
            () -> new ThermalDissipatorBlock(
                    ThermalDissipatorCore.Mode.ACTIVE,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(2.5f, 4.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()
            )
    );

    public static final RegistryObject<Item> ACTIVE_THERMAL_DISSIPATOR_ITEM = ITEMS.register(
            "thermal_dissipator_active",
            () -> new BlockItem(ACTIVE_THERMAL_DISSIPATOR_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<ThermalDissipatorBlockEntity>> ACTIVE_THERMAL_DISSIPATOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "thermal_dissipator_active",
                    () -> BlockEntityType.Builder.of(
                            (pos, state) -> new ThermalDissipatorBlockEntity(
                                    ThermalDissipatorCore.Mode.ACTIVE, pos, state),
                            ACTIVE_THERMAL_DISSIPATOR_BLOCK.get()
                    ).build(null)
            );

    private CoolingRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        modEventBus.addListener(CoolingRegistries::addCreative);
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
            event.accept(PASSIVE_THERMAL_DISSIPATOR_ITEM);
            event.accept(ACTIVE_THERMAL_DISSIPATOR_ITEM);
        }
    }
}
