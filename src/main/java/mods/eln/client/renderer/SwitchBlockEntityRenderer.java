package mods.eln.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mods.eln.ElnMod;
import mods.eln.blocks.DcGeneratorBlock;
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
import net.minecraft.world.level.block.state.properties.AttachFace;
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
        if (state.getBlock() instanceof DcGeneratorBlock) {
            double v = blockEntity.getVoltage();
            float r = v > 1.0 ? 0.15f : 0.65f;
            float g = v > 1.0 ? (float) Math.min(1.0, 0.45 + v / 100.0) : 0.15f;
            float b = v > 1.0 ? 0.25f : 0.15f;
            ElnRenderPrimitives.drawIndicatorLed(
                    poseStack, bufferSource,
                    0.42f, 1.005f, 0.42f, 0.58f, 1.04f, 0.58f,
                    r, g, b, packedOverlay
            );
            return;
        }
        if (!(state.getBlock() instanceof SwitchBlock)) {
            return;
        }

        boolean closed = state.getValue(SwitchBlock.CLOSED);
        float factor = stepAnimation(blockEntity, closed);
        Direction facing = state.getValue(SwitchBlock.FACING);
        AttachFace face = state.hasProperty(SwitchBlock.FACE)
                ? state.getValue(SwitchBlock.FACE)
                : AttachFace.FLOOR;

        int xDeg = switch (face) {
            case FLOOR -> 0;
            case WALL -> 90;
            case CEILING -> 180;
        };
        int yDeg = switch (facing) {
            case NORTH -> 0;
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
            default -> 0;
        };

        Minecraft mc = Minecraft.getInstance();
        BakedModel leverModel = mc.getModelManager().getModel(SWITCH_LEVER_MODEL);

        poseStack.pushPose();
        // Match blockstate rotation (x then y) around block center (0.5, 0.5, 0.5).
        poseStack.translate(0.5f, 0.5f, 0.5f);
        if (yDeg != 0) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yDeg));
        }
        if (xDeg != 0) {
            poseStack.mulPose(Axis.XP.rotationDegrees(-xDeg));
        }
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
        // Live status LED on switch housing: green (closed & energized), amber (closed & unpowered), red (open)
        double voltage = blockEntity.getVoltage();
        if (!closed) {
            ElnRenderPrimitives.drawIndicatorLed(poseStack, bufferSource,
                    0.45f, 0.12f, 0.18f, 0.55f, 0.16f, 0.24f,
                    0.95f, 0.18f, 0.15f, packedOverlay);
        } else if (voltage > 5.0) {
            ElnRenderPrimitives.drawIndicatorLed(poseStack, bufferSource,
                    0.45f, 0.12f, 0.18f, 0.55f, 0.16f, 0.24f,
                    0.18f, 0.95f, 0.30f, packedOverlay);
        } else {
            ElnRenderPrimitives.drawIndicatorLed(poseStack, bufferSource,
                    0.45f, 0.12f, 0.18f, 0.55f, 0.16f, 0.24f,
                    0.95f, 0.72f, 0.15f, packedOverlay);
        }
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
