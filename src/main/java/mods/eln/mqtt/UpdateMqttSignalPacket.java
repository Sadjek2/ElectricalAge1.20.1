package mods.eln.mqtt;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S packet updating {@link MqttSignalControllerBlockEntity}.
 */
public record UpdateMqttSignalPacket(BlockPos pos, String name, boolean[] outputModes, double[] targets) {

    public static void encode(UpdateMqttSignalPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeUtf(msg.name != null ? msg.name : "", 48);
        for (int i = 0; i < MqttSignalControllerCore.PORT_COUNT; i++) {
            buf.writeBoolean(msg.outputModes[i]);
            buf.writeDouble(msg.targets[i]);
        }
    }

    public static UpdateMqttSignalPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        String name = buf.readUtf(48);
        boolean[] modes = new boolean[MqttSignalControllerCore.PORT_COUNT];
        double[] targets = new double[MqttSignalControllerCore.PORT_COUNT];
        for (int i = 0; i < MqttSignalControllerCore.PORT_COUNT; i++) {
            modes[i] = buf.readBoolean();
            targets[i] = buf.readDouble();
        }
        return new UpdateMqttSignalPacket(pos, name, modes, targets);
    }

    public static void handle(UpdateMqttSignalPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null || player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > 64.0) {
                return;
            }
            if (player.level().getBlockEntity(msg.pos) instanceof MqttSignalControllerBlockEntity be) {
                be.getCore().setControllerName(msg.name);
                for (int i = 0; i < MqttSignalControllerCore.PORT_COUNT; i++) {
                    be.getCore().setPortMode(i, msg.outputModes[i]
                            ? MqttSignalControllerCore.PortMode.OUTPUT
                            : MqttSignalControllerCore.PortMode.INPUT);
                    be.getCore().setOutputTarget(i, msg.targets[i]);
                }
                be.setChanged();
            }
        });
        ctx.setPacketHandled(true);
    }
}
