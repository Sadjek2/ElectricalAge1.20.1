package mods.eln.ore;

/**
 * Metadata and world-generation / block-property specifications for ElectricalAge ores,
 * ported from 1.7.10 {@code OreDescriptor.kt} and adapted for 1.20.1 Y-levels.
 */
public enum ElnOreType {
    LEAD("lead_ore", "deepslate_lead_ore", 3.0f, 4.5f, 5.0f, 8, 3, 9, -64, 24),
    TUNGSTEN("tungsten_ore", "deepslate_tungsten_ore", 3.0f, 4.5f, 5.0f, 6, 3, 9, -64, 32),
    CINNABAR("cinnabar_ore", "deepslate_cinnabar_ore", 3.0f, 4.5f, 5.0f, 3, 3, 9, -64, 32);

    private final String id;
    private final String deepslateId;
    private final float hardness;
    private final float deepslateHardness;
    private final float resistance;
    private final int veinsPerChunk;
    private final int minVeinSize;
    private final int maxVeinSize;
    private final int minY;
    private final int maxY;

    ElnOreType(
            String id,
            String deepslateId,
            float hardness,
            float deepslateHardness,
            float resistance,
            int veinsPerChunk,
            int minVeinSize,
            int maxVeinSize,
            int minY,
            int maxY
    ) {
        this.id = id;
        this.deepslateId = deepslateId;
        this.hardness = hardness;
        this.deepslateHardness = deepslateHardness;
        this.resistance = resistance;
        this.veinsPerChunk = veinsPerChunk;
        this.minVeinSize = minVeinSize;
        this.maxVeinSize = maxVeinSize;
        this.minY = minY;
        this.maxY = maxY;
    }

    /** Returns the registry path of the stone ore variant (e.g. {@code lead_ore}). */
    public String getId() {
        return id;
    }

    /** Returns the registry path of the deepslate ore variant (e.g. {@code deepslate_lead_ore}). */
    public String getDeepslateId() {
        return deepslateId;
    }

    /** Returns block hardness for the stone variant. */
    public float getHardness() {
        return hardness;
    }

    /** Returns block hardness for the deepslate variant. */
    public float getDeepslateHardness() {
        return deepslateHardness;
    }

    /** Returns explosion resistance for both variants. */
    public float getResistance() {
        return resistance;
    }

    /** Returns target veins per chunk (from 1.7.10 {@code spawnRate}). */
    public int getVeinsPerChunk() {
        return veinsPerChunk;
    }

    /** Returns minimum ore vein size. */
    public int getMinVeinSize() {
        return minVeinSize;
    }

    /** Returns maximum ore vein size. */
    public int getMaxVeinSize() {
        return maxVeinSize;
    }

    /** Returns minimum Y generation level. */
    public int getMinY() {
        return minY;
    }

    /** Returns maximum Y generation level. */
    public int getMaxY() {
        return maxY;
    }
}
