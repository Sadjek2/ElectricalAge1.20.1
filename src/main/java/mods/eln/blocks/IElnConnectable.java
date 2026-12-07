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
        for (var entry : HORIZONTAL_CONN_PROPS.entrySet()) {
            boolean connected = level.getBlockState(pos.relative(entry.getKey())).getBlock() instanceof IElnConnectable;
            state = state.setValue(entry.getValue(), connected);
        }
        return state;
    }

    static BlockState updateHorizontalConnection(BlockState state, Direction dir, BlockState neighborState) {
        BooleanProperty prop = HORIZONTAL_CONN_PROPS.get(dir);
        if (prop == null) {
            return state;
        }
        return state.setValue(prop, neighborState.getBlock() instanceof IElnConnectable);
    }
}
