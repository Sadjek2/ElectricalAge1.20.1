package mods.eln.gridnode;

import mods.eln.cable.HvCableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/**
 * Persistent record of a single overhead power-line span between two grid poles.
 */
public record GridLinkRecord(BlockPos targetPos, HvCableTier tier, double resistanceOhm, int cableLength) {
    private static final String TAG_X = "X";
    private static final String TAG_Y = "Y";
    private static final String TAG_Z = "Z";
    private static final String TAG_TIER = "Tier";
    private static final String TAG_RES = "Resistance";
    private static final String TAG_LEN = "Length";

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putInt(TAG_X, targetPos.getX());
        tag.putInt(TAG_Y, targetPos.getY());
        tag.putInt(TAG_Z, targetPos.getZ());
        tag.putInt(TAG_TIER, tier.ordinal());
        tag.putDouble(TAG_RES, resistanceOhm);
        tag.putInt(TAG_LEN, cableLength);
        return tag;
    }

    public static GridLinkRecord fromNbt(CompoundTag tag) {
        BlockPos pos = new BlockPos(tag.getInt(TAG_X), tag.getInt(TAG_Y), tag.getInt(TAG_Z));
        HvCableTier[] tiers = HvCableTier.values();
        int ord = tag.getInt(TAG_TIER);
        HvCableTier tier = (ord >= 0 && ord < tiers.length) ? tiers[ord] : HvCableTier.VHV_3200V;
        double res = tag.getDouble(TAG_RES);
        if (!Double.isFinite(res) || res <= 0.0) {
            res = GridPoleCore.computeSpanResistance(tier, Math.max(1, tag.getInt(TAG_LEN)));
        }
        int len = Math.max(1, tag.getInt(TAG_LEN));
        return new GridLinkRecord(pos, tier, res, len);
    }
}
