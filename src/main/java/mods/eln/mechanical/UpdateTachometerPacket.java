package mods.eln.mechanical;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client-to-server packet updating {@link TachometerCore} min/max angular velocity range.
 */
public class UpdateTachometerPacket {
    private final BlockPos pos;
    private final double minRads;
    private final double maxRads;

    public UpdateTachometerPacket(BlockPos pos, double minRads, double maxRads) {
        this.pos = pos;
        this.minRads = minRads;
        this.maxRads = maxRads;
    }

    public static void encode(UpdateTachometerPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeDouble(msg.minRads);
        buf.writeDouble(msg.maxRads);
    }

    public static UpdateTachometerPacket decode(FriendlyByteBuf buf) {
        return new UpdateTachometerPacket(buf.readBlockPos(), buf.readDouble(), buf.readDouble());
    }

    public static void handle(UpdateTachometerPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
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
            if (be instanceof TachometerBlockEntity tachometer) {
                tachometer.getCore().setRange(msg.minRads, msg.maxRads);
                tachometer.getCore().updateOutput();
                tachometer.setChanged();
            }
        });
        ctx.setPacketHandled(true);
    }
}
