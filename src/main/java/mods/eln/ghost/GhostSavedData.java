package mods.eln.ghost;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-dimension {@link SavedData} tracking multiblock ghost allocations
 * ({@code ghost/GhostManager.kt} in 1.7.10).
 */
public class GhostSavedData extends SavedData {
    private static final String DATA_NAME = "eln_ghost_manager";
    private static final String TAG_ENTRIES = "entries";

    public record Entry(BlockPos ghostPos, BlockPos masterPos, int groupUuid) {
    }

    private final Map<BlockPos, Entry> ghostMap = new HashMap<>();

    public static GhostSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(GhostSavedData::load, GhostSavedData::new, DATA_NAME);
    }

    public boolean canPlaceGroup(Level level, BlockPos origin, GhostGroup group) {
        for (GhostGroup.GhostOffset offset : group.getElements()) {
            BlockPos target = origin.offset(offset.dx(), offset.dy(), offset.dz());
            if (!level.isInWorldBounds(target) || !level.getBlockState(target).canBeReplaced()) {
                return false;
            }
        }
        return true;
    }

    public boolean placeGroup(ServerLevel level, BlockPos origin, BlockPos masterPos, GhostGroup group, int groupUuid) {
        if (!canPlaceGroup(level, origin, group)) {
            return false;
        }
        for (GhostGroup.GhostOffset offset : group.getElements()) {
            BlockPos target = origin.offset(offset.dx(), offset.dy(), offset.dz());
            level.setBlock(target, GhostRegistries.GHOST_BLOCK.get().defaultBlockState(), 3);
            if (level.getBlockEntity(target) instanceof GhostBlockEntity be) {
                be.setMaster(masterPos, groupUuid);
            }
            ghostMap.put(target.immutable(), new Entry(target.immutable(), masterPos.immutable(), groupUuid));
        }
        setDirty();
        return true;
    }

    public void removeGroupByMaster(ServerLevel level, BlockPos masterPos) {
        List<BlockPos> toRemove = new ArrayList<>();
        for (Entry e : ghostMap.values()) {
            if (e.masterPos().equals(masterPos)) {
                toRemove.add(e.ghostPos());
            }
        }
        for (BlockPos ghostPos : toRemove) {
            ghostMap.remove(ghostPos);
            if (level.getBlockState(ghostPos).getBlock() instanceof GhostBlock) {
                level.removeBlock(ghostPos, false);
            }
        }
        if (!toRemove.isEmpty()) {
            setDirty();
        }
    }

    public int getGhostCount() {
        return ghostMap.size();
    }

    public static GhostSavedData load(CompoundTag tag) {
        GhostSavedData data = new GhostSavedData();
        ListTag list = tag.getList(TAG_ENTRIES, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag item = list.getCompound(i);
            BlockPos ghost = new BlockPos(item.getInt("gx"), item.getInt("gy"), item.getInt("gz"));
            BlockPos master = new BlockPos(item.getInt("mx"), item.getInt("my"), item.getInt("mz"));
            int uuid = item.getInt("uuid");
            data.ghostMap.put(ghost, new Entry(ghost, master, uuid));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Entry e : ghostMap.values()) {
            CompoundTag item = new CompoundTag();
            item.putInt("gx", e.ghostPos().getX());
            item.putInt("gy", e.ghostPos().getY());
            item.putInt("gz", e.ghostPos().getZ());
            item.putInt("mx", e.masterPos().getX());
            item.putInt("my", e.masterPos().getY());
            item.putInt("mz", e.masterPos().getZ());
            item.putInt("uuid", e.groupUuid());
            list.add(item);
        }
        tag.put(TAG_ENTRIES, list);
        return tag;
    }
}
