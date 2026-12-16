package mods.eln.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S packet updating {@link SignalTrimmerBlockEntity} target voltage.
 */
public record UpdateSignalTrimmerPacket(BlockPos pos, double voltage) {

    public static void encode(UpdateSignalTrimmerPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeDouble(msg.voltage);
    }

    public static UpdateSignalTrimmerPacket decode(FriendlyByteBuf buf) {
        return new UpdateSignalTrimmerPacket(buf.readBlockPos(), buf.readDouble());
    }

    public static void handle(UpdateSignalTrimmerPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) {
                return;
            }
            if (player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > 64.0) {
                return;
            }
            if (player.level().getBlockEntity(msg.pos) instanceof SignalTrimmerBlockEntity trimmer) {
                trimmer.getCore().setTargetVoltage(msg.voltage);
                trimmer.setChanged();
            }
        });
        ctx.setPacketHandled(true);
    }
}
