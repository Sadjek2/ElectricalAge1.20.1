package mods.eln.breaker;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client-to-server packet to toggle the breaker switch or update voltage trip thresholds
 * on an {@link ElectricalBreakerBlockEntity}.
 */
public class UpdateBreakerPacket {
    public enum Action {
        TOGGLE_SWITCH,
        SET_VOLTAGE_MIN,
        SET_VOLTAGE_MAX
    }

    private final BlockPos pos;
    private final Action action;
    private final double value;

    public UpdateBreakerPacket(BlockPos pos, Action action, double value) {
        this.pos = pos;
        this.action = action;
        this.value = value;
    }

    public static void encode(UpdateBreakerPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeEnum(msg.action);
        buf.writeDouble(msg.value);
    }

    public static UpdateBreakerPacket decode(FriendlyByteBuf buf) {
        return new UpdateBreakerPacket(buf.readBlockPos(), buf.readEnum(Action.class), buf.readDouble());
    }

    public static void handle(UpdateBreakerPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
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
            if (be instanceof ElectricalBreakerBlockEntity breaker) {
                switch (msg.action) {
                    case TOGGLE_SWITCH -> breaker.toggleSwitch();
                    case SET_VOLTAGE_MIN -> breaker.setVoltageMin(msg.value);
                    case SET_VOLTAGE_MAX -> breaker.setVoltageMax(msg.value);
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}
