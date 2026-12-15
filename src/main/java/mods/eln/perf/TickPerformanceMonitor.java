package mods.eln.perf;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Pure-Java 17 lightweight rolling-window tick duration monitor for ElectricalAge subsystems.
 * <p>
 * Tracks exponential moving average (EMA), peak duration, and sample count per subsystem.
 */
public final class TickPerformanceMonitor {
    private static final double EMA_ALPHA = 0.05;
    private static final Map<String, Metric> METRICS = new ConcurrentHashMap<>();

    public record Snapshot(String subsystem, double avgMs, double peakMs, long samples) {
    }

    private static final class Metric {
        private final LongAdder samples = new LongAdder();
        private double emaNanos = 0.0;
        private long peakNanos = 0L;

        synchronized void record(long nanos) {
            long clamped = Math.max(0L, nanos);
            if (samples.sum() == 0L) {
                emaNanos = clamped;
            } else {
                emaNanos = emaNanos + EMA_ALPHA * (clamped - emaNanos);
            }
            if (clamped > peakNanos) {
                peakNanos = clamped;
            }
            samples.increment();
        }

        synchronized Snapshot snapshot(String name) {
            return new Snapshot(name, emaNanos / 1_000_000.0, peakNanos / 1_000_000.0, samples.sum());
        }
    }

    private TickPerformanceMonitor() {
    }

    public static void recordNanos(String subsystem, long durationNanos) {
        if (subsystem == null || subsystem.isBlank() || durationNanos < 0L) {
            return;
        }
        METRICS.computeIfAbsent(subsystem, k -> new Metric()).record(durationNanos);
    }

    public static Map<String, Snapshot> getSnapshots() {
        Map<String, Snapshot> out = new LinkedHashMap<>();
        METRICS.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> out.put(e.getKey(), e.getValue().snapshot(e.getKey())));
        return Collections.unmodifiableMap(out);
    }

    public static void reset() {
        METRICS.clear();
    }
}
