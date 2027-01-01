package mods.eln.analog;

import mods.eln.blocks.IElnConnectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Block for analog math, PID, filter, timer, and signal button devices (#29b).
 */
public class AnalogDeviceBlock extends BaseEntityBlock implements IElnConnectable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    private final AnalogDeviceType type;

    public AnalogDeviceBlock(AnalogDeviceType type, Properties properties) {
        super(properties);
        this.type = type;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public AnalogDeviceType getDeviceType() {
        return type;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public boolean canConnectOnFace(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return direction.getAxis().isHorizontal();
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof AnalogDeviceBlockEntity be)) {
            return InteractionResult.PASS;
        }
        AnalogDeviceCore core = be.getCore();
        if (type == AnalogDeviceType.SIGNAL_BUTTON || type == AnalogDeviceType.SIGNAL_TOGGLE) {
            core.pressButton();
            be.setChanged();
        } else {
            core.cycleParameter();
            be.setChanged();
        }
        player.displayClientMessage(Component.translatable("message.eln.analog.status",
                Component.translatable("block.eln." + type.getId()),
                String.format(Locale.ROOT, "%.2f", core.getOutputVoltageV())), true);
        return InteractionResult.CONSUME;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AnalogDeviceBlockEntity(pos, state);
    }
}
