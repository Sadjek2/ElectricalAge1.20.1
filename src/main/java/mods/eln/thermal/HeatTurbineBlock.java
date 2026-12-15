package mods.eln.thermal;

import mods.eln.blocks.IElnConnectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
 * Heat Turbine block ({@code 50V / 1 kW} and {@code 200V / 2 kW}, {@code transparentnode/turbine} in 1.7.10).
 * <p>
 * Ports (matching 1.7.10 {@code TurbineElement}):
 * <ul>
 *     <li>Front ({@code FACING}) &amp; Back ({@code FACING.getOpposite()}): Electrical output</li>
 *     <li>Left when looking at front ({@code FACING.getClockWise()}, red port): Hot thermal input ({@code warmLoad})</li>
 *     <li>Right when looking at front ({@code FACING.getCounterClockWise()}, blue port): Cold thermal output ({@code coolLoad})</li>
 * </ul>
 */
public class HeatTurbineBlock extends BaseEntityBlock implements IElnConnectable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    private final HeatTurbineTier tier;

    public HeatTurbineBlock(HeatTurbineTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public HeatTurbineTier getTier() {
        return tier;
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
        return direction.getAxis().isHorizontal();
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
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof HeatTurbineBlockEntity be) {
            HeatTurbineCore core = be.getCore();
            player.displayClientMessage(Component.literal(String.format(
                    Locale.ROOT,
                    "[%s] U: %.1fV | P: %.0fW | T+: %.1fC | T-: %.1fC | dT: %.1fC | Eff: %.0f%%",
                    tier == HeatTurbineTier.LV_50V ? "50V Turbine" : "200V Turbine",
                    core.getOutputVoltageV(),
                    core.getLastElectricalPowerW(),
                    core.getWarmTempRelC() + 20.0,
                    core.getCoolTempRelC() + 20.0,
                    core.getDeltaTC(),
                    core.getLastEfficiency() * 100.0
            )), true);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HeatTurbineBlockEntity(tier, pos, state);
    }
}
