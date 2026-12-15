package mods.eln.advanced;

/**
 * Pure Java 17 core for {@code TreeResinCollector}: passively accumulates resin
 * when mounted on a valid log block, up to {@link #MAX_RESIN_COUNT}.
 */
public class TreeResinCollectorCore {
    public static final double DEFAULT_SECONDS_PER_RESIN = 60.0;
    public static final int MAX_RESIN_COUNT = 16;

    private final double secondsPerResin;
    private double progressSeconds = 0.0;
    private int resinCount = 0;

    public TreeResinCollectorCore() {
        this(DEFAULT_SECONDS_PER_RESIN);
    }

    public TreeResinCollectorCore(double secondsPerResin) {
        if (!Double.isFinite(secondsPerResin) || secondsPerResin <= 0.0) {
            throw new IllegalArgumentException("secondsPerResin must be positive");
        }
        this.secondsPerResin = secondsPerResin;
    }

    public void tick(double dtSeconds, boolean mountedOnLog) {
        if (!mountedOnLog || dtSeconds <= 0.0 || !Double.isFinite(dtSeconds) || resinCount >= MAX_RESIN_COUNT) {
            return;
        }
        progressSeconds += dtSeconds;
        while (progressSeconds >= secondsPerResin && resinCount < MAX_RESIN_COUNT) {
            progressSeconds -= secondsPerResin;
            resinCount++;
        }
        if (resinCount >= MAX_RESIN_COUNT) {
            progressSeconds = 0.0;
        }
    }

    public int harvestAll() {
        int out = resinCount;
        resinCount = 0;
        return out;
    }

    public int getResinCount() {
        return resinCount;
    }

    public void setResinCount(int resinCount) {
        this.resinCount = Math.max(0, Math.min(MAX_RESIN_COUNT, resinCount));
    }

    public double getProgressSeconds() {
        return progressSeconds;
    }

    public void setProgressSeconds(double progressSeconds) {
        this.progressSeconds = Double.isFinite(progressSeconds) && progressSeconds > 0.0 ? progressSeconds : 0.0;
    }
}
