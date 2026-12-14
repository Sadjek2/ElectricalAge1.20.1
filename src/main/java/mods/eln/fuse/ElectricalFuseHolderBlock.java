package mods.eln.fuse;

import mods.eln.blocks.IElnConnectable;
import mods.eln.blocks.SurfaceMountHelper;
import mods.eln.items.MultimeterItem;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Containers;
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
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * 6-surface-mountable Electrical Fuse Holder block.
 * <p>
 * Exposes two opposite electrical ports ({@code FORWARD} and {@code BACK} via {@link SurfaceMountHelper}).
 * Right-clicking with an {@link ElectricalFuseItem} installs the cartridge (returning any previous cartridge);
 * Shift+Right-click extracts the installed or blown cartridge.
 */
public class ElectricalFuseHolderBlock extends BaseEntityBlock implements IElnConnectable {
    public enum FuseHolderState implements StringRepresentable {
        EMPTY("empty"),
        OK("ok"),
        BLOWN("blown");

        private final String serializedName;

        FuseHolderState(String serializedName) {
            this.serializedName = serializedName;
        }

        @Override
        public String getSerializedName() {
            return serializedName;
        }
    }

    public static final EnumProperty<AttachFace> FACE = SurfaceMountHelper.FACE;
    public static final DirectionProperty FACING = SurfaceMountHelper.FACING;
    public static final EnumProperty<FuseHolderState> FUSE_STATE = EnumProperty.create("fuse_state", FuseHolderState.class);

    public ElectricalFuseHolderBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(IElnConnectable.defaultHorizontalConnections(
                this.stateDefinition.any()
                        .setValue(FACE, AttachFace.FLOOR)
                        .setValue(FACING, Direction.NORTH)
                        .setValue(FUSE_STATE, FuseHolderState.EMPTY)
        ));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE, FACING, FUSE_STATE);
        IElnConnectable.addHorizontalConnectionProperties(builder);
    }

    @Override
    public boolean canConnectOnFace(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return face == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD)
                || face == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState base = SurfaceMountHelper.withPlacementOrientation(defaultBlockState(), context)
                .setValue(FUSE_STATE, FuseHolderState.EMPTY);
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
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof MultimeterItem) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof ElectricalFuseHolderBlockEntity holder)) {
            return InteractionResult.PASS;
        }

        if (held.getItem() instanceof ElectricalFuseItem fuseItem) {
            ItemStack previous = holder.installFuse(fuseItem.getTier());
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            if (!previous.isEmpty()) {
                player.getInventory().placeItemBackInInventory(previous);
            }
            return InteractionResult.CONSUME;
        }

        if (player.isShiftKeyDown()) {
            ItemStack removed = holder.removeFuse();
            if (!removed.isEmpty()) {
                player.getInventory().placeItemBackInInventory(removed);
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        }

        ElectricalFuseCore core = holder.getCore();
        FuseTier tier = core.getInstalledTier();
        if (tier == null) {
            player.displayClientMessage(Component.literal("Fuse Holder: Empty"), true);
        } else if (core.isBlown()) {
            player.displayClientMessage(
                    Component.literal("Fuse Holder: BLOWN (Shift+Right-Click to remove)").withStyle(ChatFormatting.RED),
                    true
            );
        } else {
            player.displayClientMessage(
                    Component.literal(String.format(
                            Locale.ROOT,
                            "Fuse: %.0f A / %.0f V (I = %.2f A)",
                            tier.getMaxCurrentA(),
                            tier.getNominalVoltageV(),
                            Math.abs(core.getCurrent())
                    )).withStyle(ChatFormatting.GREEN),
                    true
            );
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ElectricalFuseHolderBlockEntity holder) {
            ItemStack drop = holder.getCurrentFuseStack();
            if (!drop.isEmpty()) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, drop);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SurfaceMountHelper.rotateBox(
                3.5, 0.0, 0.0, 12.5, 7.0, 16.0,
                state.getValue(FACE),
                state.getValue(FACING)
        );
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Protects circuits from overcurrent without exploding.")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Right-click with fuse to install; Shift+Right-click to remove.")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ElectricalFuseHolderBlockEntity(pos, state);
    }
}
