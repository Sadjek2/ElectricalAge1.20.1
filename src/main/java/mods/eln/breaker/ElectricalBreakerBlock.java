package mods.eln.breaker;

import mods.eln.blocks.IElnConnectable;
import mods.eln.blocks.SurfaceMountHelper;
import mods.eln.items.MultimeterItem;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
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
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Electrical Breaker block.
 * <p>
 * {@code FACING} and {@code FACING.getOpposite()} are the two power terminals (A and B).
 * Automatically trips open on overcurrent (thermal accumulator), overvoltage, or undervoltage.
 * Right-click opens the breaker control and threshold configuration GUI.
 */
public class ElectricalBreakerBlock extends BaseEntityBlock implements IElnConnectable {
    public static final EnumProperty<AttachFace> FACE = SurfaceMountHelper.FACE;
    public static final DirectionProperty FACING = SurfaceMountHelper.FACING;
    public static final BooleanProperty CLOSED = BooleanProperty.create("closed");

    public ElectricalBreakerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(IElnConnectable.defaultHorizontalConnections(
                this.stateDefinition.any()
                        .setValue(FACE, AttachFace.FLOOR)
                        .setValue(FACING, Direction.NORTH)
                        .setValue(CLOSED, false)
        ));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE, FACING, CLOSED);
        IElnConnectable.addHorizontalConnectionProperties(builder);
    }

    @Override
    public boolean canConnectOnFace(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return face == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD)
                || face == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState base = SurfaceMountHelper.withPlacementOrientation(defaultBlockState(), context).setValue(CLOSED, false);
        return IElnConnectable.withHorizontalConnections(base, context.getLevel(), context.getClickedPos());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        BlockState rotated = state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        boolean n = state.getValue(CONN_NORTH);
        boolean e = state.getValue(CONN_EAST);
        boolean s = state.getValue(CONN_SOUTH);
        boolean w = state.getValue(CONN_WEST);
        return switch (rotation) {
            case NONE -> rotated;
            case CLOCKWISE_90 -> rotated.setValue(CONN_NORTH, w).setValue(CONN_EAST, n).setValue(CONN_SOUTH, e).setValue(CONN_WEST, s);
            case CLOCKWISE_180 -> rotated.setValue(CONN_NORTH, s).setValue(CONN_EAST, w).setValue(CONN_SOUTH, n).setValue(CONN_WEST, e);
            case COUNTERCLOCKWISE_90 -> rotated.setValue(CONN_NORTH, e).setValue(CONN_EAST, s).setValue(CONN_SOUTH, w).setValue(CONN_WEST, n);
        };
    }

    @Override
    public BlockState rotate(BlockState state, LevelAccessor level, BlockPos pos, Rotation direction) {
        BlockState rotated = rotate(state, direction);
        rotated = IElnConnectable.withHorizontalConnections(rotated, level, pos);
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
        return IElnConnectable.updateHorizontalConnection(state, level, pos, direction, neighborPos, neighborState);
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
        if (level.getBlockEntity(pos) instanceof ElectricalBreakerBlockEntity breaker
                && player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer, breaker, pos);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SurfaceMountHelper.rotateBox(3.0, 0.0, 0.0, 13.0, 10.0, 16.0, state.getValue(FACE), state.getValue(FACING));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.eln.electrical_breaker").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal(String.format(
                Locale.ROOT,
                "%.0f V nominal, %.0f A thermal trip",
                ElectricalBreakerCore.NOMINAL_VOLTAGE,
                ElectricalBreakerCore.NOMINAL_CURRENT
        )).withStyle(ChatFormatting.DARK_GRAY));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ElectricalBreakerBlockEntity(pos, state);
    }
}
