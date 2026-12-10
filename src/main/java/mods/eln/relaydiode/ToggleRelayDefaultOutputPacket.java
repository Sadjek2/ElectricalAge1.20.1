package mods.eln.relaydiode;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client-to-server packet to toggle {@code defaultOutput} (NO / NC) on an {@link ElectricalRelayBlockEntity}.
 */
public class ToggleRelayDefaultOutputPacket {
    private final BlockPos pos;

    public ToggleRelayDefaultOutputPacket(BlockPos pos) {
        this.pos = pos;
    }

    public static void encode(ToggleRelayDefaultOutputPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
    }

    public static ToggleRelayDefaultOutputPacket decode(FriendlyByteBuf buf) {
        return new ToggleRelayDefaultOutputPacket(buf.readBlockPos());
    }

    public static void handle(ToggleRelayDefaultOutputPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) {
                return;
            }
            if (player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > 64.0) {
                return;
            }
            BlockEntity be = player.level().getBlockEntity(msg.pos);
            if (be instanceof ElectricalRelayBlockEntity relay) {
                relay.toggleDefaultOutput();
            }
        });
        ctx.setPacketHandled(true);
    }
}
