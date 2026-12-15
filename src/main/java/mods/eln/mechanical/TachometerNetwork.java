package mods.eln.mechanical;

import mods.eln.ElnMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Isolated Forge network channel for Tachometer configuration packets.
 */
public final class TachometerNetwork {
    private static final String PROTOCOL_VERSION = "1";
    private static SimpleChannel channel;
    private static int nextId = 0;

    private TachometerNetwork() {
    }

    public static synchronized void register() {
        if (channel != null) {
            return;
        }
        channel = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(ElnMod.MOD_ID, "tachometer_net"),
                () -> PROTOCOL_VERSION,
                PROTOCOL_VERSION::equals,
                PROTOCOL_VERSION::equals
        );
        channel.registerMessage(
                nextId++,
                UpdateTachometerPacket.class,
                UpdateTachometerPacket::encode,
                UpdateTachometerPacket::decode,
                UpdateTachometerPacket::handle
        );
    }

    public static void sendToServer(UpdateTachometerPacket packet) {
        if (channel != null) {
            channel.sendToServer(packet);
        }
    }
}
