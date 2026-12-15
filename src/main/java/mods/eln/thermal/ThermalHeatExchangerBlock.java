package mods.eln.thermal;

import mods.eln.blocks.IElnConnectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Thermal Heat Exchanger block ({@code transparentnode/ThermalHeatExchanger.kt} in 1.7.10).
 * <p>
 * Ports:
 * <ul>
 *     <li>Back ({@code FACING.getOpposite()}): Thermal port ({@link mods.eln.sim.ThermalLoad})</li>
 *     <li>Front ({@code FACING}): External 0–5 V proportional control signal ({@link mods.eln.sim.ElectricalLoad})</li>
 *     <li>Bottom ({@code DOWN}): Fluid input ({@code IFluidHandler}, or right-click with Water/Lava bucket)</li>
 *     <li>Top ({@code UP}): Fluid output ({@code IFluidHandler})</li>
 * </ul>
 */
public class ThermalHeatExchangerBlock extends BaseEntityBlock implements IElnConnectable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public ThermalHeatExchangerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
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
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public boolean canConnectOnFace(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        Direction facing = state.getValue(FACING);
        return direction == facing || direction == facing.getOpposite();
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
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ThermalHeatExchangerBlockEntity be) {
            ItemStack held = player.getItemInHand(hand);
            ThermalHeatExchangerCore core = be.getCore();

            if (held.is(Items.WATER_BUCKET) || held.is(Items.LAVA_BUCKET)) {
                String fluidId = held.is(Items.WATER_BUCKET)
                        ? ThermalHeatExchangerCore.FLUID_WATER
                        : ThermalHeatExchangerCore.FLUID_LAVA;
                if (core.fillInput(fluidId, 1000, true) >= 1000) {
                    core.fillInput(fluidId, 1000, false);
                    if (!player.getAbilities().instabuild) {
                        player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                    }
                    be.setChanged();
                    player.displayClientMessage(Component.literal(String.format(
                            Locale.ROOT,
                            "[Heat Exchanger] Filled %s (%d/%d mB)",
                            fluidId, core.getInputMb(), ThermalHeatExchangerCore.TANK_CAPACITY_MB
                    )), true);
                    return InteractionResult.SUCCESS;
                }
            } else if (player.isShiftKeyDown() && held.isEmpty()) {
                core.setControlExternal(!core.isControlExternal());
                be.setChanged();
            }

            player.displayClientMessage(Component.literal(String.format(
                    Locale.ROOT,
                    "[Heat Exchanger] T: %.1fC | P: %.0fW | In: %s %dmB | Ctrl: %s (%.0f%%)",
                    core.getTemperatureAbsC(),
                    core.getLastThermalPowerW(),
                    core.getInputFluidId() != null ? core.getInputFluidId() : "empty",
                    core.getInputMb(),
                    core.isControlExternal() ? "Ext 0-5V" : "Auto",
                    core.getControlFactor() * 100.0
            )), true);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThermalHeatExchangerBlockEntity(pos, state);
    }
}
