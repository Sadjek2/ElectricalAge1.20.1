package mods.eln.logic;

import mods.eln.ElnMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Isolated network channel for {@code mods.eln.logic} GUI updates.
 */
public final class LogicNetwork {
    private static final String PROTOCOL = "1";
    private static SimpleChannel channel;

    private LogicNetwork() {
    }

    public static void register() {
        channel = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(ElnMod.MOD_ID, "logic"),
                () -> PROTOCOL,
                PROTOCOL::equals,
                PROTOCOL::equals
        );
        channel.registerMessage(0, UpdateSignalTrimmerPacket.class,
                UpdateSignalTrimmerPacket::encode, UpdateSignalTrimmerPacket::decode, UpdateSignalTrimmerPacket::handle);
    }

    public static SimpleChannel getChannel() {
        return channel;
    }
}
