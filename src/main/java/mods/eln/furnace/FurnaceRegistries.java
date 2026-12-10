package mods.eln.furnace;

import mods.eln.ElnMod;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

/**
 * Isolated Forge registries for the Electrical Furnace module.
 * <p>
 * Coordinator hook:
 * - In {@code ElnMod} constructor: {@code FurnaceRegistries.register(modEventBus);}
 * - In {@code ClientModEvents.onClientSetup}: {@code event.enqueueWork(FurnaceRegistries::registerClient);}
 */
public final class FurnaceRegistries {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> ELECTRICAL_FURNACE_BLOCK = BLOCKS.register("electrical_furnace",
            () -> new ElectricalFurnaceBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.5f, 6.0f)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(ElectricalFurnaceBlock.LIT) ? 13 : 0)
                    .noOcclusion()));

    public static final RegistryObject<Item> ELECTRICAL_FURNACE_ITEM = ITEMS.register("electrical_furnace",
            () -> new BlockItem(ELECTRICAL_FURNACE_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<BlockEntityType<ElectricalFurnaceBlockEntity>> ELECTRICAL_FURNACE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("electrical_furnace", () ->
                    BlockEntityType.Builder.of(ElectricalFurnaceBlockEntity::new, ELECTRICAL_FURNACE_BLOCK.get())
                            .build(null));

    public static final RegistryObject<MenuType<ElectricalFurnaceMenu>> ELECTRICAL_FURNACE_MENU =
            MENUS.register("electrical_furnace", () -> IForgeMenuType.create(ElectricalFurnaceMenu::new));

    public static final Map<HeatingElementSpec, RegistryObject<Item>> HEATING_ELEMENTS =
            new EnumMap<>(HeatingElementSpec.class);

    static {
        for (HeatingElementSpec spec : HeatingElementSpec.values()) {
            HEATING_ELEMENTS.put(spec, ITEMS.register(
                    "electrical_furnace_" + spec.idSuffix,
                    () -> new HeatingElementItem(spec, new Item.Properties())
            ));
        }
    }

    public static final RegistryObject<Item> THERMAL_INSULATION_ITEM = ITEMS.register(
            "electrical_furnace_thermal_insulation",
            () -> new ThermalInsulationItem(0.5, 500.0, new Item.Properties()));

    public static final RegistryObject<Item> REGULATOR_ON_OFF_1_ITEM = ITEMS.register(
            "electrical_furnace_regulator_on_off_1",
            () -> new RegulatorItem(RegulatorSpec.ON_OFF_1, new Item.Properties()));

    public static final RegistryObject<Item> REGULATOR_ON_OFF_10_ITEM = ITEMS.register(
            "electrical_furnace_regulator_on_off_10",
            () -> new RegulatorItem(RegulatorSpec.ON_OFF_10, new Item.Properties()));

    public static final RegistryObject<Item> REGULATOR_ANALOG_ITEM = ITEMS.register(
            "electrical_furnace_regulator_analog",
            () -> new RegulatorItem(RegulatorSpec.ANALOG, new Item.Properties()));

    private FurnaceRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        modEventBus.addListener(FurnaceRegistries::addCreativeTabItems);
        FurnaceNetwork.register();
    }

    public static void registerClient() {
        MenuScreens.register(ELECTRICAL_FURNACE_MENU.get(), ElectricalFurnaceScreen::new);
    }

    private static void addCreativeTabItems(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS || event.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
            event.accept(ELECTRICAL_FURNACE_ITEM.get());
        }
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS || event.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
            for (RegistryObject<Item> item : HEATING_ELEMENTS.values()) {
                event.accept(item.get());
            }
            event.accept(THERMAL_INSULATION_ITEM.get());
            event.accept(REGULATOR_ON_OFF_1_ITEM.get());
            event.accept(REGULATOR_ON_OFF_10_ITEM.get());
            event.accept(REGULATOR_ANALOG_ITEM.get());
        }
    }
}
