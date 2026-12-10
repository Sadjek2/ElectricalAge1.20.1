package mods.eln.relaydiode;

import mods.eln.blocks.IElnConnectable;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Electrical Relay block (Low Voltage 50V and Signal 5V variants).
 * <p>
 * {@code FACING} is the signal gate input; {@code FACING.getCounterClockWise()} and
 * {@code FACING.getClockWise()} are power terminals A and B.
 * Right-click opens the NO/NC configuration GUI.
 */
public class ElectricalRelayBlock extends BaseEntityBlock implements IElnConnectable {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty CLOSED = BooleanProperty.create("closed");
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 8.0, 14.0);

    private final ElectricalRelayTier tier;

    public ElectricalRelayBlock(ElectricalRelayTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
        this.registerDefaultState(IElnConnectable.defaultHorizontalConnections(
                this.stateDefinition.any()
                        .setValue(FACING, Direction.NORTH)
                        .setValue(CLOSED, false)
        ));
    }

    public ElectricalRelayTier getTier() {
        return tier;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CLOSED);
        IElnConnectable.addHorizontalConnectionProperties(builder);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockState base = defaultBlockState().setValue(FACING, facing).setValue(CLOSED, false);
        return withRelayConnections(base, facing, context.getLevel(), context.getClickedPos());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState rotate(BlockState state, LevelAccessor level, BlockPos pos, Rotation direction) {
        BlockState rotated = rotate(state, direction);
        rotated = withRelayConnections(rotated, rotated.getValue(FACING), level, pos);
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
        Direction facing = state.getValue(FACING);
        if (!isPortDirection(facing, direction)) {
            var prop = IElnConnectable.HORIZONTAL_CONN_PROPS.get(direction);
            return prop != null ? state.setValue(prop, false) : state;
        }
        return IElnConnectable.updateHorizontalConnection(state, direction, neighborState);
    }

    private static boolean isPortDirection(Direction facing, Direction dir) {
        return dir == facing
                || dir == facing.getCounterClockWise()
                || dir == facing.getClockWise();
    }

    private static BlockState withRelayConnections(BlockState state, Direction facing, LevelAccessor level, BlockPos pos) {
        for (var entry : IElnConnectable.HORIZONTAL_CONN_PROPS.entrySet()) {
            Direction dir = entry.getKey();
            boolean connected = isPortDirection(facing, dir)
                    && level.getBlockState(pos.relative(dir)).getBlock() instanceof IElnConnectable;
            state = state.setValue(entry.getValue(), connected);
        }
        return state;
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
        if (level.getBlockEntity(pos) instanceof ElectricalRelayBlockEntity relay
                && player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer, relay, pos);
        }
        return InteractionResult.CONSUME;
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
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.eln.electrical_relay").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal(String.format(
                Locale.ROOT,
                "%.0f V nominal, Schmitt trigger gate (1.5 V / 3.5 V)",
                tier.nominalVoltage
        )).withStyle(ChatFormatting.DARK_GRAY));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ElectricalRelayBlockEntity(pos, state);
    }
}
