package mods.eln.mechanical;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 4-way horizontal shaft junction/hub block ({@code mechanical/JointHub.kt} in 1.7.10).
 * Connects mechanically on all four horizontal sides ({@code NORTH}, {@code SOUTH}, {@code EAST}, {@code WEST}).
 */
public class JointHubBlock extends BaseEntityBlock {
    public JointHubBlock(Properties properties) {
        super(properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new JointHubBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide()
                ? null
                : createTickerHelper(type, MechanicalRegistries.JOINT_HUB_BLOCK_ENTITY.get(), SimpleShaftBlockEntity::serverTick);
    }
}
