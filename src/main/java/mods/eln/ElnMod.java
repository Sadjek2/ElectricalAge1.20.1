package mods.eln;

import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Main entry point for ElectricalAge (Minecraft 1.20.1 Forge port).
 */
@Mod(ElnMod.MOD_ID)
public final class ElnMod {
    public static final String MOD_ID = "eln";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ElnMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        MinecraftForge.EVENT_BUS.register(this);
        LOGGER.info("ElectricalAge 1.20.1 initialized.");
    }
}
