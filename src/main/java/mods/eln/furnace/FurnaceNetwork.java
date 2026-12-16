package mods.eln.furnace;

import mods.eln.ElnMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Isolated network channel for the Electrical Furnace module.
 */
public final class FurnaceNetwork {
    private static final String PROTOCOL_VERSION = "1";
    private static SimpleChannel channel;

    private FurnaceNetwork() {
    }

    public static void register() {
        if (channel != null) {
            return;
        }
        channel = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(ElnMod.MOD_ID, "furnace"),
                () -> PROTOCOL_VERSION,
                PROTOCOL_VERSION::equals,
                PROTOCOL_VERSION::equals
        );
        int id = 0;
        channel.messageBuilder(ElectricalFurnacePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ElectricalFurnacePacket::encode)
                .decoder(ElectricalFurnacePacket::decode)
                .consumerMainThread(ElectricalFurnacePacket::handle)
                .add();
    }

    public static SimpleChannel getChannel() {
        if (channel == null) {
            throw new IllegalStateException("FurnaceNetwork has not been registered yet.");
        }
        return channel;
    }
}
