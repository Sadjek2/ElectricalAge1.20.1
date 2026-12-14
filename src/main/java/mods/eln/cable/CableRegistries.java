package mods.eln.cable;

import mods.eln.ElnMod;
import mods.eln.core.ModRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Isolated Forge {@link DeferredRegister} declarations and client color tinting
 * for high-voltage cables ({@code 200V}, {@code 800V}, {@code 3200V}).
 */
public final class CableRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> HV_CABLE_200V_BLOCK = registerCableBlock(HvCableTier.MV_200V);
    public static final RegistryObject<Block> HV_CABLE_800V_BLOCK = registerCableBlock(HvCableTier.HV_800V);
    public static final RegistryObject<Block> HV_CABLE_3200V_BLOCK = registerCableBlock(HvCableTier.VHV_3200V);

    public static final RegistryObject<Item> HV_CABLE_200V_ITEM = registerCableItem(HvCableTier.MV_200V, HV_CABLE_200V_BLOCK);
    public static final RegistryObject<Item> HV_CABLE_800V_ITEM = registerCableItem(HvCableTier.HV_800V, HV_CABLE_800V_BLOCK);
    public static final RegistryObject<Item> HV_CABLE_3200V_ITEM = registerCableItem(HvCableTier.VHV_3200V, HV_CABLE_3200V_BLOCK);

    public static final RegistryObject<BlockEntityType<HvCableBlockEntity>> HV_CABLE_200V_BLOCK_ENTITY =
            registerCableBlockEntity(HvCableTier.MV_200V, HV_CABLE_200V_BLOCK);
    public static final RegistryObject<BlockEntityType<HvCableBlockEntity>> HV_CABLE_800V_BLOCK_ENTITY =
            registerCableBlockEntity(HvCableTier.HV_800V, HV_CABLE_800V_BLOCK);
    public static final RegistryObject<BlockEntityType<HvCableBlockEntity>> HV_CABLE_3200V_BLOCK_ENTITY =
            registerCableBlockEntity(HvCableTier.VHV_3200V, HV_CABLE_3200V_BLOCK);

    private CableRegistries() {
    }

    private static RegistryObject<Block> registerCableBlock(HvCableTier tier) {
        return BLOCKS.register(
                tier.registryName(),
                () -> new HvCableBlock(tier, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.METAL)
                        .strength(1.0f, 3.0f)
                        .sound(SoundType.METAL)
                        .noOcclusion())
        );
    }

    private static RegistryObject<Item> registerCableItem(HvCableTier tier, RegistryObject<Block> block) {
        return ITEMS.register(
                tier.registryName(),
                () -> new BlockItem(block.get(), new Item.Properties())
        );
    }

    private static RegistryObject<BlockEntityType<HvCableBlockEntity>> registerCableBlockEntity(
            HvCableTier tier,
            RegistryObject<Block> block
    ) {
        return BLOCK_ENTITIES.register(
                tier.registryName(),
                () -> BlockEntityType.Builder.of(HvCableBlockEntity::new, block.get()).build(null)
        );
    }

    public static BlockEntityType<HvCableBlockEntity> getBlockEntityType(HvCableTier tier) {
        return switch (tier) {
            case MV_200V -> HV_CABLE_200V_BLOCK_ENTITY.get();
            case HV_800V -> HV_CABLE_800V_BLOCK_ENTITY.get();
            case VHV_3200V -> HV_CABLE_3200V_BLOCK_ENTITY.get();
        };
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        modEventBus.addListener(CableRegistries::addCreative);
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
            event.accept(HV_CABLE_200V_ITEM);
            event.accept(HV_CABLE_800V_ITEM);
            event.accept(HV_CABLE_3200V_ITEM);
        }
    }

    @Mod.EventBusSubscriber(modid = ElnMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ClientEvents {
        private ClientEvents() {
        }

        @SubscribeEvent
        public static void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
            event.register(
                    (state, level, pos, tintIndex) -> tintIndex == 0
                            ? HvCableTier.MV_200V.tintColorRgb()
                            : -1,
                    HV_CABLE_200V_BLOCK.get()
            );
            event.register(
                    (state, level, pos, tintIndex) -> tintIndex == 0
                            ? HvCableTier.HV_800V.tintColorRgb()
                            : -1,
                    HV_CABLE_800V_BLOCK.get()
            );
            event.register(
                    (state, level, pos, tintIndex) -> tintIndex == 0
                            ? HvCableTier.VHV_3200V.tintColorRgb()
                            : -1,
                    HV_CABLE_3200V_BLOCK.get()
            );
        }

        @SubscribeEvent
        public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
            event.register(
                    (stack, tintIndex) -> tintIndex == 0
                            ? HvCableTier.MV_200V.tintColorRgb()
                            : -1,
                    HV_CABLE_200V_ITEM.get()
            );
            event.register(
                    (stack, tintIndex) -> tintIndex == 0
                            ? HvCableTier.HV_800V.tintColorRgb()
                            : -1,
                    HV_CABLE_800V_ITEM.get()
            );
            event.register(
                    (stack, tintIndex) -> tintIndex == 0
                            ? HvCableTier.VHV_3200V.tintColorRgb()
                            : -1,
                    HV_CABLE_3200V_ITEM.get()
            );
        }
    }
}
