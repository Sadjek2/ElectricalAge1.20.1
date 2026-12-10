package mods.eln.wiki;

import mods.eln.ElnMod;
import mods.eln.core.ModRegistries;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Isolated Forge DeferredRegister for the ElectricalAge Wiki Book.
 * <p>
 * Coordinator hook in {@code ElnMod}:
 * {@code mods.eln.wiki.WikiRegistries.register(modEventBus);}
 */
public final class WikiRegistries {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);

    public static final RegistryObject<Item> ELN_WIKI_BOOK = ITEMS.register(
            "eln_wiki_book",
            () -> new ElnWikiBookItem(new Item.Properties().stacksTo(1))
    );

    private WikiRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        modEventBus.addListener(WikiRegistries::onBuildCreativeTab);
    }

    private static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(ModRegistries.MAIN_TAB.getKey())) {
            event.accept(ELN_WIKI_BOOK.get());
        }
    }
}
