package mods.eln.blocks;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.AttachFace;

/**
 * Pure math and port-mapping helpers for 6-surface-mounted {@code SixNode} blocks,
 * isolated from Minecraft {@code Block}/{@code BlockStateProperties} static initialization
 * so they can be unit-tested without bootstrapping registries.
 */
public final class SurfaceMountMath {
    /**
     * Local in-plane port direction relative to the unrotated floor model ({@code facing = NORTH}).
     */
    public enum LocalDir {
        FORWARD,
        BACK,
        LEFT,
        RIGHT
    }

    private SurfaceMountMath() {
    }

    /**
     * Maps a local in-plane direction ({@code FORWARD = -Z} in floor {@code NORTH} model)
     * to the world {@link Direction} for the given {@link AttachFace} and {@code facing}.
     */
    public static Direction getPortDirection(AttachFace face, Direction facing, LocalDir local) {
        return switch (face) {
            case FLOOR -> switch (local) {
                case FORWARD -> facing;
                case BACK -> facing.getOpposite();
                case LEFT -> facing.getCounterClockWise();
                case RIGHT -> facing.getClockWise();
            };
            case CEILING -> switch (local) {
                case FORWARD -> facing.getOpposite();
                case BACK -> facing;
                case LEFT -> facing.getCounterClockWise();
                case RIGHT -> facing.getClockWise();
            };
            case WALL -> switch (local) {
                case FORWARD -> Direction.UP;
                case BACK -> Direction.DOWN;
                case LEFT -> facing.getCounterClockWise();
                case RIGHT -> facing.getClockWise();
            };
        };
    }

    /**
     * Rotates a floor-space box ({@code 0..16}, {@code facing = NORTH})
     * to match Minecraft's {@code blockstates} {@code x} then {@code y} rotation.
     *
     * @return {@code [minX, minY, minZ, maxX, maxY, maxZ]} in {@code 0..16} coordinates
     */
    public static double[] rotateBoxCoords(
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ,
            AttachFace face,
            Direction facing
    ) {
        double x1MinX = minX, x1MaxX = maxX;
        double x1MinY, x1MaxY, x1MinZ, x1MaxZ;
        switch (face) {
            case FLOOR -> {
                x1MinY = minY;
                x1MaxY = maxY;
                x1MinZ = minZ;
                x1MaxZ = maxZ;
            }
            case CEILING -> {
                x1MinY = 16.0 - maxY;
                x1MaxY = 16.0 - minY;
                x1MinZ = 16.0 - maxZ;
                x1MaxZ = 16.0 - minZ;
            }
            case WALL -> {
                x1MinY = 16.0 - maxZ;
                x1MaxY = 16.0 - minZ;
                x1MinZ = minY;
                x1MaxZ = maxY;
            }
            default -> throw new IllegalStateException("Unexpected AttachFace: " + face);
        }

        int ySteps = switch (face) {
            case FLOOR, CEILING -> switch (facing) {
                case NORTH -> 0;
                case EAST -> 1;
                case SOUTH -> 2;
                case WEST -> 3;
                default -> 0;
            };
            case WALL -> switch (facing) {
                case SOUTH -> 0;
                case WEST -> 1;
                case NORTH -> 2;
                case EAST -> 3;
                default -> 0;
            };
        };

        double rMinX = x1MinX, rMaxX = x1MaxX, rMinZ = x1MinZ, rMaxZ = x1MaxZ;
        for (int i = 0; i < ySteps; i++) {
            double nMinX = 16.0 - rMaxZ;
            double nMaxX = 16.0 - rMinZ;
            double nMinZ = rMinX;
            double nMaxZ = rMaxX;
            rMinX = nMinX;
            rMaxX = nMaxX;
            rMinZ = nMinZ;
            rMaxZ = nMaxZ;
        }
        return new double[]{rMinX, x1MinY, rMinZ, rMaxX, x1MaxY, rMaxZ};
    }
}
