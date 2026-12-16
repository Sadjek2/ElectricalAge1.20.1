package mods.eln.thermal;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client-to-server control packet for {@link HeatFurnaceBlockEntity}.
 */
public class UpdateHeatFurnacePacket {
    public enum Action {
        TOGGLE_TAKE_FUEL,
        TOGGLE_CONTROL_EXTERNAL,
        SET_GAIN,
        SET_TARGET_TEMP_REL
    }

    private final BlockPos pos;
    private final Action action;
    private final double value;

    public UpdateHeatFurnacePacket(BlockPos pos, Action action, double value) {
        this.pos = pos;
        this.action = action;
        this.value = value;
    }

    public static void encode(UpdateHeatFurnacePacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeEnum(msg.action);
        buf.writeDouble(msg.value);
    }

    public static UpdateHeatFurnacePacket decode(FriendlyByteBuf buf) {
        return new UpdateHeatFurnacePacket(buf.readBlockPos(), buf.readEnum(Action.class), buf.readDouble());
    }

    public static void handle(UpdateHeatFurnacePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ServerPlayer player = ctx.getSender();
        if (player == null) {
            ctx.setPacketHandled(true);
            return;
        }
        Level level = player.level();
        if (player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) <= 64.0
                && level.isLoaded(msg.pos)
                && level.getBlockEntity(msg.pos) instanceof HeatFurnaceBlockEntity be) {
            be.applyGuiAction(msg.action, msg.value);
        }
        ctx.setPacketHandled(true);
    }
}
