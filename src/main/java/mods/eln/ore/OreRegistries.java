package mods.eln.ore;

import mods.eln.ElnMod;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Isolated Forge {@link DeferredRegister} declarations for ElectricalAge ore blocks and raw/processed mineral items.
 */
public final class OreRegistries {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);

    // Ore blocks
    public static final RegistryObject<Block> LEAD_ORE = registerOreBlock(ElnOreType.LEAD, false);
    public static final RegistryObject<Block> DEEPSLATE_LEAD_ORE = registerOreBlock(ElnOreType.LEAD, true);
    public static final RegistryObject<Block> TUNGSTEN_ORE = registerOreBlock(ElnOreType.TUNGSTEN, false);
    public static final RegistryObject<Block> DEEPSLATE_TUNGSTEN_ORE = registerOreBlock(ElnOreType.TUNGSTEN, true);
    public static final RegistryObject<Block> CINNABAR_ORE = registerOreBlock(ElnOreType.CINNABAR, false);
    public static final RegistryObject<Block> DEEPSLATE_CINNABAR_ORE = registerOreBlock(ElnOreType.CINNABAR, true);

    // Ore block items
    public static final RegistryObject<Item> LEAD_ORE_ITEM = registerBlockItem(ElnOreType.LEAD.getId(), LEAD_ORE);
    public static final RegistryObject<Item> DEEPSLATE_LEAD_ORE_ITEM = registerBlockItem(ElnOreType.LEAD.getDeepslateId(), DEEPSLATE_LEAD_ORE);
    public static final RegistryObject<Item> TUNGSTEN_ORE_ITEM = registerBlockItem(ElnOreType.TUNGSTEN.getId(), TUNGSTEN_ORE);
    public static final RegistryObject<Item> DEEPSLATE_TUNGSTEN_ORE_ITEM = registerBlockItem(ElnOreType.TUNGSTEN.getDeepslateId(), DEEPSLATE_TUNGSTEN_ORE);
    public static final RegistryObject<Item> CINNABAR_ORE_ITEM = registerBlockItem(ElnOreType.CINNABAR.getId(), CINNABAR_ORE);
    public static final RegistryObject<Item> DEEPSLATE_CINNABAR_ORE_ITEM = registerBlockItem(ElnOreType.CINNABAR.getDeepslateId(), DEEPSLATE_CINNABAR_ORE);

    // Lead items
    public static final RegistryObject<Item> RAW_LEAD = registerSimpleItem("raw_lead");
    public static final RegistryObject<Item> LEAD_INGOT = registerSimpleItem("lead_ingot");
    public static final RegistryObject<Item> LEAD_DUST = registerSimpleItem("lead_dust");
    public static final RegistryObject<Item> LEAD_PLATE = registerSimpleItem("lead_plate");

    // Tungsten items
    public static final RegistryObject<Item> RAW_TUNGSTEN = registerSimpleItem("raw_tungsten");
    public static final RegistryObject<Item> TUNGSTEN_INGOT = registerSimpleItem("tungsten_ingot");
    public static final RegistryObject<Item> TUNGSTEN_DUST = registerSimpleItem("tungsten_dust");
    public static final RegistryObject<Item> TUNGSTEN_PLATE = registerSimpleItem("tungsten_plate");

    // Cinnabar / Mercury items
    public static final RegistryObject<Item> CINNABAR_DUST = registerSimpleItem("cinnabar_dust");
    public static final RegistryObject<Item> MERCURY = registerSimpleItem("mercury");

    private OreRegistries() {
    }

    private static RegistryObject<Block> registerOreBlock(ElnOreType type, boolean deepslate) {
        String id = deepslate ? type.getDeepslateId() : type.getId();
        return BLOCKS.register(id, () -> new ElnOreBlock(type, deepslate));
    }

    private static RegistryObject<Item> registerBlockItem(String id, RegistryObject<Block> block) {
        return ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private static RegistryObject<Item> registerSimpleItem(String id) {
        return ITEMS.register(id, () -> new Item(new Item.Properties()));
    }

    /**
     * Registers ore blocks, items, and creative tab listener on the mod event bus.
     *
     * @param modEventBus Forge mod event bus
     */
    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
    }
}
