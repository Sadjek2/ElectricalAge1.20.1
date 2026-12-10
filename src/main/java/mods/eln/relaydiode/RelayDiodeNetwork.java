package mods.eln.relaydiode;

import mods.eln.ElnMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Isolated Forge SimpleChannel for ElectricalRelay GUI packets.
 */
public final class RelayDiodeNetwork {
    private static final String PROTOCOL_VERSION = "1";
    private static SimpleChannel channel;

    private RelayDiodeNetwork() {
    }

    public static void register() {
        if (channel != null) {
            return;
        }
        channel = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(ElnMod.MOD_ID, "relaydiode"),
                () -> PROTOCOL_VERSION,
                PROTOCOL_VERSION::equals,
                PROTOCOL_VERSION::equals
        );
        int id = 0;
        channel.messageBuilder(ToggleRelayDefaultOutputPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleRelayDefaultOutputPacket::encode)
                .decoder(ToggleRelayDefaultOutputPacket::decode)
                .consumerMainThread(ToggleRelayDefaultOutputPacket::handle)
                .add();
    }

    public static SimpleChannel getChannel() {
        if (channel == null) {
            throw new IllegalStateException("RelayDiodeNetwork has not been registered yet.");
        }
        return channel;
    }
}
