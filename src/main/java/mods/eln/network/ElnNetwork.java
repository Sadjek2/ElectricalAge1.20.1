package mods.eln.network;

import mods.eln.ElnMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Network channel bootstrap for ElectricalAge (1.20.1 Forge SimpleChannel).
 */
public final class ElnNetwork {
    private static final String PROTOCOL_VERSION = "1";
    private static SimpleChannel channel;

    private ElnNetwork() {
    }

    public static void register() {
        if (channel != null) {
            return;
        }
        channel = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(ElnMod.MOD_ID, "main"),
                () -> PROTOCOL_VERSION,
                PROTOCOL_VERSION::equals,
                PROTOCOL_VERSION::equals
        );
        ElnMod.LOGGER.info("Registered ElectricalAge network channel (protocol {}).", PROTOCOL_VERSION);
    }

    public static SimpleChannel getChannel() {
        if (channel == null) {
            throw new IllegalStateException("ElnNetwork has not been registered yet.");
        }
        return channel;
    }
}
