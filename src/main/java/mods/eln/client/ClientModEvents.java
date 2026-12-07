package mods.eln.client;

import mods.eln.ElnMod;
import mods.eln.client.screen.DcGeneratorScreen;
import mods.eln.client.screen.FuelGeneratorScreen;
import mods.eln.core.ModRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Client-only Forge event subscriber for registering GUI screens.
 */
@Mod.EventBusSubscriber(modid = ElnMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    private ClientModEvents() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ModRegistries.FUEL_GENERATOR_MENU.get(), FuelGeneratorScreen::new);
            MenuScreens.register(ModRegistries.DC_GENERATOR_MENU.get(), DcGeneratorScreen::new);
        });
    }
}
