package mods.eln.blocks;

import mods.eln.core.ModRegistries;
import mods.eln.items.MultimeterItem;
import mods.eln.node.FuelGeneratorBlockEntity;
import mods.eln.sim.FuelGeneratorLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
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
import net.minecraftforge.fluids.FluidActionResult;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Full ElectricalAge Fuel Generator (50V 1200W / 200V 6000W) ported from 1.7.10 {@code FuelGenerator.kt}.
 * <p>
 * Refuel with liquid gasoline-category fuels (2,000 mB / 2 buckets max) via buckets, GUI slot, or fluid pipes,
 * then toggle ON/OFF via GUI or Shift+Right-Click.
 */
public class FuelGeneratorBlock extends BaseEntityBlock implements IElnConnectable {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    private final FuelGeneratorLogic.Tier tier;

    public FuelGeneratorBlock(FuelGeneratorLogic.Tier tier, Properties properties) {
        super(properties);
        this.tier = tier;
        this.registerDefaultState(IElnConnectable.defaultHorizontalConnections(
                this.stateDefinition.any()
                        .setValue(FACING, Direction.NORTH)
                        .setValue(POWERED, false)
        ));
    }

    public FuelGeneratorLogic.Tier getTier() {
        return tier;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED);
        IElnConnectable.addHorizontalConnectionProperties(builder);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return IElnConnectable.withHorizontalConnections(
                this.defaultBlockState()
                        .setValue(FACING, context.getHorizontalDirection().getOpposite())
                        .setValue(POWERED, false),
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
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof MultimeterItem) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof FuelGeneratorBlockEntity gen)) {
            return InteractionResult.PASS;
        }

        // Refuel with liquid gasoline-category fuel containers (2-bucket tank)
        if (FuelGeneratorBlockEntity.isFuelItem(held)) {
            ItemStack single = held.copy();
            single.setCount(1);
            FluidActionResult result = FluidUtil.tryEmptyContainer(
                    single,
                    gen.getFluidHandler(),
                    Integer.MAX_VALUE,
                    null,
                    true
            );
            if (result.isSuccess()) {
                if (!player.getAbilities().instabuild) {
                    if (held.getCount() == 1) {
                        player.setItemInHand(hand, result.getResult());
                    } else {
                        held.shrink(1);
                        if (!result.getResult().isEmpty() && !player.getInventory().add(result.getResult())) {
                            player.drop(result.getResult(), false);
                        }
                    }
                }
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.7f, 1.0f);
                player.displayClientMessage(
                        Component.translatable("message.eln.fuel_generator.refueled", formatPercent(gen.getTankLevel())),
                        true
                );
            } else {
                player.displayClientMessage(
                        Component.translatable("message.eln.fuel_generator.tank_full", formatPercent(gen.getTankLevel())),
                        true
                );
            }
            return InteractionResult.CONSUME;
        }

        // Sneak + right-click quick-toggles ON/OFF; normal right-click opens GUI
        if (!player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer serverPlayer) {
                NetworkHooks.openScreen(serverPlayer, gen, pos);
            }
            return InteractionResult.CONSUME;
        }

        // Toggle ON/OFF (Shift + Right-Click)
        boolean wasRunning = gen.isRunning();
        boolean nowRunning = gen.toggleRunning();
        level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6f, nowRunning ? 1.1f : 0.8f);

        if (nowRunning) {
            level.playSound(null, pos, ModRegistries.FUEL_GENERATOR_SOUND.get(), SoundSource.BLOCKS, 0.35f, 1.0f);
            player.displayClientMessage(
                    Component.translatable("message.eln.fuel_generator.started",
                            String.format(Locale.ROOT, "%.0f", tier.nominalVoltage),
                            formatPercent(gen.getTankLevel())),
                    true
            );
        } else if (!wasRunning && gen.getTankLevel() <= 0.0) {
            player.displayClientMessage(
                    Component.translatable("message.eln.fuel_generator.no_fuel"),
                    true
            );
        } else {
            player.displayClientMessage(
                    Component.translatable("message.eln.fuel_generator.stopped"),
                    true
            );
        }

        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            @Nullable BlockGetter level,
            List<Component> tooltip,
            TooltipFlag flag
    ) {
        tooltip.add(Component.translatable("tooltip.eln.fuel_generator.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.eln.fuel_generator.voltage",
                String.format(Locale.ROOT, "%.0f", tier.nominalVoltage)).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.eln.fuel_generator.power",
                String.format(Locale.ROOT, "%.0f", tier.nominalPower)).withStyle(ChatFormatting.YELLOW));
        tooltip.add(Component.translatable("tooltip.eln.fuel_generator.fuel").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static String formatPercent(double level) {
        return String.format(Locale.ROOT, "%.0f", level * 100.0);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof FuelGeneratorBlockEntity gen) {
                gen.dropInventory(level, pos);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FuelGeneratorBlockEntity(pos, state);
    }
}
