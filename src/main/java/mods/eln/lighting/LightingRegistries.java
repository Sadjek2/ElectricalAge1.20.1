package mods.eln.lighting;

import mods.eln.ElnMod;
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
 * Isolated Forge DeferredRegister declarations for Lighting ({@code LampSocket} variants, {@code LampSupply}, and {@code LampBulbItem}s).
 */
public final class LightingRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElnMod.MOD_ID);

    public static final Map<LampSocketVariant, RegistryObject<Block>> SOCKET_BLOCKS = new EnumMap<>(LampSocketVariant.class);
    public static final Map<LampSocketVariant, RegistryObject<Item>> SOCKET_ITEMS = new EnumMap<>(LampSocketVariant.class);
    public static final Map<LampBulbSpec, RegistryObject<Item>> BULB_ITEMS = new EnumMap<>(LampBulbSpec.class);

    static {
        for (LampSocketVariant variant : LampSocketVariant.values()) {
            RegistryObject<Block> block = BLOCKS.register(
                    variant.getId(),
                    () -> new LampSocketBlock(variant, BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(1.5f, 3.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()
                            .lightLevel(state -> state.getValue(LampSocketBlock.LIGHT_LEVEL)))
            );
            SOCKET_BLOCKS.put(variant, block);
            SOCKET_ITEMS.put(variant, ITEMS.register(variant.getId(),
                    () -> new BlockItem(block.get(), new Item.Properties())));
        }

        for (LampBulbSpec spec : LampBulbSpec.values()) {
            BULB_ITEMS.put(spec, ITEMS.register(spec.getId(),
                    () -> new LampBulbItem(spec, new Item.Properties())));
        }
    }

    public static final RegistryObject<Block> LAMP_SUPPLY_BLOCK = BLOCKS.register(
            "lamp_supply",
            () -> new LampSupplyBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.0f, 4.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> LAMP_SUPPLY_ITEM = ITEMS.register(
            "lamp_supply",
            () -> new BlockItem(LAMP_SUPPLY_BLOCK.get(), new Item.Properties())
    );

    @SuppressWarnings("ConstantConditions")
    public static final RegistryObject<BlockEntityType<LampSocketBlockEntity>> LAMP_SOCKET_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "lamp_socket",
                    () -> BlockEntityType.Builder.of(
                            LampSocketBlockEntity::new,
                            SOCKET_BLOCKS.values().stream().map(RegistryObject::get).toArray(Block[]::new)
                    ).build(null)
            );

    public static final RegistryObject<BlockEntityType<LampSupplyBlockEntity>> LAMP_SUPPLY_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "lamp_supply",
                    () -> BlockEntityType.Builder.of(LampSupplyBlockEntity::new, LAMP_SUPPLY_BLOCK.get()).build(null)
            );

    public static final RegistryObject<MenuType<LampSocketMenu>> LAMP_SOCKET_MENU =
            MENU_TYPES.register("lamp_socket", () -> IForgeMenuType.create(LampSocketMenu::new));

    public static final RegistryObject<MenuType<LampSupplyMenu>> LAMP_SUPPLY_MENU =
            MENU_TYPES.register("lamp_supply", () -> IForgeMenuType.create(LampSupplyMenu::new));

    private LightingRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
        MENU_TYPES.register(modEventBus);
        LightingNetwork.register();
    }

    public static void registerClient() {
        net.minecraft.client.gui.screens.MenuScreens.register(LAMP_SOCKET_MENU.get(), LampSocketScreen::new);
        net.minecraft.client.gui.screens.MenuScreens.register(LAMP_SUPPLY_MENU.get(), LampSupplyScreen::new);
    }
}
