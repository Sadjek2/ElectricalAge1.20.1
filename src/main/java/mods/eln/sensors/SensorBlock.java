package mods.eln.sensors;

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
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 6-surface-mountable sensor block for all 6 {@link SensorVariant}s.
 */
public class SensorBlock extends BaseEntityBlock implements IElnConnectable {
    public static final EnumProperty<AttachFace> FACE = SurfaceMountHelper.FACE;
    public static final DirectionProperty FACING = SurfaceMountHelper.FACING;

    private final SensorVariant variant;

    public SensorBlock(SensorVariant variant, Properties properties) {
        super(properties);
        this.variant = variant;
        this.registerDefaultState(IElnConnectable.defaultHorizontalConnections(
                this.stateDefinition.any()
                        .setValue(FACE, AttachFace.FLOOR)
                        .setValue(FACING, Direction.NORTH)
        ));
    }

    public SensorVariant getVariant() {
        return variant;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE, FACING);
        IElnConnectable.addHorizontalConnectionProperties(builder);
    }

    @Override
    public boolean canConnectOnFace(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        Direction forward = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD);
        if (face == forward) {
            return true;
        }
        if (variant.kind() == SensorVariant.Kind.LIGHT) {
            return false;
        }
        if (variant.isSinglePortOnly()) {
            return face == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK);
        }
        Direction left = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.LEFT);
        Direction right = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.RIGHT);
        return face == left || face == right;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState base = SurfaceMountHelper.withPlacementOrientation(defaultBlockState(), context);
        return IElnConnectable.withHorizontalConnections(base, context.getLevel(), context.getClickedPos());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return SurfaceMountHelper.rotate(state, rotation);
    }

    @Override
    public BlockState rotate(BlockState state, LevelAccessor level, BlockPos pos, Rotation direction) {
        BlockState rotated = IElnConnectable.withHorizontalConnections(rotate(state, direction), level, pos);
        if (level instanceof Level lvl && !lvl.isClientSide()
                && lvl.getBlockEntity(pos) instanceof IElnElectricalNode node) {
            WorldCircuitManager.refreshConnections(lvl, node);
        }
        return rotated;
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState state, Mirror mirror) {
        return SurfaceMountHelper.mirror(state, mirror);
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
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SensorBlockEntity be) {
            WorldCircuitManager.refreshConnections(level, be);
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
        if (player.getItemInHand(hand).getItem() instanceof MultimeterItem) {
            return InteractionResult.PASS;
        }
        if (!variant.hasGui()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof SensorBlockEntity be
                && player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer, be, pos);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SurfaceMountHelper.rotateBox(2.0, 0.0, 2.0, 14.0, 5.0, 14.0,
                state.getValue(FACE), state.getValue(FACING));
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
        tooltip.add(Component.translatable("tooltip.eln.sensor.signal_output")
                .withStyle(ChatFormatting.DARK_AQUA));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SensorBlockEntity(pos, state);
    }
}
