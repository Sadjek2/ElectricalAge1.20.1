package mods.eln.integration;

import mods.eln.ElnMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Isolated Forge {@link SimpleChannel} for the Integration module ({@link FeConverterBlockEntity}).
 */
@Mod.EventBusSubscriber(modid = ElnMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class IntegrationNetwork {
    private static final String PROTOCOL_VERSION = "1";
    private static SimpleChannel channel;

    private IntegrationNetwork() {
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(IntegrationNetwork::register);
    }

    public static void register() {
        if (channel != null) {
            return;
        }
        channel = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(ElnMod.MOD_ID, "integration"),
                () -> PROTOCOL_VERSION,
                PROTOCOL_VERSION::equals,
                PROTOCOL_VERSION::equals
        );
        int id = 0;
        channel.messageBuilder(UpdateFeConverterPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(UpdateFeConverterPacket::encode)
                .decoder(UpdateFeConverterPacket::decode)
                .consumerMainThread(UpdateFeConverterPacket::handle)
                .add();
    }

    public static SimpleChannel getChannel() {
        if (channel == null) {
            throw new IllegalStateException("IntegrationNetwork has not been registered yet.");
        }
        return channel;
    }
}
