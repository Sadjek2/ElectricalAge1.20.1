package mods.eln.thermal;

import mods.eln.ElnMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Isolated Forge {@link SimpleChannel} for the Thermal module ({@link HeatFurnaceBlockEntity}).
 */
@Mod.EventBusSubscriber(modid = ElnMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class HeatFurnaceNetwork {
    private static final String PROTOCOL_VERSION = "1";
    private static SimpleChannel channel;

    private HeatFurnaceNetwork() {
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(HeatFurnaceNetwork::register);
    }

    public static void register() {
        if (channel != null) {
            return;
        }
        channel = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(ElnMod.MOD_ID, "thermal"),
                () -> PROTOCOL_VERSION,
                PROTOCOL_VERSION::equals,
                PROTOCOL_VERSION::equals
        );
        int id = 0;
        channel.messageBuilder(UpdateHeatFurnacePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(UpdateHeatFurnacePacket::encode)
                .decoder(UpdateHeatFurnacePacket::decode)
                .consumerMainThread(UpdateHeatFurnacePacket::handle)
                .add();
    }

    public static SimpleChannel getChannel() {
        if (channel == null) {
            throw new IllegalStateException("HeatFurnaceNetwork has not been registered yet.");
        }
        return channel;
    }
}
