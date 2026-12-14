package mods.eln.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.Map;

/**
 * Marker interface and shared visual cable-connection helpers for ELN electrical blocks.
 */
public interface IElnConnectable {
    BooleanProperty CONN_NORTH = BlockStateProperties.NORTH;
    BooleanProperty CONN_SOUTH = BlockStateProperties.SOUTH;
    BooleanProperty CONN_EAST = BlockStateProperties.EAST;
    BooleanProperty CONN_WEST = BlockStateProperties.WEST;

    Map<Direction, BooleanProperty> HORIZONTAL_CONN_PROPS = Map.of(
            Direction.NORTH, CONN_NORTH,
            Direction.SOUTH, CONN_SOUTH,
            Direction.EAST, CONN_EAST,
            Direction.WEST, CONN_WEST
    );

    static void addHorizontalConnectionProperties(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CONN_NORTH, CONN_SOUTH, CONN_EAST, CONN_WEST);
    }

    static BlockState defaultHorizontalConnections(BlockState state) {
        return state
                .setValue(CONN_NORTH, false)
                .setValue(CONN_SOUTH, false)
                .setValue(CONN_EAST, false)
                .setValue(CONN_WEST, false);
    }

    static BlockState withHorizontalConnections(BlockState state, BlockGetter level, BlockPos pos) {
        IElnConnectable self = state.getBlock() instanceof IElnConnectable c ? c : null;
        for (var entry : HORIZONTAL_CONN_PROPS.entrySet()) {
            Direction dir = entry.getKey();
            BlockPos neighborPos = pos.relative(dir);
            BlockState neighborState = level.getBlockState(neighborPos);
            boolean selfOk = self == null || self.canConnectOnFace(state, level, pos, dir);
            boolean neighborOk = neighborState.getBlock() instanceof IElnConnectable neighbor
                    && neighbor.canConnectOnFace(neighborState, level, neighborPos, dir.getOpposite());
            state = state.setValue(entry.getValue(), selfOk && neighborOk);
        }
        return state;
    }

    static BlockState updateHorizontalConnection(BlockState state, BlockGetter level, BlockPos pos,
                                                 Direction dir, BlockPos neighborPos, BlockState neighborState) {
        BooleanProperty prop = HORIZONTAL_CONN_PROPS.get(dir);
        if (prop == null) {
            return state;
        }
        boolean selfOk = !(state.getBlock() instanceof IElnConnectable self) || self.canConnectOnFace(state, level, pos, dir);
        boolean neighborOk = neighborState.getBlock() instanceof IElnConnectable neighbor
                && neighbor.canConnectOnFace(neighborState, level, neighborPos, dir.getOpposite());
        return state.setValue(prop, selfOk && neighborOk);
    }

    static BlockState updateHorizontalConnection(BlockState state, Direction dir, BlockState neighborState) {
        BooleanProperty prop = HORIZONTAL_CONN_PROPS.get(dir);
        if (prop == null) {
            return state;
        }
        return state.setValue(prop, neighborState.getBlock() instanceof IElnConnectable);
    }

    /**
     * Returns {@code true} if this block exposes an electrical port on {@code face}.
     */
    default boolean canConnectOnFace(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return true;
    }

    /**
     * Returns {@code true} if this block is a surface-mounted 6-way cable rendered via
     * {@link CopperCableVisualState} (e.g. 50V copper cable or HV cables), allowing seamless
     * floor/wall/corner transitions between cable tiers.
     */
    default boolean isSurfaceCable() {
        return false;
    }
}
