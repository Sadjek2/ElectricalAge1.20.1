package mods.eln.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Industrial Fluid Tank block (16,000 mB capacity) supporting Forge {@code IFluidHandler}
 * automation and bucket/container interaction on right-click.
 */
public class FluidTankBlock extends BaseEntityBlock {
    public FluidTankBlock(Properties properties) {
        super(properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof FluidTankBlockEntity be) {
            int cap = be.getTank().getCapacity();
            if (cap <= 0) {
                return 0;
            }
            return (int) Math.round((be.getTank().getFluidAmount() * 15.0) / cap);
        }
        return 0;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty()
                && level.getBlockEntity(pos) instanceof FluidTankBlockEntity be) {
            var face = hit.getDirection();
            boolean enabled = be.toggleAutoOutput(face);
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5f, enabled ? 1.1f : 0.8f);
            player.displayClientMessage(Component.literal(String.format(
                    Locale.ROOT,
                    "Fluid Tank: Auto-Output [%s] %s",
                    face.getName().toUpperCase(Locale.ROOT),
                    enabled ? "ON" : "OFF"
            )), true);
            return InteractionResult.CONSUME;
        }
        if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
            return InteractionResult.CONSUME;
        }
        if (level.getBlockEntity(pos) instanceof FluidTankBlockEntity be) {
            FluidStack stack = be.getTank().getFluid();
            String fluidName = stack.isEmpty() ? "empty" : stack.getDisplayName().getString();
            var face = hit.getDirection();
            player.displayClientMessage(Component.literal(String.format(
                    Locale.ROOT,
                    "Fluid Tank: %s (%d / %d mB) [%s Auto-Output: %s | Shift+RMB]",
                    fluidName,
                    stack.getAmount(),
                    be.getTank().getCapacity(),
                    face.getName().toUpperCase(Locale.ROOT),
                    be.isAutoOutput(face) ? "ON" : "OFF"
            )), true);
        }
        return InteractionResult.CONSUME;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(
                type,
                FluidRegistries.FLUID_TANK_BLOCK_ENTITY.get(),
                FluidTankBlockEntity::serverTick
        );
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidTankBlockEntity(pos, state);
    }
}
