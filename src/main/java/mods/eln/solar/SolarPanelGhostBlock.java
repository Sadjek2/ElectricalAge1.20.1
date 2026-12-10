package mods.eln.solar;

import mods.eln.blocks.IElnConnectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Ghost block occupying the 5 auxiliary cells of a 2x3 Solar Panel multiblock.
 * Delegates interaction and breaking to the master {@link SolarPanelBlock} and exposes
 * the negative electrical port on the rear center cell.
 */
public class SolarPanelGhostBlock extends BaseEntityBlock implements IElnConnectable {
    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 4.0, 16.0);

    public SolarPanelGhostBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(IElnConnectable.defaultHorizontalConnections(this.stateDefinition.any()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        IElnConnectable.addHorizontalConnectionProperties(builder);
    }

    @Override
    public boolean canConnectOnFace(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        if (level != null && pos != null && level.getBlockEntity(pos) instanceof SolarPanelGhostBlockEntity ghost) {
            return ghost.canConnectInDirection(face);
        }
        return false;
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
        if (level.getBlockEntity(pos) instanceof SolarPanelGhostBlockEntity ghost
                && !ghost.canConnectInDirection(direction)) {
            var prop = IElnConnectable.HORIZONTAL_CONN_PROPS.get(direction);
            return prop != null ? state.setValue(prop, false) : state;
        }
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
        if (level.getBlockEntity(pos) instanceof SolarPanelGhostBlockEntity ghost && ghost.getMasterPos() != null) {
            BlockPos masterPos = ghost.getMasterPos();
            BlockState masterState = level.getBlockState(masterPos);
            if (masterState.getBlock() instanceof SolarPanelBlock masterBlock) {
                return masterBlock.use(masterState, level, masterPos, player, hand, hit);
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide()) {
            if (level.getBlockEntity(pos) instanceof SolarPanelGhostBlockEntity ghost && ghost.getMasterPos() != null) {
                BlockPos masterPos = ghost.getMasterPos();
                if (level.getBlockState(masterPos).getBlock() instanceof SolarPanelBlock) {
                    level.destroyBlock(masterPos, true);
                }
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof SolarPanelGhostBlockEntity ghost && ghost.getMasterPos() != null) {
            BlockState masterState = level.getBlockState(ghost.getMasterPos());
            if (masterState.getBlock() instanceof SolarPanelBlock) {
                return new ItemStack(masterState.getBlock());
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolarPanelGhostBlockEntity(pos, state);
    }
}
