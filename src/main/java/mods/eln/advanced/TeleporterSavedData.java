package mods.eln.advanced;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-level registry of {@link TeleporterBlockEntity} endpoints grouped by channel (0..9).
 */
public class TeleporterSavedData extends SavedData {
    private static final String DATA_NAME = "eln_teleporters";
    private final Map<Integer, List<BlockPos>> channels = new HashMap<>();

    public static TeleporterSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TeleporterSavedData::load, TeleporterSavedData::new, DATA_NAME);
    }

    public void register(int channel, BlockPos pos) {
        BlockPos immutable = pos.immutable();
        List<BlockPos> list = channels.computeIfAbsent(channel, k -> new ArrayList<>());
        if (!list.contains(immutable)) {
            list.add(immutable);
            setDirty();
        }
    }

    public void unregister(int channel, BlockPos pos) {
        List<BlockPos> list = channels.get(channel);
        if (list != null && list.remove(pos)) {
            if (list.isEmpty()) {
                channels.remove(channel);
            }
            setDirty();
        }
    }

    @Nullable
    public BlockPos findDestination(int channel, BlockPos sourcePos) {
        List<BlockPos> list = channels.get(channel);
        if (list == null) {
            return null;
        }
        for (BlockPos candidate : list) {
            if (!candidate.equals(sourcePos)) {
                return candidate;
            }
        }
        return null;
    }

    private static TeleporterSavedData load(CompoundTag tag) {
        TeleporterSavedData data = new TeleporterSavedData();
        ListTag entries = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompound(i);
            int ch = entry.getInt("Channel");
            BlockPos pos = new BlockPos(entry.getInt("X"), entry.getInt("Y"), entry.getInt("Z"));
            data.channels.computeIfAbsent(ch, k -> new ArrayList<>()).add(pos);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag entries = new ListTag();
        for (Map.Entry<Integer, List<BlockPos>> e : channels.entrySet()) {
            for (BlockPos pos : e.getValue()) {
                CompoundTag entry = new CompoundTag();
                entry.putInt("Channel", e.getKey());
                entry.putInt("X", pos.getX());
                entry.putInt("Y", pos.getY());
                entry.putInt("Z", pos.getZ());
                entries.add(entry);
            }
        }
        tag.put("Entries", entries);
        return tag;
    }
}
