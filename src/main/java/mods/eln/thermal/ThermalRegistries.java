package mods.eln.thermal;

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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Isolated Forge {@link DeferredRegister} declarations for the Thermal Generation module:
 * {@link ThermalCableBlock}, {@link HeatFurnaceBlock}, and {@link CombustionChamberItem}.
 */
public final class ThermalRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> THERMAL_CABLE_BLOCK = BLOCKS.register(
            "thermal_cable",
            () -> new ThermalCableBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(1.0f, 3.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> THERMAL_CABLE_ITEM = ITEMS.register(
            "thermal_cable",
            () -> new BlockItem(THERMAL_CABLE_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<ThermalCableBlockEntity>> THERMAL_CABLE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "thermal_cable",
                    () -> BlockEntityType.Builder.of(ThermalCableBlockEntity::new, THERMAL_CABLE_BLOCK.get()).build(null)
            );

    public static final RegistryObject<Block> HEAT_FURNACE_BLOCK = BLOCKS.register(
            "heat_furnace",
            () -> new HeatFurnaceBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(3.5f, 6.0f)
                    .sound(SoundType.STONE)
                    .lightLevel(state -> state.getValue(HeatFurnaceBlock.LIT) ? 13 : 0)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> HEAT_FURNACE_ITEM = ITEMS.register(
            "heat_furnace",
            () -> new BlockItem(HEAT_FURNACE_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<HeatFurnaceBlockEntity>> HEAT_FURNACE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "heat_furnace",
                    () -> BlockEntityType.Builder.of(HeatFurnaceBlockEntity::new, HEAT_FURNACE_BLOCK.get()).build(null)
            );

    public static final RegistryObject<MenuType<HeatFurnaceMenu>> HEAT_FURNACE_MENU =
            MENUS.register("heat_furnace", () -> IForgeMenuType.create(HeatFurnaceMenu::new));

    public static final RegistryObject<Item> COMBUSTION_CHAMBER_ITEM = ITEMS.register(
            "combustion_chamber",
            () -> new CombustionChamberItem(new Item.Properties())
    );

    public static final RegistryObject<Block> HEAT_TURBINE_50V_BLOCK = BLOCKS.register(
            HeatTurbineTier.LV_50V.registryName(),
            () -> new HeatTurbineBlock(HeatTurbineTier.LV_50V, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.5f, 6.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> HEAT_TURBINE_50V_ITEM = ITEMS.register(
            HeatTurbineTier.LV_50V.registryName(),
            () -> new BlockItem(HEAT_TURBINE_50V_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<HeatTurbineBlockEntity>> HEAT_TURBINE_50V_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    HeatTurbineTier.LV_50V.registryName(),
                    () -> BlockEntityType.Builder.of(
                            (pos, state) -> new HeatTurbineBlockEntity(HeatTurbineTier.LV_50V, pos, state),
                            HEAT_TURBINE_50V_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<Block> HEAT_TURBINE_200V_BLOCK = BLOCKS.register(
            HeatTurbineTier.MV_200V.registryName(),
            () -> new HeatTurbineBlock(HeatTurbineTier.MV_200V, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.5f, 6.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> HEAT_TURBINE_200V_ITEM = ITEMS.register(
            HeatTurbineTier.MV_200V.registryName(),
            () -> new BlockItem(HEAT_TURBINE_200V_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<HeatTurbineBlockEntity>> HEAT_TURBINE_200V_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    HeatTurbineTier.MV_200V.registryName(),
                    () -> BlockEntityType.Builder.of(
                            (pos, state) -> new HeatTurbineBlockEntity(HeatTurbineTier.MV_200V, pos, state),
                            HEAT_TURBINE_200V_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<Block> THERMAL_HEAT_EXCHANGER_BLOCK = BLOCKS.register(
            "thermal_heat_exchanger",
            () -> new ThermalHeatExchangerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.5f, 6.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> THERMAL_HEAT_EXCHANGER_ITEM = ITEMS.register(
            "thermal_heat_exchanger",
            () -> new BlockItem(THERMAL_HEAT_EXCHANGER_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<ThermalHeatExchangerBlockEntity>> THERMAL_HEAT_EXCHANGER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    "thermal_heat_exchanger",
                    () -> BlockEntityType.Builder.of(
                            ThermalHeatExchangerBlockEntity::new,
                            THERMAL_HEAT_EXCHANGER_BLOCK.get()
                    ).build(null)
            );

    private ThermalRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
    }

    public static void registerClient() {
        MenuScreens.register(HEAT_FURNACE_MENU.get(), HeatFurnaceScreen::new);
    }

    @Mod.EventBusSubscriber(modid = ElnMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ClientEvents {
        private ClientEvents() {
        }

        @SubscribeEvent
        public static void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
            event.register(
                    (state, level, pos, tintIndex) -> tintIndex == 0
                            ? ThermalCableCore.TINT_COLOR_RGB
                            : -1,
                    THERMAL_CABLE_BLOCK.get()
            );
        }
    }
}
