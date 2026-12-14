package mods.eln.transformer;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client-to-server packet to update the transformation ratio preset on a {@link TransformerBlockEntity}.
 */
public class UpdateTransformerPacket {
    private final BlockPos pos;
    private final TransformerCore.RatioPreset preset;

    public UpdateTransformerPacket(BlockPos pos, TransformerCore.RatioPreset preset) {
        this.pos = pos;
        this.preset = preset;
    }

    public static void encode(UpdateTransformerPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeEnum(msg.preset);
    }

    public static UpdateTransformerPacket decode(FriendlyByteBuf buf) {
        return new UpdateTransformerPacket(buf.readBlockPos(), buf.readEnum(TransformerCore.RatioPreset.class));
    }

    public static void handle(UpdateTransformerPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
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
            if (be instanceof TransformerBlockEntity transformer) {
                transformer.setRatioPreset(msg.preset);
            }
        });
        ctx.setPacketHandled(true);
    }
}
