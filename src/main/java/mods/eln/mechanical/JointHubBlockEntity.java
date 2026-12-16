package mods.eln.mechanical;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * BlockEntity for {@link JointHubBlock}, coupling all four horizontal shaft directions
 * into a single {@link ShaftNetwork}.
 */
public class JointHubBlockEntity extends SimpleShaftBlockEntity {
    private static final List<ShaftDirection> HORIZONTAL_CONNECTIVITY = List.of(
            ShaftDirection.NORTH,
            ShaftDirection.SOUTH,
            ShaftDirection.EAST,
            ShaftDirection.WEST
    );

    public JointHubBlockEntity(BlockPos pos, BlockState state) {
        super(MechanicalRegistries.JOINT_HUB_BLOCK_ENTITY.get(), pos, state);
    }

    @Override
    public List<ShaftDirection> getShaftConnectivity() {
        return HORIZONTAL_CONNECTIVITY;
    }
}
