package mods.eln.lighting;

import mods.eln.ElnMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Isolated network channel for Lighting GUI updates ({@link LampSocketBlockEntity}, {@link LampSupplyBlockEntity}).
 */
public final class LightingNetwork {
    private static final String PROTOCOL = "1";
    private static SimpleChannel channel;

    private LightingNetwork() {
    }

    public static void register() {
        channel = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(ElnMod.MOD_ID, "lighting"),
                () -> PROTOCOL,
                PROTOCOL::equals,
                PROTOCOL::equals
        );
        int id = 0;
        channel.registerMessage(id++, UpdateLampSocketPacket.class,
                UpdateLampSocketPacket::encode, UpdateLampSocketPacket::decode, UpdateLampSocketPacket::handle);
        channel.registerMessage(id++, UpdateLampSupplyPacket.class,
                UpdateLampSupplyPacket::encode, UpdateLampSupplyPacket::decode, UpdateLampSupplyPacket::handle);
    }

    public static SimpleChannel getChannel() {
        return channel;
    }
}
