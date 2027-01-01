package mods.eln.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import mods.eln.mechanical.ClutchBlock;
import mods.eln.mechanical.FlywheelBlock;
import mods.eln.mechanical.SimpleShaftBlock;
import mods.eln.mechanical.SimpleShaftBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import java.util.WeakHashMap;

/**
 * Renders rotating 3D shaft collars, keyways, flywheel spokes, and clutch discs synchronized
 * to {@link SimpleShaftBlockEntity#getRenderRads()}.
 */
public class ShaftBlockEntityRenderer implements BlockEntityRenderer<SimpleShaftBlockEntity> {
    private static final float MAX_STEP_SECONDS = 0.05f;

    private static final class SpinState {
        float angleRad;
        long lastNanos;

        SpinState(long nowNanos) {
            this.lastNanos = nowNanos;
        }
    }

    private final WeakHashMap<SimpleShaftBlockEntity, SpinState> spinStates = new WeakHashMap<>();

    public ShaftBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(
            SimpleShaftBlockEntity blockEntity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        BlockState state = blockEntity.getBlockState();
        Direction facing = state.hasProperty(SimpleShaftBlock.FACING)
                ? state.getValue(SimpleShaftBlock.FACING)
                : Direction.NORTH;

        double rads = blockEntity.getRenderRads();
        float angleDeg = (float) Math.toDegrees(stepAngle(blockEntity, rads));

        poseStack.pushPose();
        poseStack.translate(0.5f, 0.5f, 0.5f);
        alignToAxis(poseStack, facing);
        poseStack.mulPose(Axis.ZP.rotationDegrees(angleDeg));

        VertexConsumer vc = ElnRenderPrimitives.solidBuffer(bufferSource);

        if (state.getBlock() instanceof FlywheelBlock) {
            // Rotating brass rim and cross spokes for flywheel visibility
            ElnRenderPrimitives.drawBox(poseStack, vc, -0.44f, -0.05f, -0.08f, 0.44f, 0.05f, 0.08f, 0.78f, 0.62f, 0.25f, 1f, packedLight, packedOverlay);
            ElnRenderPrimitives.drawBox(poseStack, vc, -0.05f, -0.44f, -0.08f, 0.05f, 0.44f, 0.08f, 0.78f, 0.62f, 0.25f, 1f, packedLight, packedOverlay);
            ElnRenderPrimitives.drawBox(poseStack, vc, -0.14f, -0.14f, -0.14f, 0.14f, 0.14f, 0.14f, 0.32f, 0.34f, 0.38f, 1f, packedLight, packedOverlay);
        } else if (state.getBlock() instanceof ClutchBlock) {
            // Rotating clutch engagement collar + brass marker bars
            ElnRenderPrimitives.drawBox(poseStack, vc, -0.18f, -0.18f, -0.12f, 0.18f, 0.18f, 0.12f, 0.42f, 0.44f, 0.48f, 1f, packedLight, packedOverlay);
            ElnRenderPrimitives.drawBox(poseStack, vc, -0.22f, -0.04f, -0.06f, 0.22f, 0.04f, 0.06f, 0.85f, 0.66f, 0.24f, 1f, packedLight, packedOverlay);
        } else {
            // Rotating steel shaft keyway bar & brass coupling ring
            ElnRenderPrimitives.drawBox(poseStack, vc, -0.13f, -0.04f, -0.42f, 0.13f, 0.04f, 0.42f, 0.76f, 0.60f, 0.24f, 1f, packedLight, packedOverlay);
            ElnRenderPrimitives.drawBox(poseStack, vc, -0.04f, -0.13f, -0.42f, 0.04f, 0.13f, 0.42f, 0.38f, 0.40f, 0.44f, 1f, packedLight, packedOverlay);
        }

        // Small emissive speed indicator notch when spinning
        if (Math.abs(rads) > 0.25) {
            float glow = (float) Math.min(1.0, Math.abs(rads) / 20.0);
            ElnRenderPrimitives.drawIndicatorLed(
                    poseStack, bufferSource,
                    -0.03f, 0.12f, -0.04f, 0.03f, 0.16f, 0.04f,
                    0.2f + 0.8f * glow, 0.85f - 0.35f * glow, 0.25f,
                    packedOverlay
            );
        }

        poseStack.popPose();
    }

    private static void alignToAxis(PoseStack poseStack, Direction facing) {
        switch (facing) {
            case SOUTH -> poseStack.mulPose(Axis.YP.rotationDegrees(180f));
            case EAST -> poseStack.mulPose(Axis.YP.rotationDegrees(-90f));
            case WEST -> poseStack.mulPose(Axis.YP.rotationDegrees(90f));
            case UP -> poseStack.mulPose(Axis.XP.rotationDegrees(-90f));
            case DOWN -> poseStack.mulPose(Axis.XP.rotationDegrees(90f));
            default -> {
            }
        }
    }

    private float stepAngle(SimpleShaftBlockEntity be, double rads) {
        long now = System.nanoTime();
        SpinState spin = spinStates.get(be);
        if (spin == null) {
            spin = new SpinState(now);
            spinStates.put(be, spin);
            return 0f;
        }
        float dt = (now - spin.lastNanos) * 1.0e-9f;
        spin.lastNanos = now;
        if (dt > 0f) {
            if (dt > MAX_STEP_SECONDS) {
                dt = MAX_STEP_SECONDS;
            }
            spin.angleRad += (float) (rads * dt);
            if (spin.angleRad > (float) (Math.PI * 200.0) || spin.angleRad < (float) (-Math.PI * 200.0)) {
                spin.angleRad = (float) (spin.angleRad % (Math.PI * 2.0));
            }
        }
        return spin.angleRad;
    }
}
