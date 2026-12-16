package mods.eln.battery;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client-to-server packet to toggle charging power on a {@link BatteryChargerBlockEntity}.
 */
public class ToggleBatteryChargerPacket {
    private final BlockPos pos;

    public ToggleBatteryChargerPacket(BlockPos pos) {
        this.pos = pos;
    }

    public static void encode(ToggleBatteryChargerPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
    }

    public static ToggleBatteryChargerPacket decode(FriendlyByteBuf buf) {
        return new ToggleBatteryChargerPacket(buf.readBlockPos());
    }

    public static void handle(ToggleBatteryChargerPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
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
            if (be instanceof BatteryChargerBlockEntity charger) {
                charger.togglePower();
            }
        });
        ctx.setPacketHandled(true);
    }
}
