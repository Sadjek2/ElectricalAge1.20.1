package mods.eln.gridnode;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure Java 17 math for overhead sagging power-line catenaries and non-crossing
 * phase-pair matching, ported from 1.7.10 {@code GridRender.kt}.
 */
public final class GridCatenaryMath {
    public record Vec3d(double x, double y, double z) {
        public Vec3d subtract(Vec3d other) {
            return new Vec3d(x - other.x, y - other.y, z - other.z);
        }

        public double length() {
            return Math.sqrt(x * x + y * y + z * z);
        }

        public Vec3d normalize() {
            double len = length();
            return len > 1e-9 ? new Vec3d(x / len, y / len, z / len) : new Vec3d(0, 0, 0);
        }

        public double dot(Vec3d other) {
            return x * other.x + y * other.y + z * other.z;
        }
    }

    public record WirePair(Vec3d start1, Vec3d end1, Vec3d start2, Vec3d end2) {
    }

    private GridCatenaryMath() {
    }

    /**
     * Rotates a local model-space point {@code (lx, ly, lz)} (in {@code [0..1]} block space
     * with {@code west = 0 deg}) around the block center {@code (0.5, y, 0.5)} by {@code yRotDeg}
     * clockwise when viewed from above (matching Minecraft blockstate {@code y} rotation).
     */
    public static Vec3d rotateBlockSpacePoint(double lx, double ly, double lz, int yRotDeg) {
        double dx = lx - 0.5;
        double dz = lz - 0.5;
        int norm = ((yRotDeg % 360) + 360) % 360;
        double rx;
        double rz;
        switch (norm) {
            case 90 -> {
                rx = -dz;
                rz = dx;
            }
            case 180 -> {
                rx = -dx;
                rz = -dz;
            }
            case 270 -> {
                rx = dz;
                rz = -dx;
            }
            default -> {
                rx = dx;
                rz = dz;
            }
        }
        return new Vec3d(0.5 + rx, ly, 0.5 + rz);
    }

    /**
     * Chooses straight vs crossed pairing between two two-phase poles so wires never cross.
     */
    public static WirePair selectNonCrossingPairs(Vec3d pA, Vec3d gA, Vec3d pB, Vec3d gB) {
        Vec3d dStraight1 = pA.subtract(pB).normalize();
        Vec3d dStraight2 = gA.subtract(gB).normalize();
        double straightDot = dStraight1.dot(dStraight2);

        Vec3d dCross1 = pA.subtract(gB).normalize();
        Vec3d dCross2 = gA.subtract(pB).normalize();
        double crossDot = dCross1.dot(dCross2);

        if (crossDot < straightDot) {
            return new WirePair(pA, pB, gA, gB);
        }
        return new WirePair(pA, gB, gA, pB);
    }

    /**
     * Computes {@code segments + 1} points along a sagging overhead line between {@code start} and {@code end}.
     */
    public static List<Vec3d> computeCatenaryPoints(Vec3d start, Vec3d end, int segments) {
        int segs = Math.max(2, segments);
        double dx = end.x - start.x;
        double dy = end.y - start.y;
        double dz = end.z - start.z;
        double horizontalDist = Math.sqrt(dx * dx + dz * dz);
        double totalDist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double sag = horizontalDist < 0.05 ? 0.0 : Math.max(0.20, totalDist * 0.032);

        List<Vec3d> points = new ArrayList<>(segs + 1);
        for (int i = 0; i <= segs; i++) {
            double t = i / (double) segs;
            double x = start.x + dx * t;
            double y = start.y + dy * t - 4.0 * sag * t * (1.0 - t);
            double z = start.z + dz * t;
            points.add(new Vec3d(x, y, z));
        }
        return points;
    }
}
