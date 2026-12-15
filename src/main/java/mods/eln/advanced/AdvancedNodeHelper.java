package mods.eln.advanced;

import mods.eln.blocks.IElnConnectable;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Shared lifecycle helpers for {@code mods.eln.advanced} electrical blocks.
 */
final class AdvancedNodeHelper {
    private AdvancedNodeHelper() {
    }

    static void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState) {
        if (!level.isClientSide() && oldState.getBlock() != state.getBlock()) {
            if (level.getBlockEntity(pos) instanceof IElnElectricalNode node) {
                WorldCircuitManager.register(level, node);
            }
        }
    }

    static void onNeighborChanged(BlockState state, Level level, BlockPos pos) {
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

    static void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState) {
        if (!level.isClientSide() && !state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof IElnElectricalNode node) {
                WorldCircuitManager.unregister(level, node);
            }
        }
    }
}
