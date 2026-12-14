package mods.eln.transformer;

import mods.eln.ElnMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Isolated Forge {@link SimpleChannel} for the Voltage Transformer module.
 */
@Mod.EventBusSubscriber(modid = ElnMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class TransformerNetwork {
    private static final String PROTOCOL_VERSION = "1";
    private static SimpleChannel channel;

    private TransformerNetwork() {
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(TransformerNetwork::register);
    }

    public static void register() {
        if (channel != null) {
            return;
        }
        channel = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(ElnMod.MOD_ID, "transformer"),
                () -> PROTOCOL_VERSION,
                PROTOCOL_VERSION::equals,
                PROTOCOL_VERSION::equals
        );
        int id = 0;
        channel.messageBuilder(UpdateTransformerPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(UpdateTransformerPacket::encode)
                .decoder(UpdateTransformerPacket::decode)
                .consumerMainThread(UpdateTransformerPacket::handle)
                .add();
    }

    public static SimpleChannel getChannel() {
        if (channel == null) {
            throw new IllegalStateException("TransformerNetwork has not been registered yet.");
        }
        return channel;
    }
}
