package mods.eln.furnace;

import mods.eln.blocks.IElnConnectable;
import mods.eln.items.MultimeterItem;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Electrical Furnace block ported from ElectricalAge 1.7.10 ({@code ElectricalFurnaceDescriptor}).
 * <p>
 * Connects electrically on its rear face ({@code FACING.getOpposite()}) and supports
 * heating element, regulator, and thermal insulation upgrades via its GUI.
 */
public class ElectricalFurnaceBlock extends BaseEntityBlock implements IElnConnectable {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private static final VoxelShape SHAPE = Shapes.block();

    public ElectricalFurnaceBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(IElnConnectable.defaultHorizontalConnections(
                this.stateDefinition.any()
                        .setValue(FACING, Direction.NORTH)
                        .setValue(LIT, false)
        ));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
        IElnConnectable.addHorizontalConnectionProperties(builder);
    }

    @Override
    public boolean canConnectOnFace(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return face == state.getValue(FACING).getOpposite();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return IElnConnectable.withHorizontalConnections(
                this.defaultBlockState()
                        .setValue(FACING, context.getHorizontalDirection().getOpposite())
                        .setValue(LIT, false),
                context.getLevel(),
                context.getClickedPos()
        );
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
        return IElnConnectable.withHorizontalConnections(
                state.setValue(FACING, direction.rotate(state.getValue(FACING))),
                level,
                pos
        );
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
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
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof MultimeterItem) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof ElectricalFurnaceBlockEntity furnace && player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer, furnace, pos);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof ElectricalFurnaceBlockEntity furnace) {
                furnace.dropInventory(level, pos);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.eln.electrical_furnace.desc").withStyle(ChatFormatting.GRAY));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ElectricalFurnaceBlockEntity(pos, state);
    }
}
