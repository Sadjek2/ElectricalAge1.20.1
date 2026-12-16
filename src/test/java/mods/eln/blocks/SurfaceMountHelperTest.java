package mods.eln.blocks;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.AttachFace;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfaceMountHelperTest {
    @Test
    void portDirectionsAreMutuallyOppositeAndOrthogonalOnAllSurfaces() {
        for (AttachFace face : AttachFace.values()) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                Direction fwd = SurfaceMountMath.getPortDirection(face, facing, SurfaceMountMath.LocalDir.FORWARD);
                Direction back = SurfaceMountMath.getPortDirection(face, facing, SurfaceMountMath.LocalDir.BACK);
                Direction left = SurfaceMountMath.getPortDirection(face, facing, SurfaceMountMath.LocalDir.LEFT);
                Direction right = SurfaceMountMath.getPortDirection(face, facing, SurfaceMountMath.LocalDir.RIGHT);

                assertEquals(fwd.getOpposite(), back, "FORWARD/BACK must be opposite for " + face + " " + facing);
                assertEquals(left.getOpposite(), right, "LEFT/RIGHT must be opposite for " + face + " " + facing);
                assertTrue(fwd.getAxis() != left.getAxis(), "FORWARD and LEFT must be orthogonal for " + face + " " + facing);

                if (face == AttachFace.WALL) {
                    assertEquals(Direction.UP, fwd);
                    assertEquals(Direction.DOWN, back);
                }
            }
        }
    }

    @Test
    void rotateBoxFlushesAgainstAttachedSurfaceAndKeepsBoundsInUnitCube() {
        // Wall mounted facing SOUTH (attached to NORTH wall at z=0)
        double[] northWall = SurfaceMountMath.rotateBoxCoords(3, 0, 3, 13, 3, 13, AttachFace.WALL, Direction.SOUTH);
        assertEquals(0.0, northWall[2], 1e-6);
        assertEquals(3.0, northWall[5], 1e-6);

        // Wall mounted facing WEST (attached to EAST wall at x=16)
        double[] eastWall = SurfaceMountMath.rotateBoxCoords(3, 0, 3, 13, 3, 13, AttachFace.WALL, Direction.WEST);
        assertEquals(13.0, eastWall[0], 1e-6);
        assertEquals(16.0, eastWall[3], 1e-6);

        // Ceiling mounted (attached to y=16)
        double[] ceiling = SurfaceMountMath.rotateBoxCoords(3, 0, 3, 13, 3, 13, AttachFace.CEILING, Direction.NORTH);
        assertEquals(13.0, ceiling[1], 1e-6);
        assertEquals(16.0, ceiling[4], 1e-6);
    }
}
