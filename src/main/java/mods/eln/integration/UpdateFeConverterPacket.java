package mods.eln.integration;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S packet toggling or setting {@link FeConverterMode} on {@link FeConverterBlockEntity}.
 */
public record UpdateFeConverterPacket(BlockPos pos, int modeId) {
    public static void encode(UpdateFeConverterPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeVarInt(msg.modeId);
    }

    public static UpdateFeConverterPacket decode(FriendlyByteBuf buf) {
        return new UpdateFeConverterPacket(buf.readBlockPos(), buf.readVarInt());
    }

    public static void handle(UpdateFeConverterPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null || !player.level().isLoaded(msg.pos)) {
                return;
            }
            if (player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > 64.0) {
                return;
            }
            if (player.level().getBlockEntity(msg.pos) instanceof FeConverterBlockEntity converter) {
                converter.setMode(FeConverterMode.fromId(msg.modeId));
            }
        });
        ctx.setPacketHandled(true);
    }
}
