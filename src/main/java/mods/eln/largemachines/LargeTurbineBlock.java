package mods.eln.largemachines;

import mods.eln.mechanical.SimpleShaftBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Block for {@link LargeTurbineCore.Kind#LARGE_STEAM_TURBINE},
 * {@link LargeTurbineCore.Kind#LARGE_GAS_TURBINE}, and {@link LargeTurbineCore.Kind#RADIAL_MOTOR}.
 */
public class LargeTurbineBlock extends SimpleShaftBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private final LargeTurbineCore.Kind kind;

    public LargeTurbineBlock(LargeTurbineCore.Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public LargeTurbineCore.Kind getKind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
            return InteractionResult.CONSUME;
        }
        if (level.getBlockEntity(pos) instanceof LargeTurbineBlockEntity be) {
            if (player.isShiftKeyDown()) {
                double next = be.getCore().getThrottle() >= 0.95 ? 0.25 : Math.min(1.0, be.getCore().getThrottle() + 0.25);
                be.getCore().setThrottle(next);
                be.setChanged();
                player.displayClientMessage(Component.literal(String.format(Locale.ROOT, "Throttle: %.0f%%", next * 100.0)), true);
            } else {
                player.displayClientMessage(Component.literal(String.format(
                        Locale.ROOT, "%s: %d/%d mB | %.0f W",
                        kind.id(), be.getCore().getTank().getAmountMb(), kind.tankCapacityMb(),
                        be.getCore().getLastMechanicalPowerW()
                )), true);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LargeTurbineBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(
                type,
                LargeMachinesRegistries.getTurbineBlockEntityType(kind),
                LargeTurbineBlockEntity::serverTick
        );
    }
}
