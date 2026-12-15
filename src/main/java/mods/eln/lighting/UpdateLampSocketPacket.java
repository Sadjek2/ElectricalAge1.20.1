package mods.eln.lighting;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> Server packet updating {@link LampSocketBlockEntity} supply mode and channel name.
 */
public class UpdateLampSocketPacket {
    private final BlockPos pos;
    private final boolean wireless;
    private final String channelName;

    public UpdateLampSocketPacket(BlockPos pos, boolean wireless, String channelName) {
        this.pos = pos;
        this.wireless = wireless;
        this.channelName = channelName != null ? channelName : "";
    }

    public static void encode(UpdateLampSocketPacket pkt, FriendlyByteBuf buf) {
        buf.writeBlockPos(pkt.pos);
        buf.writeBoolean(pkt.wireless);
        buf.writeUtf(pkt.channelName, 48);
    }

    public static UpdateLampSocketPacket decode(FriendlyByteBuf buf) {
        return new UpdateLampSocketPacket(buf.readBlockPos(), buf.readBoolean(), buf.readUtf(48));
    }

    public static void handle(UpdateLampSocketPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null || player.level().isClientSide()) {
                return;
            }
            if (player.distanceToSqr(pkt.pos.getX() + 0.5, pkt.pos.getY() + 0.5, pkt.pos.getZ() + 0.5) > 64.0) {
                return;
            }
            if (player.level().getBlockEntity(pkt.pos) instanceof LampSocketBlockEntity socket) {
                socket.getCore().setPoweredByLampSupply(pkt.wireless);
                socket.getCore().setChannelName(pkt.channelName);
                socket.setChanged();
            }
        });
        ctx.setPacketHandled(true);
    }
}
