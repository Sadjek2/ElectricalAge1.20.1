package mods.eln.ghost;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Universal multiblock proxy block ({@code ghost/GhostBlock.kt} in 1.7.10).
 * Delegates right-click interactions to its master block and cleans up the multiblock on removal.
 */
public class GhostBlock extends BaseEntityBlock {
    public GhostBlock(Properties properties) {
        super(properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof GhostBlockEntity ghost && ghost.getMasterPos() != null) {
            BlockPos masterPos = ghost.getMasterPos();
            BlockState masterState = level.getBlockState(masterPos);
            if (!masterState.isAir() && !masterState.is(this)) {
                BlockHitResult redirected = new BlockHitResult(hit.getLocation(), hit.getDirection(), masterPos, hit.isInside());
                return masterState.use(level, player, hand, redirected);
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide()) {
            if (level.getBlockEntity(pos) instanceof GhostBlockEntity ghost && ghost.getMasterPos() != null) {
                BlockPos masterPos = ghost.getMasterPos();
                if (!level.isEmptyBlock(masterPos) && !(level.getBlockState(masterPos).getBlock() instanceof GhostBlock)) {
                    level.destroyBlock(masterPos, true);
                }
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GhostBlockEntity(pos, state);
    }
}
