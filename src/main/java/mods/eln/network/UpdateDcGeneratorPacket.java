package mods.eln.network;

import mods.eln.blocks.DcGeneratorBlock;
import mods.eln.node.ElnNodeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client-to-server packet to update a DC Generator's output voltage and powered state.
 */
public class UpdateDcGeneratorPacket {
    private final BlockPos pos;
    private final double voltage;
    private final boolean powered;

    public UpdateDcGeneratorPacket(BlockPos pos, double voltage, boolean powered) {
        this.pos = pos;
        this.voltage = voltage;
        this.powered = powered;
    }

    public static void encode(UpdateDcGeneratorPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeDouble(msg.voltage);
        buf.writeBoolean(msg.powered);
    }

    public static UpdateDcGeneratorPacket decode(FriendlyByteBuf buf) {
        return new UpdateDcGeneratorPacket(buf.readBlockPos(), buf.readDouble(), buf.readBoolean());
    }

    public static void handle(UpdateDcGeneratorPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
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
            BlockState state = player.level().getBlockState(msg.pos);
            if (be instanceof ElnNodeBlockEntity node && state.getBlock() instanceof DcGeneratorBlock) {
                node.setConfiguredVoltage(msg.voltage);
                if (state.hasProperty(DcGeneratorBlock.POWERED)
                        && state.getValue(DcGeneratorBlock.POWERED) != msg.powered) {
                    player.level().setBlock(msg.pos, state.setValue(DcGeneratorBlock.POWERED, msg.powered), Block.UPDATE_ALL);
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}
