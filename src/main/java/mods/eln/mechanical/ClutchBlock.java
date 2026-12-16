package mods.eln.mechanical;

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
 * Mechanical Clutch block ({@code mechanical/Clutch.kt} in 1.7.10).
 * <p>
 * Ports:
 * <ul>
 *     <li>Left ({@code FACING.getClockWise()}) &amp; Right ({@code FACING.getCounterClockWise()}): Mechanical shafts</li>
 *     <li>Front ({@code FACING}) &amp; Back ({@code FACING.getOpposite()}): {@code 0–5 V} clutch control signal</li>
 * </ul>
 */
public class ClutchBlock extends BaseEntityBlock implements IElnConnectable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public ClutchBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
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
        Direction facing = state.getValue(FACING);
        return direction == facing || direction == facing.getOpposite();
    }

    @Override
    public InteractionResult use(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit
    ) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ClutchBlockEntity be) {
            ClutchCore core = be.getCore();
            if (player.isShiftKeyDown()) {
                core.setPinEngaged(!core.isPinEngaged());
                be.setChanged();
            }
            player.displayClientMessage(Component.literal(String.format(
                    Locale.ROOT,
                    "[Clutch] Cmd: %.0f%% | L: %.1f rad/s | R: %.1f rad/s | Pin: %s | %s",
                    core.getLastClutching() * 100.0,
                    core.getLeftShaft().getRads(),
                    core.getRightShaft().getRads(),
                    core.isPinEngaged() ? "ON" : "OFF",
                    core.isSlipping() ? "SLIP" : "LOCKED"
            )), true);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ClutchBlockEntity be) {
            be.disconnectFromShaftNetworks();
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ClutchBlockEntity(pos, state);
    }
}
