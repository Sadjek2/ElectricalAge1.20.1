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
import org.jetbrains.annotations.Nullable;

/**
 * Test Transformer block powered by {@code mods.eln.sim.mna.component.Transformer}.
 * <p>
 * Input (primary) is on {@code FACING.getOpposite()}, output (secondary) is on {@code FACING}.
 * Right-click (without Multimeter) toggles between 4:1 step-down (0.25x) and 1:4 step-up (4.0x).
 */
public class TestTransformerBlock extends BaseEntityBlock implements IElnConnectable {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public TestTransformerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(IElnConnectable.defaultHorizontalConnections(
                this.stateDefinition.any().setValue(FACING, Direction.NORTH)
        ));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        IElnConnectable.addHorizontalConnectionProperties(builder);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return IElnConnectable.withHorizontalConnections(
                this.defaultBlockState().setValue(FACING, context.getHorizontalDirection()),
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
        return IElnConnectable.updateHorizontalConnection(state, direction, neighborState);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState rotate(BlockState state, LevelAccessor level, BlockPos pos, Rotation direction) {
        BlockState rotated = rotate(state, direction);
        if (level instanceof Level lvl && !lvl.isClientSide()
                && lvl.getBlockEntity(pos) instanceof IElnElectricalNode node) {
            WorldCircuitManager.refreshConnections(lvl, node);
        }
        return rotated;
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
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
        if (level.getBlockEntity(pos) instanceof ElnNodeBlockEntity node) {
            double nextRatio = node.toggleTransformerRatio();
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6f, nextRatio > 1.0 ? 1.2f : 0.8f);
            String modeKey = nextRatio > 1.0
                    ? "message.eln.test_transformer.step_up"
                    : "message.eln.test_transformer.step_down";
            player.displayClientMessage(Component.translatable(modeKey), true);
        }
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
