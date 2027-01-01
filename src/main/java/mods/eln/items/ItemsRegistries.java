package mods.eln.items;

import mods.eln.ElnMod;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Isolated Forge {@link DeferredRegister} declarations for survival tools in {@code mods.eln.items} (#30).
 */
public final class ItemsRegistries {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);

    public static final RegistryObject<Item> WIRE_CUTTERS = ITEMS.register(
            "wire_cutters", () -> new WireCuttersItem(new Item.Properties()));
    public static final RegistryObject<Item> SETTINGS_COPIER = ITEMS.register(
            "settings_copier", () -> new SettingsCopierItem(new Item.Properties()));
    public static final RegistryObject<Item> ORE_SCANNER = ITEMS.register(
            "ore_scanner", () -> new OreScannerItem(new Item.Properties()));
    public static final RegistryObject<Item> ELECTRIC_DRILL = ITEMS.register(
            "electric_drill", () -> new ElectricDrillItem(new Item.Properties()));
    public static final RegistryObject<Item> ELECTRIC_WRENCH = ITEMS.register(
            "electric_wrench", () -> new ElectricWrenchItem(new Item.Properties()));
    public static final RegistryObject<Item> ELECTRIC_CHAINSAW = ITEMS.register(
            "electric_chainsaw", () -> new ElectricChainsawItem(new Item.Properties()));

    private ItemsRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
