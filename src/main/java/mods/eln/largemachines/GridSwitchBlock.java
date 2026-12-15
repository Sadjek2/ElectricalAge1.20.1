package mods.eln.largemachines;

import mods.eln.blocks.IElnConnectable;
import mods.eln.items.MultimeterItem;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * 51.2 kV Grid Switch block. Left/right: HV terminals; Back: 0-5V signal control.
 */
public class GridSwitchBlock extends BaseEntityBlock implements IElnConnectable {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    public GridSwitchBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(IElnConnectable.defaultHorizontalConnections(
                this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false)
        ));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN);
        IElnConnectable.addHorizontalConnectionProperties(builder);
    }

    @Override
    public boolean canConnectOnFace(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        Direction facing = state.getValue(FACING);
        return face == facing.getClockWise()
                || face == facing.getCounterClockWise()
                || face == facing.getOpposite();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState base = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        return IElnConnectable.withHorizontalConnections(base, context.getLevel(), context.getClickedPos());
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return IElnConnectable.withHorizontalConnections(state, level, pos);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide() && oldState.getBlock() != state.getBlock() && level.getBlockEntity(pos) instanceof IElnElectricalNode node) {
            WorldCircuitManager.register(level, node);
        }
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        if (!level.isClientSide()) {
            BlockState updated = IElnConnectable.withHorizontalConnections(state, level, pos);
            if (!updated.equals(state)) {
                level.setBlock(pos, updated, Block.UPDATE_CLIENTS);
            }
            if (level.getBlockEntity(pos) instanceof IElnElectricalNode node) {
                WorldCircuitManager.refreshConnections(level, node);
            }
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!level.isClientSide() && !state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof IElnElectricalNode node) {
            WorldCircuitManager.unregister(level, node);
        }
        super.onRemove(state, level, pos, newState, isMoving);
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
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.getItemInHand(hand).getItem() instanceof MultimeterItem) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof GridSwitchBlockEntity be) {
            if (player.isShiftKeyDown()) {
                be.getCore().setSignalControlEnabled(!be.getCore().isSignalControlEnabled());
                be.setChanged();
                player.displayClientMessage(Component.literal("Grid Switch: " + (be.getCore().isSignalControlEnabled() ? "0-5V Signal" : "Manual")), true);
            } else {
                boolean nextClosed = !be.getCore().isManualClosed();
                be.getCore().setManualClosed(nextClosed);
                be.setChanged();
                level.setBlock(pos, state.setValue(OPEN, !be.getCore().isClosed()), Block.UPDATE_ALL);
                player.displayClientMessage(Component.literal("Grid Switch: " + (be.getCore().isClosed() ? "CLOSED" : "OPEN")), true);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GridSwitchBlockEntity(pos, state);
    }
}
