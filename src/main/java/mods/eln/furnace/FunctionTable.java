package mods.eln.furnace;

/**
 * Piecewise-linear lookup table with optional Y-clamping.
 * <p>
 * Ported from {@code FunctionTable} and {@code FunctionTableYProtect} in ElectricalAge 1.7.10.
 */
public class FunctionTable {
    private final double[] points;
    private final double xMax;
    private final double xMaxInv;
    private final double yMin;
    private final double yMax;

    public FunctionTable(double[] points, double xMax) {
        this(points, xMax, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
    }

    public FunctionTable(double[] points, double xMax, double yMin, double yMax) {
        if (points == null || points.length < 2) {
            throw new IllegalArgumentException("FunctionTable requires at least 2 points");
        }
        if (xMax <= 0.0) {
            throw new IllegalArgumentException("xMax must be positive");
        }
        this.points = points.clone();
        this.xMax = xMax;
        this.xMaxInv = 1.0 / xMax;
        this.yMin = yMin;
        this.yMax = yMax;
    }

    public double getValue(double x) {
        double lx = x * xMaxInv;
        int n = points.length;
        double raw;
        if (lx < 0.0) {
            raw = points[0] + (points[1] - points[0]) * (n - 1) * lx;
        } else if (lx >= 1.0) {
            raw = points[n - 1] + (points[n - 1] - points[n - 2]) * (n - 1) * (lx - 1.0);
        } else {
            lx *= (n - 1);
            int idx = (int) lx;
            double frac = lx - idx;
            raw = points[idx + 1] * frac + points[idx] * (1.0 - frac);
        }
        if (raw > yMax) {
            return yMax;
        }
        if (raw < yMin) {
            return yMin;
        }
        return raw;
    }
}
