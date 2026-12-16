package mods.eln.machines;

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
 * Isolated Forge {@link DeferredRegister} declarations for all 8 basic processing machines
 * ({@code Macerator}, {@code Compressor}, {@code Plate Machine}, {@code Magnetizer} in 50V/200V)
 * and {@link MachineBoosterItem}.
 */
public final class MachineRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final Map<MachineVariant, RegistryObject<Block>> MACHINE_BLOCKS =
            new EnumMap<>(MachineVariant.class);
    public static final Map<MachineVariant, RegistryObject<Item>> MACHINE_ITEMS =
            new EnumMap<>(MachineVariant.class);
    public static final Map<MachineVariant, RegistryObject<BlockEntityType<ElectricalMachineBlockEntity>>> MACHINE_BLOCK_ENTITIES =
            new EnumMap<>(MachineVariant.class);

    static {
        for (MachineVariant variant : MachineVariant.values()) {
            RegistryObject<Block> block = BLOCKS.register(
                    variant.registryName(),
                    () -> new ElectricalMachineBlock(variant, BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(3.5f, 6.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion())
            );
            MACHINE_BLOCKS.put(variant, block);

            RegistryObject<Item> item = ITEMS.register(
                    variant.registryName(),
                    () -> new BlockItem(block.get(), new Item.Properties())
            );
            MACHINE_ITEMS.put(variant, item);

            RegistryObject<BlockEntityType<ElectricalMachineBlockEntity>> beType = BLOCK_ENTITIES.register(
                    variant.registryName(),
                    () -> BlockEntityType.Builder.of(ElectricalMachineBlockEntity::new, block.get()).build(null)
            );
            MACHINE_BLOCK_ENTITIES.put(variant, beType);
        }
    }

    public static final RegistryObject<Item> MACHINE_BOOSTER = ITEMS.register(
            "machine_booster",
            () -> new MachineBoosterItem(new Item.Properties().stacksTo(16))
    );

    public static final RegistryObject<MenuType<ElectricalMachineMenu>> ELECTRICAL_MACHINE_MENU =
            MENUS.register("electrical_machine", () -> IForgeMenuType.create(ElectricalMachineMenu::new));

    private MachineRegistries() {
    }

    public static BlockEntityType<ElectricalMachineBlockEntity> getBlockEntityType(MachineVariant variant) {
        return MACHINE_BLOCK_ENTITIES.get(variant).get();
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
    }

    public static void registerClient() {
        MenuScreens.register(ELECTRICAL_MACHINE_MENU.get(), ElectricalMachineScreen::new);
    }
}
