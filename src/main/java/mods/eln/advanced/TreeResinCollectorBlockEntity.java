package mods.eln.advanced;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@link BlockEntity} for {@link TreeResinCollectorBlock}.
 */
public class TreeResinCollectorBlockEntity extends BlockEntity {
    private static final String TAG_COUNT = "ResinCount";
    private static final String TAG_PROGRESS = "ResinProgress";

    private final TreeResinCollectorCore core = new TreeResinCollectorCore();

    public TreeResinCollectorBlockEntity(BlockPos pos, BlockState state) {
        super(AdvancedRegistries.TREE_RESIN_COLLECTOR_BLOCK_ENTITY.get(), pos, state);
    }

    public TreeResinCollectorCore getCore() {
        return core;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TreeResinCollectorBlockEntity be) {
        if (level.isClientSide()) {
            return;
        }
        Direction attachedDir = state.hasProperty(TreeResinCollectorBlock.FACING)
                ? state.getValue(TreeResinCollectorBlock.FACING).getOpposite()
                : Direction.SOUTH;
        boolean onLog = level.getBlockState(pos.relative(attachedDir)).is(BlockTags.LOGS);
        int before = be.core.getResinCount();
        be.core.tick(0.05, onLog);
        if (be.core.getResinCount() != before) {
            be.setChanged();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt(TAG_COUNT, core.getResinCount());
        tag.putDouble(TAG_PROGRESS, core.getProgressSeconds());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_COUNT)) {
            core.setResinCount(tag.getInt(TAG_COUNT));
        }
        if (tag.contains(TAG_PROGRESS)) {
            core.setProgressSeconds(tag.getDouble(TAG_PROGRESS));
        }
    }
}
