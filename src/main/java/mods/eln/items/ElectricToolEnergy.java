package mods.eln.items;

/**
 * Pure-Java 17 energy math helper for rechargeable ElectricalAge tools.
 * Zero Minecraft/Forge dependencies — directly unit-testable with JUnit 5.
 */
public final class ElectricToolEnergy {
    public static final String TAG_ENERGY = "ElnToolEnergyFe";

    private ElectricToolEnergy() {
    }

    public static int clamp(int energy, int maxEnergy) {
        if (maxEnergy <= 0) {
            return 0;
        }
        return Math.max(0, Math.min(maxEnergy, energy));
    }

    public static boolean canConsume(int currentEnergy, int cost) {
        return cost >= 0 && currentEnergy >= cost;
    }

    public static int consume(int currentEnergy, int maxEnergy, int cost) {
        if (cost <= 0) {
            return clamp(currentEnergy, maxEnergy);
        }
        int clamped = clamp(currentEnergy, maxEnergy);
        return clamped >= cost ? clamped - cost : clamped;
    }

    public static int charge(int currentEnergy, int maxEnergy, int amount) {
        if (amount <= 0) {
            return clamp(currentEnergy, maxEnergy);
        }
        long sum = (long) clamp(currentEnergy, maxEnergy) + amount;
        return (int) Math.min(maxEnergy, sum);
    }

    /**
     * Maps stored energy to vanilla Minecraft durability bar width {@code [0, 13]}.
     */
    public static int getBarWidth(int currentEnergy, int maxEnergy) {
        if (maxEnergy <= 0) {
            return 0;
        }
        return Math.round(13.0f * clamp(currentEnergy, maxEnergy) / maxEnergy);
    }

    /**
     * Returns an RGB bar color shifting from green (full) through amber to red (empty).
     */
    public static int getBarColor(int currentEnergy, int maxEnergy) {
        if (maxEnergy <= 0) {
            return 0xFF3333;
        }
        float ratio = (float) clamp(currentEnergy, maxEnergy) / maxEnergy;
        if (ratio >= 0.5f) {
            return 0x33DD66;
        }
        if (ratio >= 0.2f) {
            return 0xFFAA22;
        }
        return 0xFF3333;
    }

    /**
     * Formats energy percentage {@code [0, 100]}.
     */
    public static int getPercent(int currentEnergy, int maxEnergy) {
        if (maxEnergy <= 0) {
            return 0;
        }
        return Math.round(100.0f * clamp(currentEnergy, maxEnergy) / maxEnergy);
    }
}
