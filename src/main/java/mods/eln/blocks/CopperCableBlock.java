package mods.eln.blocks;

import mods.eln.node.ElnNodeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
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
 * Surface-mounted 3D Copper Cable block (inspired by ELN 1.7.10 SixNode cables)
 * that attaches to floor, ceiling, or walls and connects to adjacent ELN blocks.
 */
public class CopperCableBlock extends BaseEntityBlock implements IElnConnectable {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final DirectionProperty UP_ALIGN = DirectionProperty.create(
            "up_align",
            Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST
    );
    public static final BooleanProperty TERMINAL = BooleanProperty.create("terminal");

    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;

    private static final Map<Direction, BooleanProperty> DIR_TO_PROP = Map.of(
            Direction.NORTH, NORTH,
            Direction.SOUTH, SOUTH,
            Direction.EAST, EAST,
            Direction.WEST, WEST,
            Direction.UP, UP,
            Direction.DOWN, DOWN
    );

    private static final Map<Direction, VoxelShape> CORE_SHAPES = Map.of(
            Direction.DOWN, Block.box(6.75, 0.0, 6.75, 9.25, 1.5, 9.25),
            Direction.UP, Block.box(6.75, 14.5, 6.75, 9.25, 16.0, 9.25),
            Direction.NORTH, Block.box(6.75, 6.75, 0.0, 9.25, 9.25, 1.5),
            Direction.SOUTH, Block.box(6.75, 6.75, 14.5, 9.25, 9.25, 16.0),
            Direction.WEST, Block.box(0.0, 6.75, 6.75, 1.5, 9.25, 9.25),
            Direction.EAST, Block.box(14.5, 6.75, 6.75, 16.0, 9.25, 9.25)
    );

    private static final Map<Direction, VoxelShape> ARM_SHAPES = Map.of(
            Direction.NORTH, Block.box(7.0, 0.0, 0.0, 9.0, 1.5, 7.0),
            Direction.SOUTH, Block.box(7.0, 0.0, 9.0, 9.0, 1.5, 16.0),
            Direction.WEST, Block.box(0.0, 0.0, 7.0, 7.0, 1.5, 9.0),
            Direction.EAST, Block.box(9.0, 0.0, 7.0, 16.0, 1.5, 9.0),
            Direction.UP, Block.box(7.0, 1.25, 7.0, 9.0, 16.0, 9.0),
            Direction.DOWN, Block.box(7.0, 0.0, 7.0, 9.0, 14.0, 9.0)
    );

    private static final Map<Direction, VoxelShape> WALL_UP_SHAPES = Map.of(
            Direction.NORTH, Shapes.or(Block.box(7.0, 0.0, 0.0, 9.0, 1.5, 7.0), Block.box(7.0, 0.0, 0.0, 9.0, 16.0, 1.25)),
            Direction.SOUTH, Shapes.or(Block.box(7.0, 0.0, 9.0, 9.0, 1.5, 16.0), Block.box(7.0, 0.0, 14.75, 9.0, 16.0, 16.0)),
            Direction.WEST, Shapes.or(Block.box(0.0, 0.0, 7.0, 7.0, 1.5, 9.0), Block.box(0.0, 0.0, 7.0, 1.25, 16.0, 9.0)),
            Direction.EAST, Shapes.or(Block.box(9.0, 0.0, 7.0, 16.0, 1.5, 9.0), Block.box(14.75, 0.0, 7.0, 16.0, 16.0, 9.0))
    );

    public CopperCableBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.DOWN)
                .setValue(UP_ALIGN, Direction.DOWN)
                .setValue(TERMINAL, true)
                .setValue(NORTH, false)
                .setValue(SOUTH, false)
                .setValue(EAST, false)
                .setValue(WEST, false)
                .setValue(UP, false)
                .setValue(DOWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, UP_ALIGN, TERMINAL, NORTH, SOUTH, EAST, WEST, UP, DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockGetter level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction attachedFace = context.getClickedFace().getOpposite();
        BlockState state = defaultBlockState().setValue(FACING, attachedFace);
        for (Direction dir : Direction.values()) {
            state = state.setValue(DIR_TO_PROP.get(dir), canConnectTo(level, pos.relative(dir)));
        }
        state = state.setValue(UP_ALIGN, computeUpAlign(state, level.getBlockState(pos.above())));
        return state.setValue(TERMINAL, countConnections(state) <= 1);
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
        BlockState updated = state.setValue(DIR_TO_PROP.get(direction), neighborState.getBlock() instanceof IElnConnectable);
        if (direction == Direction.UP) {
            updated = updated.setValue(UP_ALIGN, computeUpAlign(updated, neighborState));
        }
        return updated.setValue(TERMINAL, countConnections(updated) <= 1);
    }

    private static Direction computeUpAlign(BlockState state, BlockState aboveState) {
        if (state.getValue(FACING) == Direction.DOWN
                && state.getValue(UP)
                && aboveState.getBlock() instanceof CopperCableBlock) {
            Direction aboveFacing = aboveState.getValue(FACING);
            if (aboveFacing.getAxis().isHorizontal()) {
                return aboveFacing;
            }
        }
        return Direction.DOWN;
    }

    private static int countConnections(BlockState state) {
        int count = 0;
        for (BooleanProperty prop : DIR_TO_PROP.values()) {
            if (state.getValue(prop)) {
                count++;
            }
        }
        return count;
    }

    private static boolean canConnectTo(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof IElnConnectable;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = CORE_SHAPES.getOrDefault(state.getValue(FACING), CORE_SHAPES.get(Direction.DOWN));
        if (state.getValue(FACING) == Direction.DOWN) {
            for (var entry : DIR_TO_PROP.entrySet()) {
                if (state.getValue(entry.getValue())) {
                    if (entry.getKey() == Direction.UP && state.getValue(UP_ALIGN) != Direction.DOWN) {
                        shape = Shapes.or(shape, WALL_UP_SHAPES.get(state.getValue(UP_ALIGN)));
                    } else {
                        shape = Shapes.or(shape, ARM_SHAPES.get(entry.getKey()));
                    }
                }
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
        return new ElnNodeBlockEntity(pos, state);
    }
}
