package mods.eln.solar;

import mods.eln.ElnMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Isolated Forge SimpleChannel for Solar Panel GUI packets.
 */
public final class SolarNetwork {
    private static final String PROTOCOL_VERSION = "1";
    private static SimpleChannel channel;

    private SolarNetwork() {
    }

    public static void register() {
        if (channel != null) {
            return;
        }
        channel = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(ElnMod.MOD_ID, "solar"),
                () -> PROTOCOL_VERSION,
                PROTOCOL_VERSION::equals,
                PROTOCOL_VERSION::equals
        );
        int id = 0;
        channel.messageBuilder(SetSolarPanelAnglePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SetSolarPanelAnglePacket::encode)
                .decoder(SetSolarPanelAnglePacket::decode)
                .consumerMainThread(SetSolarPanelAnglePacket::handle)
                .add();
    }

    public static SimpleChannel getChannel() {
        if (channel == null) {
            throw new IllegalStateException("SolarNetwork has not been registered yet.");
        }
        return channel;
    }
}
