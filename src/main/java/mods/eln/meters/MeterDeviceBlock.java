package mods.eln.meters;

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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Block for Energy Meter, Digital Display (Nixie), Data Logger, and Voltage Alarm (#29a).
 */
public class MeterDeviceBlock extends BaseEntityBlock implements IElnConnectable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private final MeterDeviceType type;

    public MeterDeviceBlock(MeterDeviceType type, Properties properties) {
        super(properties);
        this.type = type;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(ACTIVE, false));
    }

    public MeterDeviceType getType() {
        return type;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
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
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof MeterDeviceBlockEntity be)) {
            return InteractionResult.PASS;
        }
        MeterDeviceCore core = be.getCore();
        switch (type) {
            case ENERGY_METER -> {
                if (player.isShiftKeyDown()) {
                    core.resetEnergy();
                    be.setChanged();
                    player.displayClientMessage(Component.translatable("message.eln.meter.reset"), true);
                } else {
                    player.displayClientMessage(Component.translatable("message.eln.meter.energy_reading",
                            String.format(Locale.ROOT, "%.1f", core.getVoltage()),
                            String.format(Locale.ROOT, "%.2f", core.getCurrent()),
                            String.format(Locale.ROOT, "%.1f", core.getLastPowerW()),
                            String.format(Locale.ROOT, "%.2f", core.getCumulativeWh())), true);
                }
            }
            case DIGITAL_DISPLAY -> {
                if (player.isShiftKeyDown()) {
                    core.cycleDisplayScale();
                    be.setChanged();
                }
                player.displayClientMessage(Component.translatable("message.eln.meter.display_reading",
                        String.format(Locale.ROOT, "%.2f", core.getDisplayValue()),
                        String.format(Locale.ROOT, "x%.0f", core.getDisplayScale())), true);
            }
            case DATA_LOGGER -> {
                if (player.isShiftKeyDown()) {
                    core.clearSamples();
                    player.displayClientMessage(Component.translatable("message.eln.meter.logger_cleared"), true);
                } else {
                    player.displayClientMessage(Component.translatable("message.eln.meter.logger_stats",
                            core.getSampleCount(),
                            String.format(Locale.ROOT, "%.1f", core.getMinSample()),
                            String.format(Locale.ROOT, "%.1f", core.getAvgSample()),
                            String.format(Locale.ROOT, "%.1f", core.getMaxSample())), true);
                }
            }
            case ALARM -> {
                if (player.isShiftKeyDown()) {
                    core.cycleAlarmThreshold();
                    be.setChanged();
                }
                player.displayClientMessage(Component.translatable("message.eln.meter.alarm_status",
                        String.format(Locale.ROOT, "%.1f", core.getVoltage()),
                        String.format(Locale.ROOT, "%.1f", core.getAlarmThresholdV()),
                        core.isAlarmActive() ? "ON" : "OFF"), true);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MeterDeviceBlockEntity(pos, state);
    }
}
