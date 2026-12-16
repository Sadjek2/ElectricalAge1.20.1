package mods.eln.mechanical;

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

/**
 * Isolated Forge DeferredRegister declarations for the Mechanical module.
 */
public final class MechanicalRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final RegistryObject<Block> SIMPLE_SHAFT_BLOCK = BLOCKS.register(
            "simple_shaft",
            () -> new SimpleShaftBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.0f, 3.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> SIMPLE_SHAFT_ITEM = ITEMS.register(
            "simple_shaft",
            () -> new BlockItem(SIMPLE_SHAFT_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<SimpleShaftBlockEntity>> SIMPLE_SHAFT_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "simple_shaft",
                    () -> BlockEntityType.Builder.of(
                            SimpleShaftBlockEntity::new,
                            SIMPLE_SHAFT_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<Block> CRANKABLE_SHAFT_BLOCK = BLOCKS.register(
            "crankable_shaft",
            () -> new CrankableShaftBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0f, 3.0f)
                    .sound(SoundType.WOOD)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> CRANKABLE_SHAFT_ITEM = ITEMS.register(
            "crankable_shaft",
            () -> new BlockItem(CRANKABLE_SHAFT_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<CrankableShaftBlockEntity>> CRANKABLE_SHAFT_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "crankable_shaft",
                    () -> BlockEntityType.Builder.of(
                            CrankableShaftBlockEntity::new,
                            CRANKABLE_SHAFT_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<Block> MECHANICAL_GENERATOR_BLOCK = BLOCKS.register(
            "mechanical_generator",
            () -> new MechanicalGeneratorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0f, 5.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> MECHANICAL_GENERATOR_ITEM = ITEMS.register(
            "mechanical_generator",
            () -> new BlockItem(MECHANICAL_GENERATOR_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<MechanicalGeneratorBlockEntity>> MECHANICAL_GENERATOR_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "mechanical_generator",
                    () -> BlockEntityType.Builder.of(
                            MechanicalGeneratorBlockEntity::new,
                            MECHANICAL_GENERATOR_BLOCK.get()
                    ).build(null)
            );

    public static final RegistryObject<Block> CLUTCH_BLOCK = BLOCKS.register(
            "clutch",
            () -> new ClutchBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5f, 4.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> CLUTCH_ITEM = ITEMS.register(
            "clutch",
            () -> new BlockItem(CLUTCH_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<ClutchBlockEntity>> CLUTCH_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "clutch",
                    () -> BlockEntityType.Builder.of(ClutchBlockEntity::new, CLUTCH_BLOCK.get()).build(null)
            );

    public static final RegistryObject<Block> WIND_TURBINE_BLOCK = BLOCKS.register(
            "wind_turbine",
            () -> new WindTurbineBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.5f, 5.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> WIND_TURBINE_ITEM = ITEMS.register(
            "wind_turbine",
            () -> new BlockItem(WIND_TURBINE_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<WindTurbineBlockEntity>> WIND_TURBINE_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "wind_turbine",
                    () -> BlockEntityType.Builder.of(WindTurbineBlockEntity::new, WIND_TURBINE_BLOCK.get()).build(null)
            );

    public static final RegistryObject<Block> WATER_TURBINE_BLOCK = BLOCKS.register(
            "water_turbine",
            () -> new WaterTurbineBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(3.0f, 4.0f)
                    .sound(SoundType.WOOD)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> WATER_TURBINE_ITEM = ITEMS.register(
            "water_turbine",
            () -> new BlockItem(WATER_TURBINE_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<WaterTurbineBlockEntity>> WATER_TURBINE_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "water_turbine",
                    () -> BlockEntityType.Builder.of(WaterTurbineBlockEntity::new, WATER_TURBINE_BLOCK.get()).build(null)
            );

    public static final RegistryObject<Block> JOINT_HUB_BLOCK = BLOCKS.register(
            "joint_hub",
            () -> new JointHubBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5f, 4.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> JOINT_HUB_ITEM = ITEMS.register(
            "joint_hub",
            () -> new BlockItem(JOINT_HUB_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<JointHubBlockEntity>> JOINT_HUB_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "joint_hub",
                    () -> BlockEntityType.Builder.of(JointHubBlockEntity::new, JOINT_HUB_BLOCK.get()).build(null)
            );

    public static final RegistryObject<Block> VERTICAL_HUB_BLOCK = BLOCKS.register(
            "vertical_hub",
            () -> new VerticalHubBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5f, 4.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> VERTICAL_HUB_ITEM = ITEMS.register(
            "vertical_hub",
            () -> new BlockItem(VERTICAL_HUB_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<VerticalHubBlockEntity>> VERTICAL_HUB_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "vertical_hub",
                    () -> BlockEntityType.Builder.of(VerticalHubBlockEntity::new, VERTICAL_HUB_BLOCK.get()).build(null)
            );

    public static final RegistryObject<Block> FLYWHEEL_BLOCK = BLOCKS.register(
            "flywheel",
            () -> new FlywheelBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0f, 5.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> FLYWHEEL_ITEM = ITEMS.register(
            "flywheel",
            () -> new BlockItem(FLYWHEEL_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<FlywheelBlockEntity>> FLYWHEEL_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "flywheel",
                    () -> BlockEntityType.Builder.of(FlywheelBlockEntity::new, FLYWHEEL_BLOCK.get()).build(null)
            );

    public static final RegistryObject<Block> ELECTRICAL_MOTOR_BLOCK = BLOCKS.register(
            "electrical_motor",
            () -> new ElectricalMotorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0f, 5.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> ELECTRICAL_MOTOR_ITEM = ITEMS.register(
            "electrical_motor",
            () -> new BlockItem(ELECTRICAL_MOTOR_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<ElectricalMotorBlockEntity>> ELECTRICAL_MOTOR_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "electrical_motor",
                    () -> BlockEntityType.Builder.of(ElectricalMotorBlockEntity::new, ELECTRICAL_MOTOR_BLOCK.get()).build(null)
            );

    public static final RegistryObject<Block> TACHOMETER_BLOCK = BLOCKS.register(
            "tachometer",
            () -> new TachometerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.0f, 3.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> TACHOMETER_ITEM = ITEMS.register(
            "tachometer",
            () -> new BlockItem(TACHOMETER_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<TachometerBlockEntity>> TACHOMETER_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "tachometer",
                    () -> BlockEntityType.Builder.of(TachometerBlockEntity::new, TACHOMETER_BLOCK.get()).build(null)
            );

    public static final RegistryObject<MenuType<TachometerMenu>> TACHOMETER_MENU =
            MENUS.register("tachometer", () -> IForgeMenuType.create(TachometerMenu::new));

    public static final RegistryObject<Block> ROLLING_SHAFT_MACHINE_BLOCK = BLOCKS.register(
            "rolling_shaft_machine",
            () -> new RollingShaftMachineBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0f, 5.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> ROLLING_SHAFT_MACHINE_ITEM = ITEMS.register(
            "rolling_shaft_machine",
            () -> new BlockItem(ROLLING_SHAFT_MACHINE_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<RollingShaftMachineBlockEntity>> ROLLING_SHAFT_MACHINE_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "rolling_shaft_machine",
                    () -> BlockEntityType.Builder.of(RollingShaftMachineBlockEntity::new, ROLLING_SHAFT_MACHINE_BLOCK.get()).build(null)
            );

    public static final RegistryObject<MenuType<RollingShaftMachineMenu>> ROLLING_SHAFT_MACHINE_MENU =
            MENUS.register("rolling_shaft_machine", () -> IForgeMenuType.create(RollingShaftMachineMenu::new));

    private MechanicalRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
        MENUS.register(modEventBus);
        TachometerNetwork.register();
    }

    public static void registerClient() {
        MenuScreens.register(TACHOMETER_MENU.get(), TachometerScreen::new);
        MenuScreens.register(ROLLING_SHAFT_MACHINE_MENU.get(), RollingShaftMachineScreen::new);
    }
}
