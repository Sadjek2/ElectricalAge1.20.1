package mods.eln.solar;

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
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Solar Panel block supporting 4 variants from ElectricalAge 1.7.10:
 * Small (1x1), Small Rotating (1x1), 2x3 (multiblock), and 2x3 Rotating (multiblock).
 */
public class SolarPanelBlock extends BaseEntityBlock implements IElnConnectable {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    private static final VoxelShape SHAPE_SMALL = Block.box(0.0, 0.0, 0.0, 16.0, 2.0, 16.0);
    private static final VoxelShape SHAPE_SMALL_ROTATING = Shapes.or(
            Block.box(6.0, 0.0, 6.0, 10.0, 8.0, 10.0),
            Block.box(0.0, 7.0, 0.0, 16.0, 11.0, 16.0)
    );
    private static final VoxelShape SHAPE_BIG = Block.box(0.0, 0.0, 0.0, 16.0, 3.0, 16.0);
    private static final VoxelShape SHAPE_BIG_ROTATING = Block.box(0.0, 0.0, 0.0, 16.0, 15.0, 16.0);

    private final SolarPanelTier tier;

    public SolarPanelBlock(SolarPanelTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
        this.registerDefaultState(IElnConnectable.defaultHorizontalConnections(
                this.stateDefinition.any().setValue(FACING, Direction.NORTH)
        ));
    }

    public SolarPanelTier getTier() {
        return tier;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        IElnConnectable.addHorizontalConnectionProperties(builder);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = (tier.multiblock && tier.canRotate)
                ? Direction.NORTH
                : context.getHorizontalDirection().getOpposite();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();

        if (tier.multiblock) {
            for (BlockPos ghostPos : getGhostPositions(pos, facing)) {
                if (!level.isInWorldBounds(ghostPos) || !level.getBlockState(ghostPos).canBeReplaced(context)) {
                    return null;
                }
            }
        }

        BlockState base = defaultBlockState().setValue(FACING, facing);
        return withSolarConnections(base, facing, level, pos);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && tier.multiblock) {
            Direction facing = state.getValue(FACING);
            BlockPos groundPortPos = getGroundPortPos(pos, facing);
            for (BlockPos ghostPos : getGhostPositions(pos, facing)) {
                boolean isGroundPort = ghostPos.equals(groundPortPos);
                BlockState ghostState = SolarRegistries.SOLAR_PANEL_GHOST_BLOCK.get().defaultBlockState();
                level.setBlock(ghostPos, ghostState, Block.UPDATE_ALL);
                if (level.getBlockEntity(ghostPos) instanceof SolarPanelGhostBlockEntity ghostBe) {
                    ghostBe.configure(pos, facing, isGroundPort);
                }
                if (isGroundPort) {
                    BlockState updated = IElnConnectable.withHorizontalConnections(ghostState, level, ghostPos);
                    if (!updated.equals(ghostState)) {
                        level.setBlock(ghostPos, updated, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (!level.isClientSide()) {
                if (level.getBlockEntity(pos) instanceof SolarPanelBlockEntity solar) {
                    solar.dropContents();
                }
                if (tier.multiblock) {
                    Direction facing = state.getValue(FACING);
                    for (BlockPos ghostPos : getGhostPositions(pos, facing)) {
                        if (level.getBlockState(ghostPos).is(SolarRegistries.SOLAR_PANEL_GHOST_BLOCK.get())) {
                            level.removeBlock(ghostPos, false);
                        }
                    }
                }
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        if (tier.multiblock) {
            return state;
        }
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState rotate(BlockState state, LevelAccessor level, BlockPos pos, Rotation direction) {
        if (tier.multiblock) {
            return state;
        }
        BlockState rotated = rotate(state, direction);
        rotated = withSolarConnections(rotated, rotated.getValue(FACING), level, pos);
        if (level instanceof Level lvl && !lvl.isClientSide()
                && lvl.getBlockEntity(pos) instanceof IElnElectricalNode node) {
            WorldCircuitManager.refreshConnections(lvl, node);
        }
        return rotated;
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        if (tier.multiblock) {
            return state;
        }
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

    private boolean isPortDirection(Direction facing, Direction dir) {
        if (tier.multiblock) {
            return dir == facing;
        }
        return dir == facing.getCounterClockWise() || dir == facing.getClockWise();
    }

    private BlockState withSolarConnections(BlockState state, Direction facing, LevelAccessor level, BlockPos pos) {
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
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof MultimeterItem) {
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            if (level.getBlockEntity(pos) instanceof SolarPanelBlockEntity solar) {
                solar.sendMultimeterReading(player);
            }
            return InteractionResult.CONSUME;
        }

        if (!tier.canRotate) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof SolarPanelBlockEntity solar) {
            if (held.getItem() instanceof SolarTrackerItem && solar.tryInsertTracker(held, player.getAbilities().instabuild)) {
                return InteractionResult.CONSUME;
            }
            if (player instanceof ServerPlayer serverPlayer) {
                NetworkHooks.openScreen(serverPlayer, solar, pos);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (tier) {
            case SMALL -> SHAPE_SMALL;
            case SMALL_ROTATING -> SHAPE_SMALL_ROTATING;
            case BIG_2X3 -> SHAPE_BIG;
            case BIG_2X3_ROTATING -> SHAPE_BIG_ROTATING;
        };
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.eln.solar_panel").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal(String.format(
                Locale.ROOT,
                "Max: %.2f V, %.0f W%s",
                tier.electricalUmax,
                tier.electricalPmax,
                tier.canRotate ? " (tilting)" : ""
        )).withStyle(ChatFormatting.DARK_GRAY));
    }

    @Nullable
    @Override
    public boolean canConnectOnFace(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        Direction facing = state.getValue(FACING);
        if (tier.multiblock) {
            return face == facing;
        }
        return face == facing.getCounterClockWise() || face == facing.getClockWise();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolarPanelBlockEntity(pos, state);
    }

    /**
     * Returns the 5 ghost block positions for a 2x3 solar panel placed at {@code origin} with {@code facing}.
     */
    public static List<BlockPos> getGhostPositions(BlockPos origin, Direction facing) {
        List<BlockPos> list = new ArrayList<>(5);
        for (int lx = -1; lx <= 1; lx++) {
            for (int lz = 0; lz <= 1; lz++) {
                if (lx == 0 && lz == 0) {
                    continue;
                }
                list.add(offsetLocal(origin, facing, lx, lz));
            }
        }
        return list;
    }

    /**
     * Returns the ghost block position that exposes the negative electrical terminal for 2x3 panels.
     */
    public static BlockPos getGroundPortPos(BlockPos origin, Direction facing) {
        return offsetLocal(origin, facing, 0, 1);
    }

    private static BlockPos offsetLocal(BlockPos origin, Direction facing, int lx, int lz) {
        return switch (facing) {
            case NORTH -> origin.offset(lx, 0, lz);
            case EAST -> origin.offset(-lz, 0, lx);
            case SOUTH -> origin.offset(-lx, 0, -lz);
            case WEST -> origin.offset(lz, 0, -lx);
            default -> origin.offset(lx, 0, lz);
        };
    }
}
