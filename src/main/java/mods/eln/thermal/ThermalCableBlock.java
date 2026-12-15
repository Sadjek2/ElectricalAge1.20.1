package mods.eln.thermal;

import mods.eln.blocks.CopperCableVisualState;
import mods.eln.blocks.IElnConnectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * 6-way surface-mounted Copper Thermal Cable block ({@code sixnode/thermalcable} in 1.7.10).
 * <p>
 * Shares the surface-mounted geometry ({@link CopperCableVisualState} +
 * {@link mods.eln.client.model.CopperCableBakedModel}) with warm copper tinting
 * and pure conductive thermal transfer via {@link ThermalCableBlockEntity}.
 */
public class ThermalCableBlock extends BaseEntityBlock implements IElnConnectable {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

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

    private static final Map<Direction, VoxelShape> COMPACT_CORNER_SHAPES = Map.of(
            Direction.NORTH, Block.box(7.0, 0.0, 0.0, 9.0, 1.5, 1.5),
            Direction.SOUTH, Block.box(7.0, 0.0, 14.5, 9.0, 1.5, 16.0),
            Direction.WEST, Block.box(0.0, 0.0, 7.0, 1.5, 1.5, 9.0),
            Direction.EAST, Block.box(14.5, 0.0, 7.0, 16.0, 1.5, 9.0)
    );

    public ThermalCableBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.DOWN));
    }

    @Override
    public boolean isSurfaceCable() {
        return true;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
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
        return defaultBlockState().setValue(FACING, attachedFace);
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
        if (level instanceof Level lvl && lvl.isClientSide()) {
            if (lvl.getBlockEntity(pos) instanceof ThermalCableBlockEntity cable) {
                cable.requestModelDataUpdate();
            }
            lvl.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL_IMMEDIATE);
        }
        return state;
    }

    @Override
    public void neighborChanged(
            BlockState state,
            Level level,
            BlockPos pos,
            Block neighborBlock,
            BlockPos neighborPos,
            boolean movedByPiston
    ) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (level.isClientSide()) {
            if (level.getBlockEntity(pos) instanceof ThermalCableBlockEntity cable) {
                cable.requestModelDataUpdate();
            }
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL_IMMEDIATE);
        }
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        CopperCableVisualState vis = CopperCableVisualState.compute(level, pos, state);
        if (vis.compactCorner()) {
            return COMPACT_CORNER_SHAPES.getOrDefault(vis.downAlign(), CORE_SHAPES.get(Direction.DOWN));
        }
        VoxelShape shape = CORE_SHAPES.getOrDefault(vis.facing(), CORE_SHAPES.get(Direction.DOWN));
        if (vis.facing() == Direction.DOWN) {
            for (Direction dir : Direction.values()) {
                if (vis.hasConnection(dir)) {
                    if (dir == Direction.UP && vis.upAlign() != Direction.DOWN) {
                        shape = Shapes.or(shape, WALL_UP_SHAPES.get(vis.upAlign()));
                    } else if (dir == Direction.DOWN && vis.downAlign() != Direction.DOWN) {
                        shape = Shapes.or(shape, ARM_SHAPES.get(vis.downAlign()));
                    } else {
                        shape = Shapes.or(shape, ARM_SHAPES.get(dir));
                    }
                }
            }
        }
        return shape;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThermalCableBlockEntity(pos, state);
    }
}
