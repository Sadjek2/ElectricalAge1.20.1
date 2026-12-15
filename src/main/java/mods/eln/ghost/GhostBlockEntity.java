package mods.eln.ghost;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link GhostBlock}, storing the master block position and group UUID.
 */
public class GhostBlockEntity extends BlockEntity {
    private static final String TAG_MASTER_X = "masterX";
    private static final String TAG_MASTER_Y = "masterY";
    private static final String TAG_MASTER_Z = "masterZ";
    private static final String TAG_HAS_MASTER = "hasMaster";
    private static final String TAG_GROUP_UUID = "groupUuid";

    @Nullable
    private BlockPos masterPos;
    private int groupUuid = 0;

    public GhostBlockEntity(BlockPos pos, BlockState state) {
        super(GhostRegistries.GHOST_BLOCK_ENTITY.get(), pos, state);
    }

    @Nullable
    public BlockPos getMasterPos() {
        return masterPos;
    }

    public int getGroupUuid() {
        return groupUuid;
    }

    public void setMaster(@Nullable BlockPos masterPos, int groupUuid) {
        this.masterPos = masterPos;
        this.groupUuid = groupUuid;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean(TAG_HAS_MASTER, masterPos != null);
        if (masterPos != null) {
            tag.putInt(TAG_MASTER_X, masterPos.getX());
            tag.putInt(TAG_MASTER_Y, masterPos.getY());
            tag.putInt(TAG_MASTER_Z, masterPos.getZ());
        }
        tag.putInt(TAG_GROUP_UUID, groupUuid);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.getBoolean(TAG_HAS_MASTER)) {
            this.masterPos = new BlockPos(
                    tag.getInt(TAG_MASTER_X),
                    tag.getInt(TAG_MASTER_Y),
                    tag.getInt(TAG_MASTER_Z)
            );
        } else {
            this.masterPos = null;
        }
        this.groupUuid = tag.getInt(TAG_GROUP_UUID);
    }
}
