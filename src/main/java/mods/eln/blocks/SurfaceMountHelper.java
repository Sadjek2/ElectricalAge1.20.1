package mods.eln.blocks;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Shared placement, port-mapping, and {@link VoxelShape} rotation helper for
 * 6-surface-mountable {@code SixNode} blocks ({@link AttachFace} + {@code FACING}).
 */
public final class SurfaceMountHelper {
    public static final EnumProperty<AttachFace> FACE = BlockStateProperties.ATTACH_FACE;
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    /**
     * Local in-plane port direction relative to the unrotated floor model ({@code facing = NORTH}).
     */
    public enum LocalDir {
        FORWARD,
        BACK,
        LEFT,
        RIGHT
    }

    private SurfaceMountHelper() {
    }

    /**
     * Determines {@link AttachFace} from the clicked block face during placement.
     */
    public static AttachFace getPlacementFace(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        if (clicked == Direction.UP) {
            return AttachFace.FLOOR;
        }
        if (clicked == Direction.DOWN) {
            return AttachFace.CEILING;
        }
        return AttachFace.WALL;
    }

    /**
     * Determines horizontal {@code FACING} from the clicked face and player orientation.
     * On walls, {@code FACING} points away from the wall ({@code context.getClickedFace()}).
     */
    public static Direction getPlacementFacing(BlockPlaceContext context, AttachFace face) {
        if (face == AttachFace.WALL) {
            return context.getClickedFace();
        }
        return context.getHorizontalDirection().getOpposite();
    }

    /**
     * Applies placement {@code FACE} and {@code FACING} to {@code baseState}.
     */
    public static BlockState withPlacementOrientation(BlockState baseState, BlockPlaceContext context) {
        AttachFace face = getPlacementFace(context);
        Direction facing = getPlacementFacing(context, face);
        return baseState.setValue(FACE, face).setValue(FACING, facing);
    }

    /**
     * Maps a local in-plane direction ({@code FORWARD = -Z} in floor {@code NORTH} model)
     * to the world {@link Direction} for the given {@link AttachFace} and {@code facing}.
     */
    public static Direction getPortDirection(AttachFace face, Direction facing, LocalDir local) {
        return SurfaceMountMath.getPortDirection(face, facing, SurfaceMountMath.LocalDir.valueOf(local.name()));
    }

    /**
     * Convenience overload reading {@link #FACE} and {@link #FACING} from {@code state}.
     */
    public static Direction getPortDirection(BlockState state, LocalDir local) {
        AttachFace face = state.hasProperty(FACE) ? state.getValue(FACE) : AttachFace.FLOOR;
        Direction facing = state.getValue(FACING);
        return getPortDirection(face, facing, local);
    }

    /**
     * Rotates a floor-space {@link Block#box} ({@code 0..16}, {@code facing = NORTH})
     * to match Minecraft's {@code blockstates} {@code x} then {@code y} rotation.
     */
    public static VoxelShape rotateBox(
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ,
            AttachFace face,
            Direction facing
    ) {
        double[] c = SurfaceMountMath.rotateBoxCoords(minX, minY, minZ, maxX, maxY, maxZ, face, facing);
        return Block.box(c[0], c[1], c[2], c[3], c[4], c[5]);
    }

    /**
     * Rotates {@link #FACING} in {@code state}.
     */
    public static BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /**
     * Mirrors {@link #FACING} in {@code state}.
     */
    public static BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
