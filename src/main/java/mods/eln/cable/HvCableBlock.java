package mods.eln.cable;

import mods.eln.blocks.IElnConnectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * 6-way surface-mounted high-voltage cable block ({@code 200V}, {@code 800V}, {@code 3200V}).
 * <p>
 * Supports attachment to any of the 6 block faces ({@link #FACING}) and 6-directional
 * electrical/visual connections compatible with {@link mods.eln.blocks.CopperCableBlock}
 * and all {@link IElnConnectable} devices.
 */
public class HvCableBlock extends BaseEntityBlock implements IElnConnectable {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty CONN_UP = BlockStateProperties.UP;
    public static final BooleanProperty CONN_DOWN = BlockStateProperties.DOWN;

    public static final Map<Direction, BooleanProperty> ALL_CONN_PROPS = Map.of(
            Direction.NORTH, CONN_NORTH,
            Direction.SOUTH, CONN_SOUTH,
            Direction.EAST, CONN_EAST,
            Direction.WEST, CONN_WEST,
            Direction.UP, CONN_UP,
            Direction.DOWN, CONN_DOWN
    );

    private static final VoxelShape CORE_SHAPE = Block.box(5.5, 5.5, 5.5, 10.5, 10.5, 10.5);

    private static final Map<Direction, VoxelShape> MOUNT_SHAPES = Map.of(
            Direction.DOWN, Block.box(6.0, 0.0, 6.0, 10.0, 5.5, 10.0),
            Direction.UP, Block.box(6.0, 10.5, 6.0, 10.0, 16.0, 10.0),
            Direction.NORTH, Block.box(6.0, 6.0, 0.0, 10.0, 10.0, 5.5),
            Direction.SOUTH, Block.box(6.0, 6.0, 10.5, 10.0, 10.0, 16.0),
            Direction.WEST, Block.box(0.0, 6.0, 6.0, 5.5, 10.0, 10.0),
            Direction.EAST, Block.box(10.5, 6.0, 6.0, 16.0, 10.0, 10.0)
    );

    private static final Map<Direction, VoxelShape> ARM_SHAPES = Map.of(
            Direction.NORTH, Block.box(6.0, 6.0, 0.0, 10.0, 10.0, 6.0),
            Direction.SOUTH, Block.box(6.0, 6.0, 10.0, 10.0, 10.0, 16.0),
            Direction.WEST, Block.box(0.0, 6.0, 6.0, 6.0, 10.0, 10.0),
            Direction.EAST, Block.box(10.0, 6.0, 6.0, 16.0, 10.0, 10.0),
            Direction.UP, Block.box(6.0, 10.0, 6.0, 10.0, 16.0, 10.0),
            Direction.DOWN, Block.box(6.0, 0.0, 6.0, 10.0, 6.0, 10.0)
    );

    private final HvCableTier tier;

    public HvCableBlock(HvCableTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
        BlockState state = this.stateDefinition.any().setValue(FACING, Direction.DOWN);
        for (BooleanProperty prop : ALL_CONN_PROPS.values()) {
            state = state.setValue(prop, false);
        }
        this.registerDefaultState(state);
    }

    public HvCableTier getTier() {
        return tier;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CONN_NORTH, CONN_SOUTH, CONN_EAST, CONN_WEST, CONN_UP, CONN_DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockGetter level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction clickedFace = context.getClickedFace();
        Direction attachedFace = clickedFace.getOpposite();
        if (attachedFace.getAxis().isHorizontal()) {
            BlockPos supportPos = pos.relative(attachedFace);
            BlockState supportState = level.getBlockState(supportPos);
            if (supportState.getBlock() instanceof IElnConnectable
                    || !supportState.isFaceSturdy(level, supportPos, clickedFace)) {
                attachedFace = Direction.DOWN;
            }
        }
        BlockState state = defaultBlockState().setValue(FACING, attachedFace);
        return withAllConnections(state, level, pos);
    }

    @Override
    public BlockState updateShape(
            BlockState state,
            Direction direction,
            BlockState neighborState,
            LevelAccessor level,
            BlockPos pos,
            BlockPos neighborPos
    ) {
        BooleanProperty prop = ALL_CONN_PROPS.get(direction);
        if (prop == null) {
            return state;
        }
        boolean connected = canConnectToNeighbor(level, neighborPos, neighborState, direction);
        return state.setValue(prop, connected);
    }

    private BlockState withAllConnections(BlockState state, BlockGetter level, BlockPos pos) {
        for (var entry : ALL_CONN_PROPS.entrySet()) {
            Direction dir = entry.getKey();
            BlockPos neighborPos = pos.relative(dir);
            BlockState neighborState = level.getBlockState(neighborPos);
            state = state.setValue(entry.getValue(), canConnectToNeighbor(level, neighborPos, neighborState, dir));
        }
        return state;
    }

    private static boolean canConnectToNeighbor(
            BlockGetter level,
            BlockPos neighborPos,
            BlockState neighborState,
            Direction dirToNeighbor
    ) {
        return neighborState.getBlock() instanceof IElnConnectable neighbor
                && neighbor.canConnectOnFace(neighborState, level, neighborPos, dirToNeighbor.getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        BlockState rotated = state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            rotated = rotated.setValue(
                    ALL_CONN_PROPS.get(rotation.rotate(dir)),
                    state.getValue(ALL_CONN_PROPS.get(dir))
            );
        }
        return rotated;
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = Shapes.or(
                CORE_SHAPE,
                MOUNT_SHAPES.getOrDefault(state.getValue(FACING), MOUNT_SHAPES.get(Direction.DOWN))
        );
        for (var entry : ALL_CONN_PROPS.entrySet()) {
            if (state.getValue(entry.getValue())) {
                shape = Shapes.or(shape, ARM_SHAPES.get(entry.getKey()));
            }
        }
        return shape;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HvCableBlockEntity(pos, state);
    }
}
