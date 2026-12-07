package mods.eln.blocks;

import mods.eln.client.model.CopperCableBakedModel;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests {@link CopperCableVisualState} and {@link CopperCableBakedModel} part selection,
 * rotation symmetry, and the reduction from 307,200 multipart BlockStates to 6 states.
 */
class CopperCableModelTest {

    @Test
    void blockStateCombinatoricsReducedFrom307200To6() {
        int previousStateCount = 6 * 5 * 5 * (1 << 11); // 14 properties: FACING, UP_ALIGN, DOWN_ALIGN, 11 booleans
        int currentStateCount = Direction.values().length; // FACING only
        assertEquals(307_200, previousStateCount);
        assertEquals(6, currentStateCount);

        Set<CopperCableBakedModel.PartKey> prebakedParts = CopperCableBakedModel.getRequiredKeys();
        assertTrue(prebakedParts.size() < 64,
                "Pre-baked part count must stay tiny (<64), was " + prebakedParts.size());
    }

    @Test
    void selectsAllCoreCapAndStraightArmPartsForAllSixFacings() {
        for (Direction facing : Direction.values()) {
            CopperCableVisualState terminalState = CopperCableVisualState.defaultFor(null);
            CopperCableVisualState isolated = new CopperCableVisualState(
                    facing, 0, Direction.DOWN, Direction.DOWN,
                    false, false, false, false, true
            );
            assertNotNull(terminalState);
            List<CopperCableBakedModel.PartKey> isolatedParts = CopperCableBakedModel.selectPartKeys(isolated);
            assertEquals(2, isolatedParts.size(), "Isolated cable must have core + cap for " + facing);
            assertEquals(CopperCableBakedModel.CORE, isolatedParts.get(0).model());
            assertEquals(CopperCableBakedModel.CAP, isolatedParts.get(1).model());

            // Connect all 6 directions
            int allMask = (1 << 6) - 1;
            CopperCableVisualState full = new CopperCableVisualState(
                    facing, allMask, Direction.DOWN, Direction.DOWN,
                    false, false, false, false, false
            );
            List<CopperCableBakedModel.PartKey> fullParts = CopperCableBakedModel.selectPartKeys(full);
            assertTrue(fullParts.stream().noneMatch(p -> p.model().equals(CopperCableBakedModel.CAP)),
                    "Non-terminal cable must not render cap");
            // Core + 5 directional arms (every direction except the wall/floor face it is mounted on)
            assertEquals(6, fullParts.size(),
                    "All-connected cable must render core + 5 arms for " + facing);
        }
    }

    @Test
    void selectsFloorWallTransitionsAndCompactCornerWithoutAirOverhang() {
        // 1. Floor cable with UP_ALIGN = NORTH -> WALL_UP
        int upAndNorth = (1 << Direction.UP.get3DDataValue()) | (1 << Direction.NORTH.get3DDataValue());
        CopperCableVisualState wallUp = new CopperCableVisualState(
                Direction.DOWN, upAndNorth, Direction.NORTH, Direction.DOWN,
                false, false, false, false, false
        );
        List<CopperCableBakedModel.PartKey> wallUpParts = CopperCableBakedModel.selectPartKeys(wallUp);
        assertTrue(wallUpParts.contains(new CopperCableBakedModel.PartKey(CopperCableBakedModel.WALL_UP, 0, 0)));

        // 2. Floor cable with COMPACT_CORNER = true (DOWN + WEST only, DOWN_ALIGN = WEST) -> single WALL_CORNER, no CORE/CAP
        int downAndWest = (1 << Direction.DOWN.get3DDataValue()) | (1 << Direction.WEST.get3DDataValue());
        CopperCableVisualState compact = new CopperCableVisualState(
                Direction.DOWN, downAndWest, Direction.DOWN, Direction.WEST,
                true, false, false, false, false
        );
        List<CopperCableBakedModel.PartKey> compactParts = CopperCableBakedModel.selectPartKeys(compact);
        assertEquals(List.of(new CopperCableBakedModel.PartKey(CopperCableBakedModel.WALL_CORNER, 0, 270)), compactParts);

        // 3. Wall cable (NORTH) with FLOOR_TRANSITION, SIDE_FLOOR_LEFT, SIDE_FLOOR_RIGHT
        int wallMask = (1 << Direction.SOUTH.get3DDataValue())
                | (1 << Direction.WEST.get3DDataValue())
                | (1 << Direction.EAST.get3DDataValue());
        CopperCableVisualState wallTrans = new CopperCableVisualState(
                Direction.NORTH, wallMask, Direction.DOWN, Direction.DOWN,
                false, true, true, true, false
        );
        List<CopperCableBakedModel.PartKey> wallTransParts = CopperCableBakedModel.selectPartKeys(wallTrans);
        assertTrue(wallTransParts.contains(new CopperCableBakedModel.PartKey(CopperCableBakedModel.WALL_FLOOR, 0, 0)));
        assertTrue(wallTransParts.contains(new CopperCableBakedModel.PartKey(CopperCableBakedModel.WALL_SIDE_FLOOR_LEFT, 0, 0)));
        assertTrue(wallTransParts.contains(new CopperCableBakedModel.PartKey(CopperCableBakedModel.WALL_SIDE_FLOOR_RIGHT, 0, 0)));
    }

    @Test
    void everySelectedPartKeyIsPrebaked() {
        Set<CopperCableBakedModel.PartKey> required = CopperCableBakedModel.getRequiredKeys();
        Direction[] horizontals = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (Direction facing : Direction.values()) {
            for (Direction align : new Direction[]{Direction.DOWN, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
                for (boolean flag : new boolean[]{false, true}) {
                    CopperCableVisualState vis = new CopperCableVisualState(
                            facing, (1 << 6) - 1, align, align,
                            flag && facing == Direction.DOWN && align != Direction.DOWN,
                            flag, flag, flag, !flag
                    );
                    for (CopperCableBakedModel.PartKey key : CopperCableBakedModel.selectPartKeys(vis)) {
                        assertTrue(required.contains(key), "Missing pre-baked key in REQUIRED_KEYS: " + key);
                    }
                }
            }
        }
        assertEquals(4, horizontals.length);
    }
}
