package mods.eln.network;

import mods.eln.ElnMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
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
        int id = 0;
        channel.messageBuilder(ToggleFuelGeneratorPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleFuelGeneratorPacket::encode)
                .decoder(ToggleFuelGeneratorPacket::decode)
                .consumerMainThread(ToggleFuelGeneratorPacket::handle)
                .add();
        channel.messageBuilder(UpdateDcGeneratorPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(UpdateDcGeneratorPacket::encode)
                .decoder(UpdateDcGeneratorPacket::decode)
                .consumerMainThread(UpdateDcGeneratorPacket::handle)
                .add();
        channel.messageBuilder(mods.eln.battery.ToggleBatteryChargerPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(mods.eln.battery.ToggleBatteryChargerPacket::encode)
                .decoder(mods.eln.battery.ToggleBatteryChargerPacket::decode)
                .consumerMainThread(mods.eln.battery.ToggleBatteryChargerPacket::handle)
                .add();
        channel.messageBuilder(mods.eln.breaker.UpdateBreakerPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(mods.eln.breaker.UpdateBreakerPacket::encode)
                .decoder(mods.eln.breaker.UpdateBreakerPacket::decode)
                .consumerMainThread(mods.eln.breaker.UpdateBreakerPacket::handle)
                .add();
        ElnMod.LOGGER.info("Registered ElectricalAge network channel (protocol {}, {} packets).", PROTOCOL_VERSION, id);
    }

    public static SimpleChannel getChannel() {
        if (channel == null) {
            throw new IllegalStateException("ElnNetwork has not been registered yet.");
        }
        return channel;
    }
}
