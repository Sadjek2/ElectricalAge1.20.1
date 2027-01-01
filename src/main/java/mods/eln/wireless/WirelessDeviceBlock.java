package mods.eln.wireless;

import mods.eln.blocks.IElnConnectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Block for Wireless TX, RX, Repeater, and Antenna (#29c).
 */
public class WirelessDeviceBlock extends BaseEntityBlock implements IElnConnectable {
    private final WirelessDeviceType type;

    public WirelessDeviceBlock(WirelessDeviceType type, Properties properties) {
        super(properties);
        this.type = type;
    }

    public WirelessDeviceType getDeviceType() {
        return type;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public boolean canConnectOnFace(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return type != WirelessDeviceType.WIRELESS_ANTENNA && direction.getAxis().isHorizontal();
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (type == WirelessDeviceType.WIRELESS_ANTENNA) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof WirelessDeviceBlockEntity be)) {
            return InteractionResult.PASS;
        }
        be.getCore().cycleChannel();
        be.setChanged();
        player.displayClientMessage(Component.translatable("message.eln.wireless.status",
                Component.translatable("block.eln." + type.getId()),
                be.getCore().getChannel(),
                String.format(Locale.ROOT, "%.0f", be.getCore().getEffectiveRange()),
                String.format(Locale.ROOT, "%.2f", be.getCore().getLastSignalV())), true);
        return InteractionResult.CONSUME;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return type == WirelessDeviceType.WIRELESS_ANTENNA ? null : new WirelessDeviceBlockEntity(pos, state);
    }
}
