package mods.eln.gridnode;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * Regression test for issue #24: {@link GridPoleBlockEntity} must manage its own
 * {@code WorldCircuitManager} lifecycle (register on load, unregister on removal / chunk unload,
 * refresh connections on state change); otherwise poles never attach to the {@code Simulator}.
 */
class GridPoleLifecycleContractTest {

    @Test
    void gridPoleBlockEntityDeclaresWorldCircuitLifecycleHooks() {
        assertDoesNotThrow(() -> GridPoleBlockEntity.class.getDeclaredMethod("onLoad"),
                "GridPoleBlockEntity must override onLoad() to register with WorldCircuitManager");
        assertDoesNotThrow(() -> GridPoleBlockEntity.class.getDeclaredMethod("setRemoved"),
                "GridPoleBlockEntity must override setRemoved() to unregister from WorldCircuitManager");
        assertDoesNotThrow(() -> GridPoleBlockEntity.class.getDeclaredMethod("onChunkUnloaded"),
                "GridPoleBlockEntity must override onChunkUnloaded() to unregister from WorldCircuitManager");
        assertDoesNotThrow(() -> GridPoleBlockEntity.class.getDeclaredMethod(
                        "setBlockState", net.minecraft.world.level.block.state.BlockState.class),
                "GridPoleBlockEntity must override setBlockState() to refresh WorldCircuitManager connections");
    }
}
