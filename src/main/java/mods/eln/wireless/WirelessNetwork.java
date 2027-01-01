package mods.eln.wireless;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure-Java 17 channel & range wireless signal bus (#29c).
 * Zero Minecraft/Forge dependencies — directly unit-testable with JUnit 5.
 */
public final class WirelessNetwork {
    public static final int MIN_CHANNEL = 0;
    public static final int MAX_CHANNEL = 15;
    public static final double BASE_RANGE_BLOCKS = 48.0;
    public static final double ANTENNA_BONUS_BLOCKS = 32.0;
    public static final double MAX_ANTENNA_BONUS_BLOCKS = 128.0;

    public record NodeKey(String dimension, int x, int y, int z) {
    }

    public record SignalEntry(int channel, double voltage, double rangeBlocks, boolean repeater) {
    }

    private static final Map<NodeKey, SignalEntry> TRANSMITTERS = new ConcurrentHashMap<>();

    private WirelessNetwork() {
    }

    public static int clampChannel(int channel) {
        return Math.max(MIN_CHANNEL, Math.min(MAX_CHANNEL, channel));
    }

    public static double computeEffectiveRange(int antennaCount) {
        double bonus = Math.min(MAX_ANTENNA_BONUS_BLOCKS, Math.max(0, antennaCount) * ANTENNA_BONUS_BLOCKS);
        return BASE_RANGE_BLOCKS + bonus;
    }

    public static void updateTransmitter(NodeKey key, int channel, double voltage, double rangeBlocks, boolean repeater) {
        TRANSMITTERS.put(key, new SignalEntry(
                clampChannel(channel),
                Math.max(0.0, Math.min(5.0, Double.isFinite(voltage) ? voltage : 0.0)),
                Math.max(0.0, rangeBlocks),
                repeater
        ));
    }

    public static void removeTransmitter(NodeKey key) {
        TRANSMITTERS.remove(key);
    }

    /**
     * Samples the strongest valid signal on {@code channel} reachable by receiver at {@code rxKey}.
     */
    public static double sampleChannel(NodeKey rxKey, int channel, double rxRangeBlocks) {
        int ch = clampChannel(channel);
        double strongest = 0.0;
        for (Map.Entry<NodeKey, SignalEntry> e : TRANSMITTERS.entrySet()) {
            NodeKey txKey = e.getKey();
            SignalEntry entry = e.getValue();
            if (!txKey.dimension().equals(rxKey.dimension()) || txKey.equals(rxKey) || entry.channel() != ch) {
                continue;
            }
            double dx = txKey.x() - rxKey.x();
            double dy = txKey.y() - rxKey.y();
            double dz = txKey.z() - rxKey.z();
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double maxRange = Math.max(entry.rangeBlocks(), rxRangeBlocks);
            if (dist <= maxRange && entry.voltage() > strongest) {
                strongest = entry.voltage();
            }
        }
        return strongest;
    }

    public static void clearAll() {
        TRANSMITTERS.clear();
    }
}
