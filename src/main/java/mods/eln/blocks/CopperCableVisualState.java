package mods.eln.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelProperty;

/**
 * Pure visual connection and transition state for {@link CopperCableBlock},
 * computed dynamically from neighboring blocks and passed to {@code CopperCableBakedModel}
 * via Forge {@code ModelData} instead of exploding {@code BlockState} permutations.
 */
public record CopperCableVisualState(
        Direction facing,
        int connectionMask,
        Direction upAlign,
        Direction downAlign,
        boolean compactCorner,
        boolean floorTransition,
        boolean sideFloorLeft,
        boolean sideFloorRight,
        boolean terminal
) {
    public static final ModelProperty<CopperCableVisualState> MODEL_PROPERTY = new ModelProperty<>();

    public boolean hasConnection(Direction dir) {
        return (connectionMask & (1 << dir.get3DDataValue())) != 0;
    }

    public static CopperCableVisualState defaultFor(BlockState state) {
        Direction facing = state != null && state.hasProperty(CopperCableBlock.FACING)
                ? state.getValue(CopperCableBlock.FACING)
                : Direction.DOWN;
        return new CopperCableVisualState(
                facing, 0, Direction.DOWN, Direction.DOWN,
                false, false, false, false, true
        );
    }

    public static CopperCableVisualState compute(BlockGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.hasProperty(CopperCableBlock.FACING)
                ? state.getValue(CopperCableBlock.FACING)
                : Direction.DOWN;
        if (level == null || pos == null) {
            return defaultFor(state);
        }

        int mask = 0;
        int count = 0;
        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = pos.relative(dir);
            BlockState neighborState = level.getBlockState(neighborPos);
            if (neighborState.getBlock() instanceof IElnConnectable conn
                    && conn.canConnectOnFace(neighborState, level, neighborPos, dir.getOpposite())) {
                mask |= (1 << dir.get3DDataValue());
                count++;
            }
        }

        Direction upAlign = Direction.DOWN;
        if (facing == Direction.DOWN && (mask & (1 << Direction.UP.get3DDataValue())) != 0) {
            BlockState above = level.getBlockState(pos.above());
            if (isSurfaceCable(above)) {
                Direction aboveFacing = above.getValue(CopperCableBlock.FACING);
                if (aboveFacing.getAxis().isHorizontal()) {
                    upAlign = aboveFacing;
                }
            }
        }

        Direction downAlign = Direction.DOWN;
        if (facing == Direction.DOWN && (mask & (1 << Direction.DOWN.get3DDataValue())) != 0) {
            BlockState below = level.getBlockState(pos.below());
            if (isSurfaceCable(below)) {
                Direction belowFacing = below.getValue(CopperCableBlock.FACING);
                if (belowFacing.getAxis().isHorizontal()) {
                    downAlign = belowFacing;
                }
            }
        }

        boolean compactCorner = false;
        if (facing == Direction.DOWN
                && downAlign != Direction.DOWN
                && (mask & (1 << Direction.DOWN.get3DDataValue())) != 0
                && (mask & (1 << downAlign.get3DDataValue())) != 0) {
            int expectedMask = (1 << Direction.DOWN.get3DDataValue()) | (1 << downAlign.get3DDataValue());
            compactCorner = (mask == expectedMask);
        }

        boolean floorTransition = false;
        boolean sideFloorLeft = false;
        boolean sideFloorRight = false;
        if (facing.getAxis().isHorizontal()) {
            Direction opp = facing.getOpposite();
            if ((mask & (1 << opp.get3DDataValue())) != 0) {
                BlockState oppState = level.getBlockState(pos.relative(opp));
                floorTransition = isSurfaceCable(oppState)
                        && oppState.getValue(CopperCableBlock.FACING) == Direction.DOWN;
            }
            Direction left = facing.getCounterClockWise();
            if ((mask & (1 << left.get3DDataValue())) != 0) {
                BlockState leftState = level.getBlockState(pos.relative(left));
                sideFloorLeft = isSurfaceCable(leftState)
                        && leftState.getValue(CopperCableBlock.FACING) == Direction.DOWN;
            }
            Direction right = facing.getClockWise();
            if ((mask & (1 << right.get3DDataValue())) != 0) {
                BlockState rightState = level.getBlockState(pos.relative(right));
                sideFloorRight = isSurfaceCable(rightState)
                        && rightState.getValue(CopperCableBlock.FACING) == Direction.DOWN;
            }
        }

        return new CopperCableVisualState(
                facing, mask, upAlign, downAlign,
                compactCorner, floorTransition, sideFloorLeft, sideFloorRight,
                count <= 1
        );
    }

    private static boolean isSurfaceCable(BlockState state) {
        return state.getBlock() instanceof IElnConnectable conn
                && conn.isSurfaceCable()
                && state.hasProperty(CopperCableBlock.FACING);
    }
}
