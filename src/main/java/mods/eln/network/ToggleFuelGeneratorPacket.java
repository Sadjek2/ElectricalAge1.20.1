package mods.eln.network;

import mods.eln.node.FuelGeneratorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client-to-server packet to toggle a Fuel Generator on or off from its GUI.
 */
public class ToggleFuelGeneratorPacket {
    private final BlockPos pos;

    public ToggleFuelGeneratorPacket(BlockPos pos) {
        this.pos = pos;
    }

    public static void encode(ToggleFuelGeneratorPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
    }

    public static ToggleFuelGeneratorPacket decode(FriendlyByteBuf buf) {
        return new ToggleFuelGeneratorPacket(buf.readBlockPos());
    }

    public static void handle(ToggleFuelGeneratorPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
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
            if (be instanceof FuelGeneratorBlockEntity gen) {
                gen.toggleRunning();
            }
        });
        ctx.setPacketHandled(true);
    }
}
