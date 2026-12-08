package mods.eln.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mods.eln.ElnMod;
import mods.eln.blocks.SwitchBlock;
import mods.eln.node.ElnNodeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;

import java.util.WeakHashMap;

/**
 * Renders the animated lever of {@link SwitchBlock} using 1.7.10 {@code RcInterpolator} dynamics
 * ({@code tau = 0.1 s}, {@code alphaOff = +20 deg}, {@code alphaOn = -20 deg}).
 */
public class SwitchBlockEntityRenderer implements BlockEntityRenderer<ElnNodeBlockEntity> {
    public static final ResourceLocation SWITCH_LEVER_MODEL =
            new ResourceLocation(ElnMod.MOD_ID, "block/switch_lever");

    private static final float RC_TAU_SECONDS = 0.1f;
    private static final float RC_GAIN = 1.0f / RC_TAU_SECONDS;
    private static final float MAX_STEP_SECONDS = 0.05f;
    private static final float LEVER_SWEEP_DEGREES = 40.0f;
    private static final float PIVOT_X = 0.5f;
    private static final float PIVOT_Y = 0.132f;
    private static final float PIVOT_Z = 0.5f;

    private static final class AnimState {
        float factor;
        long lastNanos;

        AnimState(float initialFactor, long nowNanos) {
            this.factor = initialFactor;
            this.lastNanos = nowNanos;
        }
    }

    private final WeakHashMap<ElnNodeBlockEntity, AnimState> animStates = new WeakHashMap<>();

    public SwitchBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(
            ElnNodeBlockEntity blockEntity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        BlockState state = blockEntity.getBlockState();
        if (!(state.getBlock() instanceof SwitchBlock)) {
            return;
        }

        boolean closed = state.getValue(SwitchBlock.CLOSED);
        float factor = stepAnimation(blockEntity, closed);
        Direction facing = state.getValue(SwitchBlock.FACING);

        Minecraft mc = Minecraft.getInstance();
        BakedModel leverModel = mc.getModelManager().getModel(SWITCH_LEVER_MODEL);

        poseStack.pushPose();
        // Match blockstate horizontal rotation around block center (0.5, 0.5, 0.5).
        poseStack.translate(0.5f, 0.5f, 0.5f);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0f - facing.toYRot()));
        poseStack.translate(-0.5f, -0.5f, -0.5f);

        // switch_lever is baked at alphaOff (+20 deg in 1.7.10); +40 deg around +X reaches alphaOn (-20 deg).
        poseStack.translate(PIVOT_X, PIVOT_Y, PIVOT_Z);
        poseStack.mulPose(Axis.XP.rotationDegrees(LEVER_SWEEP_DEGREES * factor));
        poseStack.translate(-PIVOT_X, -PIVOT_Y, -PIVOT_Z);

        mc.getBlockRenderer().getModelRenderer().renderModel(
                poseStack.last(),
                bufferSource.getBuffer(RenderType.cutout()),
                state,
                leverModel,
                1.0f,
                1.0f,
                1.0f,
                packedLight,
                packedOverlay,
                ModelData.EMPTY,
                RenderType.cutout()
        );
        poseStack.popPose();
    }

    private float stepAnimation(ElnNodeBlockEntity blockEntity, boolean closed) {
        float target = closed ? 1.0f : 0.0f;
        long now = System.nanoTime();
        AnimState anim = animStates.get(blockEntity);
        if (anim == null) {
            anim = new AnimState(target, now);
            animStates.put(blockEntity, anim);
            return target;
        }
        float dt = (now - anim.lastNanos) * 1.0e-9f;
        anim.lastNanos = now;
        if (dt > 0.0f) {
            if (dt > MAX_STEP_SECONDS) {
                dt = MAX_STEP_SECONDS;
            }
            anim.factor += (target - anim.factor) * RC_GAIN * dt;
        }
        return anim.factor;
    }
}
