package mods.eln.mqtt;

import mods.eln.ElnMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Isolated network channel for {@code mods.eln.mqtt} GUI updates.
 */
public final class MqttNetwork {
    private static final String PROTOCOL = "1";
    private static SimpleChannel channel;

    private MqttNetwork() {
    }

    public static void register() {
        channel = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(ElnMod.MOD_ID, "mqtt"),
                () -> PROTOCOL,
                PROTOCOL::equals,
                PROTOCOL::equals
        );
        channel.registerMessage(0, UpdateMqttMeterPacket.class,
                UpdateMqttMeterPacket::encode, UpdateMqttMeterPacket::decode, UpdateMqttMeterPacket::handle);
        channel.registerMessage(1, UpdateMqttSignalPacket.class,
                UpdateMqttSignalPacket::encode, UpdateMqttSignalPacket::decode, UpdateMqttSignalPacket::handle);
    }

    public static SimpleChannel getChannel() {
        return channel;
    }
}
