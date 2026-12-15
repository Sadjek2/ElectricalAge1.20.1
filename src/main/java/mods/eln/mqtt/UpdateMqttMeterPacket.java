package mods.eln.mqtt;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S packet updating {@link MqttEnergyMeterBlockEntity}.
 */
public record UpdateMqttMeterPacket(BlockPos pos, String name, boolean closed, boolean resetEnergy) {

    public static void encode(UpdateMqttMeterPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeUtf(msg.name != null ? msg.name : "", 48);
        buf.writeBoolean(msg.closed);
        buf.writeBoolean(msg.resetEnergy);
    }

    public static UpdateMqttMeterPacket decode(FriendlyByteBuf buf) {
        return new UpdateMqttMeterPacket(buf.readBlockPos(), buf.readUtf(48), buf.readBoolean(), buf.readBoolean());
    }

    public static void handle(UpdateMqttMeterPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null || player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > 64.0) {
                return;
            }
            if (player.level().getBlockEntity(msg.pos) instanceof MqttEnergyMeterBlockEntity be) {
                be.getCore().setMeterName(msg.name);
                be.getCore().setClosed(msg.closed);
                if (msg.resetEnergy) {
                    be.getCore().resetEnergy();
                }
                be.setChanged();
            }
        });
        ctx.setPacketHandled(true);
    }
}
