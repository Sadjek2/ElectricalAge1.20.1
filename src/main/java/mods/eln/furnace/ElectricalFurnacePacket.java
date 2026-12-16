package mods.eln.furnace;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client-to-server packet for Electrical Furnace UI controls (power toggle, auto-shutdown toggle, target temperature).
 */
public class ElectricalFurnacePacket {
    public enum Action {
        TOGGLE_POWER,
        TOGGLE_AUTO_SHUTDOWN,
        SET_TARGET_TEMP
    }

    private final BlockPos pos;
    private final Action action;
    private final float value;

    public ElectricalFurnacePacket(BlockPos pos, Action action, float value) {
        this.pos = pos;
        this.action = action;
        this.value = value;
    }

    public static ElectricalFurnacePacket togglePower(BlockPos pos) {
        return new ElectricalFurnacePacket(pos, Action.TOGGLE_POWER, 0.0f);
    }

    public static ElectricalFurnacePacket toggleAutoShutDown(BlockPos pos) {
        return new ElectricalFurnacePacket(pos, Action.TOGGLE_AUTO_SHUTDOWN, 0.0f);
    }

    public static ElectricalFurnacePacket setTargetTemp(BlockPos pos, float targetTempRel) {
        return new ElectricalFurnacePacket(pos, Action.SET_TARGET_TEMP, targetTempRel);
    }

    public static void encode(ElectricalFurnacePacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeEnum(msg.action);
        buf.writeFloat(msg.value);
    }

    public static ElectricalFurnacePacket decode(FriendlyByteBuf buf) {
        return new ElectricalFurnacePacket(
                buf.readBlockPos(),
                buf.readEnum(Action.class),
                buf.readFloat()
        );
    }

    public static void handle(ElectricalFurnacePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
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
            if (be instanceof ElectricalFurnaceBlockEntity furnace) {
                switch (msg.action) {
                    case TOGGLE_POWER -> furnace.togglePowerOn();
                    case TOGGLE_AUTO_SHUTDOWN -> furnace.toggleAutoShutDown();
                    case SET_TARGET_TEMP -> furnace.setTargetTemperatureRel(msg.value);
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}
