package mods.eln.blocks;

import mods.eln.items.MultimeterItem;
import mods.eln.node.ElnNodeBlockEntity;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Electrical Switch block. Right-click (without Multimeter) opens or closes the circuit.
 */
public class SwitchBlock extends BaseEntityBlock implements IElnConnectable {
    public static final EnumProperty<AttachFace> FACE = SurfaceMountHelper.FACE;
    public static final DirectionProperty FACING = SurfaceMountHelper.FACING;
    public static final BooleanProperty CLOSED = BooleanProperty.create("closed");

    public SwitchBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(IElnConnectable.defaultHorizontalConnections(
                this.stateDefinition.any()
                        .setValue(FACE, AttachFace.FLOOR)
                        .setValue(FACING, Direction.NORTH)
                        .setValue(CLOSED, true)
        ));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE, FACING, CLOSED);
        IElnConnectable.addHorizontalConnectionProperties(builder);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState base = SurfaceMountHelper.withPlacementOrientation(defaultBlockState(), context);
        return withAxialConnections(base, context.getLevel(), context.getClickedPos());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState rotate(BlockState state, LevelAccessor level, BlockPos pos, Rotation direction) {
        BlockState rotated = rotate(state, direction);
        rotated = withAxialConnections(rotated, level, pos);
        if (level instanceof Level lvl && !lvl.isClientSide()
                && lvl.getBlockEntity(pos) instanceof IElnElectricalNode node) {
            WorldCircuitManager.refreshConnections(lvl, node);
        }
        return rotated;
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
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
        Direction forward = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD);
        Direction back = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK);
        if (direction != forward && direction != back) {
            var prop = IElnConnectable.HORIZONTAL_CONN_PROPS.get(direction);
            return prop != null ? state.setValue(prop, false) : state;
        }
        return IElnConnectable.updateHorizontalConnection(state, direction, neighborState);
    }

    private static BlockState withAxialConnections(BlockState state, LevelAccessor level, BlockPos pos) {
        Direction forward = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD);
        Direction back = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK);
        for (var entry : IElnConnectable.HORIZONTAL_CONN_PROPS.entrySet()) {
            Direction dir = entry.getKey();
            boolean connected = (dir == forward || dir == back)
                    && level.getBlockState(pos.relative(dir)).getBlock() instanceof IElnConnectable;
            state = state.setValue(entry.getValue(), connected);
        }
        return state;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SurfaceMountHelper.rotateBox(3.5, 0.0, 2.7, 12.5, 5.5, 13.3, state.getValue(FACE), state.getValue(FACING));
    }

    @Override
    public InteractionResult use(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit
    ) {
        if (player.getItemInHand(hand).getItem() instanceof MultimeterItem) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        boolean next = !state.getValue(CLOSED);
        level.setBlock(pos, state.setValue(CLOSED, next), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6f, next ? 1.0f : 0.7f);
        player.displayClientMessage(
                Component.translatable(next ? "message.eln.switch.closed" : "message.eln.switch.open"),
                true
        );
        return InteractionResult.CONSUME;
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
