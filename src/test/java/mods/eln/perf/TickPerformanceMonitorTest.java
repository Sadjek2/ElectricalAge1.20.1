package mods.eln.perf;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TickPerformanceMonitorTest {

    @AfterEach
    void tearDown() {
        TickPerformanceMonitor.reset();
    }

    @Test
    void recordsEmaPeakAndSamplesAndResetsCleanly() {
        TickPerformanceMonitor.reset();
        assertTrue(TickPerformanceMonitor.getSnapshots().isEmpty());

        TickPerformanceMonitor.recordNanos("FluidPipe", 1_000_000L); // 1.0 ms
        TickPerformanceMonitor.recordNanos("FluidPipe", 3_000_000L); // 3.0 ms
        TickPerformanceMonitor.recordNanos("", 500_000L); // ignored
        TickPerformanceMonitor.recordNanos("FluidPipe", -10L); // ignored

        Map<String, TickPerformanceMonitor.Snapshot> snaps = TickPerformanceMonitor.getSnapshots();
        assertEquals(1, snaps.size());
        TickPerformanceMonitor.Snapshot snap = snaps.get("FluidPipe");
        assertNotNull(snap);
        assertEquals(2L, snap.samples());
        assertEquals(3.0, snap.peakMs(), 1e-6);
        assertTrue(snap.avgMs() > 1.0 && snap.avgMs() < 3.0);

        TickPerformanceMonitor.reset();
        assertTrue(TickPerformanceMonitor.getSnapshots().isEmpty());
    }
}
