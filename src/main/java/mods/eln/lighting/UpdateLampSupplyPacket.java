package mods.eln.lighting;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> Server packet updating a channel of {@link LampSupplyBlockEntity}.
 */
public class UpdateLampSupplyPacket {
    private final BlockPos pos;
    private final int channelIndex;
    private final String channelName;
    private final boolean enabled;

    public UpdateLampSupplyPacket(BlockPos pos, int channelIndex, String channelName, boolean enabled) {
        this.pos = pos;
        this.channelIndex = channelIndex;
        this.channelName = channelName != null ? channelName : "";
        this.enabled = enabled;
    }

    public static void encode(UpdateLampSupplyPacket pkt, FriendlyByteBuf buf) {
        buf.writeBlockPos(pkt.pos);
        buf.writeInt(pkt.channelIndex);
        buf.writeUtf(pkt.channelName, 48);
        buf.writeBoolean(pkt.enabled);
    }

    public static UpdateLampSupplyPacket decode(FriendlyByteBuf buf) {
        return new UpdateLampSupplyPacket(buf.readBlockPos(), buf.readInt(), buf.readUtf(48), buf.readBoolean());
    }

    public static void handle(UpdateLampSupplyPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null || player.level().isClientSide()) {
                return;
            }
            if (player.distanceToSqr(pkt.pos.getX() + 0.5, pkt.pos.getY() + 0.5, pkt.pos.getZ() + 0.5) > 64.0) {
                return;
            }
            if (player.level().getBlockEntity(pkt.pos) instanceof LampSupplyBlockEntity supply) {
                supply.getCore().setChannelName(pkt.channelIndex, pkt.channelName);
                supply.getCore().setChannelEnabled(pkt.channelIndex, pkt.enabled);
                supply.setChanged();
            }
        });
        ctx.setPacketHandled(true);
    }
}
