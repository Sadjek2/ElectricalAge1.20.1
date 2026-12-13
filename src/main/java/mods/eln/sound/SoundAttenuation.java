package mods.eln.sound;

/**
 * Pure Java 17 acoustic attenuation utilities ported from ElectricalAge 1.7.10
 * ({@code SoundCommand.kt} and {@code SoundClient.kt}).
 *
 * <p>Provides distance rolloff between {@code rangeNominal} and {@code rangeMax},
 * obstacle attenuation via {@code blockFactor}, and standard range presets
 * without depending on Minecraft or Forge APIs.
 */
public final class SoundAttenuation {

    /**
     * Standard sound propagation presets matching 1.7.10 {@code SoundCommand.kt}.
     */
    public enum RangePreset {
        VERY_SMALL(2.0f, 4.0f, 10.0f),
        SMALL(2.0f, 8.0f, 3.0f),
        MID(4.0f, 16.0f, 1.0f),
        FAR(8.0f, 48.0f, 0.3f);

        private final float rangeNominal;
        private final float rangeMax;
        private final float blockFactor;

        RangePreset(float rangeNominal, float rangeMax, float blockFactor) {
            this.rangeNominal = rangeNominal;
            this.rangeMax = rangeMax;
            this.blockFactor = blockFactor;
        }

        public float getRangeNominal() {
            return rangeNominal;
        }

        public float getRangeMax() {
            return rangeMax;
        }

        public float getBlockFactor() {
            return blockFactor;
        }
    }

    private SoundAttenuation() {
    }

    /**
     * Computes squared Euclidean distance between two 3D points.
     */
    public static double computeSquaredDistance(
            double x1, double y1, double z1,
            double x2, double y2, double z2) {
        double dx = x1 - x2;
        double dy = y1 - y2;
        double dz = z1 - z2;
        return dx * dx + dy * dy + dz * dz;
    }

    /**
     * Computes Euclidean distance between two 3D points.
     */
    public static double computeDistance(
            double x1, double y1, double z1,
            double x2, double y2, double z2) {
        return Math.sqrt(computeSquaredDistance(x1, y1, z1, x2, y2, z2));
    }

    /**
     * Returns {@code true} if the distance is non-negative and strictly below {@code rangeMax}.
     */
    public static boolean isWithinRange(double distance, float rangeMax) {
        return Double.isFinite(distance) && Float.isFinite(rangeMax)
                && rangeMax > 0.0f
                && distance >= 0.0
                && distance < rangeMax;
    }

    /**
     * Computes linear distance attenuation factor in {@code [0, 1]}:
     * {@code 1.0} up to {@code rangeNominal}, linearly decaying to {@code 0.0} at {@code rangeMax}.
     * Returns {@code 0.0f} for non-finite inputs, negative distances, or invalid ranges
     * ({@code rangeNominal < 0}, {@code rangeMax <= 0}, or {@code rangeNominal >= rangeMax}).
     */
    public static float computeDistanceFactor(double distance, float rangeNominal, float rangeMax) {
        if (!Double.isFinite(distance) || !Float.isFinite(rangeNominal) || !Float.isFinite(rangeMax)) {
            return 0.0f;
        }
        if (distance < 0.0 || rangeNominal < 0.0f || rangeMax <= 0.0f || rangeNominal >= rangeMax) {
            return 0.0f;
        }
        if (distance >= rangeMax) {
            return 0.0f;
        }
        if (distance <= rangeNominal) {
            return 1.0f;
        }
        double span = (double) rangeMax - (double) rangeNominal;
        float factor = (float) ((rangeMax - distance) / span);
        return Math.max(0.0f, Math.min(1.0f, factor));
    }

    /**
     * Computes obstacle attenuation factor {@code (1 / (1 + obstacleWeight * blockFactor))^2}
     * matching {@code SoundClient.kt}.
     */
    public static float computeObstacleFactor(float obstacleWeight, float blockFactor) {
        if (!Float.isFinite(obstacleWeight) || !Float.isFinite(blockFactor)) {
            return 0.0f;
        }
        float clampedWeight = Math.max(0.0f, obstacleWeight);
        float clampedFactor = Math.max(0.0f, blockFactor);
        float inv = 1.0f / (1.0f + clampedWeight * clampedFactor);
        return inv * inv;
    }

    /**
     * Computes the final attenuated volume combining base volume, distance rolloff, and obstacle damping.
     */
    public static float computeAttenuatedVolume(
            float baseVolume,
            double distance,
            float obstacleWeight,
            float rangeNominal,
            float rangeMax,
            float blockFactor) {
        if (!Float.isFinite(baseVolume) || baseVolume <= 0.0f
                || !Double.isFinite(distance) || distance < 0.0) {
            return 0.0f;
        }
        float distanceFactor = computeDistanceFactor(distance, rangeNominal, rangeMax);
        if (distanceFactor <= 0.0f) {
            return 0.0f;
        }
        float obstacleFactor = computeObstacleFactor(obstacleWeight, blockFactor);
        float result = baseVolume * distanceFactor * obstacleFactor;
        return result > 0.0f ? result : 0.0f;
    }

    /**
     * Computes the final attenuated volume using a {@link RangePreset}.
     */
    public static float computeAttenuatedVolume(
            float baseVolume,
            double distance,
            float obstacleWeight,
            RangePreset preset) {
        if (preset == null) {
            return 0.0f;
        }
        return computeAttenuatedVolume(
                baseVolume,
                distance,
                obstacleWeight,
                preset.getRangeNominal(),
                preset.getRangeMax(),
                preset.getBlockFactor()
        );
    }

    /**
     * Computes the final attenuated volume between two 3D positions using a {@link RangePreset}.
     */
    public static float computeAttenuatedVolume(
            float baseVolume,
            double sourceX, double sourceY, double sourceZ,
            double listenerX, double listenerY, double listenerZ,
            float obstacleWeight,
            RangePreset preset) {
        double distance = computeDistance(sourceX, sourceY, sourceZ, listenerX, listenerY, listenerZ);
        return computeAttenuatedVolume(baseVolume, distance, obstacleWeight, preset);
    }
}
