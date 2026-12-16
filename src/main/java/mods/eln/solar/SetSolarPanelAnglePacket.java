package mods.eln.solar;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client-to-server packet updating a rotating Solar Panel's manual tilt angle.
 */
public class SetSolarPanelAnglePacket {
    private final BlockPos pos;
    private final double alphaRadians;

    public SetSolarPanelAnglePacket(BlockPos pos, double alphaRadians) {
        this.pos = pos;
        this.alphaRadians = alphaRadians;
    }

    public static void encode(SetSolarPanelAnglePacket pkt, FriendlyByteBuf buf) {
        buf.writeBlockPos(pkt.pos);
        buf.writeDouble(pkt.alphaRadians);
    }

    public static SetSolarPanelAnglePacket decode(FriendlyByteBuf buf) {
        return new SetSolarPanelAnglePacket(buf.readBlockPos(), buf.readDouble());
    }

    public static void handle(SetSolarPanelAnglePacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) {
                return;
            }
            if (player.distanceToSqr(pkt.pos.getX() + 0.5, pkt.pos.getY() + 0.5, pkt.pos.getZ() + 0.5) > 64.0) {
                return;
            }
            if (player.level().getBlockEntity(pkt.pos) instanceof SolarPanelBlockEntity solar) {
                solar.setPanelAlphaFromClient(pkt.alphaRadians);
            }
        });
        ctx.setPacketHandled(true);
    }
}
