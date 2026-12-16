package mods.eln.sensors;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client-to-server packet for updating sensor mode, direction, or scaling range.
 */
public class UpdateSensorPacket {
    public enum Action {
        SET_MODE,
        CYCLE_DIRECTION,
        SET_RANGE
    }

    private final BlockPos pos;
    private final Action action;
    private final int intArg;
    private final double lowValue;
    private final double highValue;

    public UpdateSensorPacket(BlockPos pos, Action action, int intArg, double lowValue, double highValue) {
        this.pos = pos;
        this.action = action;
        this.intArg = intArg;
        this.lowValue = lowValue;
        this.highValue = highValue;
    }

    public static UpdateSensorPacket setMode(BlockPos pos, int modeOrdinal) {
        return new UpdateSensorPacket(pos, Action.SET_MODE, modeOrdinal, 0.0, 0.0);
    }

    public static UpdateSensorPacket cycleDirection(BlockPos pos) {
        return new UpdateSensorPacket(pos, Action.CYCLE_DIRECTION, 0, 0.0, 0.0);
    }

    public static UpdateSensorPacket setRange(BlockPos pos, double low, double high) {
        return new UpdateSensorPacket(pos, Action.SET_RANGE, 0, low, high);
    }

    public static void encode(UpdateSensorPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeEnum(msg.action);
        buf.writeVarInt(msg.intArg);
        buf.writeDouble(msg.lowValue);
        buf.writeDouble(msg.highValue);
    }

    public static UpdateSensorPacket decode(FriendlyByteBuf buf) {
        return new UpdateSensorPacket(
                buf.readBlockPos(),
                buf.readEnum(Action.class),
                buf.readVarInt(),
                buf.readDouble(),
                buf.readDouble()
        );
    }

    public static void handle(UpdateSensorPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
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
            if (be instanceof SensorBlockEntity sensor) {
                switch (msg.action) {
                    case SET_MODE -> sensor.applyModeOrdinal(msg.intArg);
                    case CYCLE_DIRECTION -> sensor.cycleDirectionMode();
                    case SET_RANGE -> sensor.applyRange(msg.lowValue, msg.highValue);
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}
