package mods.eln.mechanical;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * BlockEntity for {@link VerticalHubBlock}, coupling all six shaft directions
 * ({@code NORTH}, {@code SOUTH}, {@code EAST}, {@code WEST}, {@code UP}, {@code DOWN})
 * into a single {@link ShaftNetwork}.
 */
public class VerticalHubBlockEntity extends SimpleShaftBlockEntity {
    private static final List<ShaftDirection> ALL_CONNECTIVITY = List.of(ShaftDirection.values());

    public VerticalHubBlockEntity(BlockPos pos, BlockState state) {
        super(MechanicalRegistries.VERTICAL_HUB_BLOCK_ENTITY.get(), pos, state);
    }

    @Override
    public List<ShaftDirection> getShaftConnectivity() {
        return ALL_CONNECTIVITY;
    }
}
