package mods.eln.gridnode;

import mods.eln.blocks.IElnConnectable;
import mods.eln.cable.HvCableTier;
import mods.eln.items.MultimeterItem;
import mods.eln.node.WorldCircuitManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * High-voltage overhead grid pole / transmission tower block.
 */
public class GridPoleBlock extends BaseEntityBlock implements IElnConnectable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape POLE_SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 16.0, 12.0);
    private static final VoxelShape TOWER_SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 16.0, 15.0);

    private final GridPoleVariant variant;

    public GridPoleBlock(GridPoleVariant variant, Properties properties) {
        super(properties);
        this.variant = variant;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public GridPoleVariant getVariant() {
        return variant;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public boolean canConnectOnFace(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return variant.exposesGroundPort() && direction.getAxis().isHorizontal();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof GridPoleBlockEntity be) {
            WorldCircuitManager.refreshConnections(level, be);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof GridPoleBlockEntity be) {
                GridWorldRegistry.disconnectAllLinks(level, pos, be, true);
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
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
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof MultimeterItem) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof GridPoleBlockEntity be)
                || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }

        HvCableTier cableTier = GridWorldRegistry.extractCableTier(held);
        if (cableTier != null) {
            GridWorldRegistry.handleCableUse(serverPlayer, level, pos, be, held, cableTier);
            return InteractionResult.CONSUME;
        }

        if (held.is(Items.SHEARS) || (player.isShiftKeyDown() && held.isEmpty())) {
            GridWorldRegistry.disconnectAllLinks(level, pos, be, !player.getAbilities().instabuild);
            serverPlayer.displayClientMessage(Component.translatable("message.eln.grid.disconnected"), true);
            return InteractionResult.CONSUME;
        }

        GridPoleCore core = be.getCore();
        if (variant.exposesGroundPort()) {
            serverPlayer.displayClientMessage(Component.literal(String.format(
                    Locale.ROOT,
                    "[%s] Grid: %.1fV | Ground: %.1fV | Links: %d",
                    variant.registryName(),
                    core.getGridVoltageV(),
                    core.getGroundVoltageV(),
                    be.getLinks().size()
            )), true);
        } else {
            serverPlayer.displayClientMessage(Component.literal(String.format(
                    Locale.ROOT,
                    "[%s] Grid: %.1fV | Links: %d (Range %dm)",
                    variant.registryName(),
                    core.getGridVoltageV(),
                    be.getLinks().size(),
                    variant.connectRange()
            )), true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return variant == GridPoleVariant.TRANSMISSION_TOWER ? TOWER_SHAPE : POLE_SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            @Nullable BlockGetter level,
            List<Component> tooltip,
            TooltipFlag flag
    ) {
        tooltip.add(Component.translatable("tooltip.eln." + variant.registryName())
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.eln.grid.range", variant.connectRange())
                .withStyle(ChatFormatting.DARK_AQUA));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GridPoleBlockEntity(pos, state);
    }
}
