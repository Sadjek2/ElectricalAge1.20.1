package mods.eln.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import mods.eln.mechanical.WaterTurbineBlock;
import mods.eln.mechanical.WaterTurbineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import java.util.WeakHashMap;

/**
 * Renders an animated wooden paddle wheel beneath {@link WaterTurbineBlockEntity},
 * spinning proportionally to {@code core.getFilteredPowerW()}.
 */
public class WaterTurbineBlockEntityRenderer implements BlockEntityRenderer<WaterTurbineBlockEntity> {
    private static final float MAX_STEP_SECONDS = 0.05f;
    private static final int PADDLE_COUNT = 8;

    private static final class SpinState {
        float angleRad;
        long lastNanos;

        SpinState(long nowNanos) {
            this.lastNanos = nowNanos;
        }
    }

    private final WeakHashMap<WaterTurbineBlockEntity, SpinState> states = new WeakHashMap<>();

    public WaterTurbineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(WaterTurbineBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = be.getBlockState();
        Direction facing = state.hasProperty(WaterTurbineBlock.FACING)
                ? state.getValue(WaterTurbineBlock.FACING)
                : Direction.NORTH;

        double powerW = be.getCore().getFilteredPowerW();
        float speedRad = powerW > 0.1 ? (float) Math.min(8.0, 0.6 + powerW * 0.12) : 0.0f;
        float angleDeg = (float) Math.toDegrees(stepAngle(be, speedRad));

        poseStack.pushPose();
        poseStack.translate(0.5f, -0.35f, 0.5f);
        float yRot = switch (facing) {
            case SOUTH -> 180f;
            case EAST -> -90f;
            case WEST -> 90f;
            default -> 0f;
        };
        poseStack.mulPose(Axis.YP.rotationDegrees(yRot));
        poseStack.translate(0f, 0f, 0.65f);
        poseStack.mulPose(Axis.XP.rotationDegrees(angleDeg));

        VertexConsumer vc = ElnRenderPrimitives.solidBuffer(bufferSource);

        // Axle
        ElnRenderPrimitives.drawBox(poseStack, vc,
                -0.28f, -0.07f, -0.07f, 0.28f, 0.07f, 0.07f,
                0.36f, 0.38f, 0.42f, 1.0f, packedLight, packedOverlay);

        // 8 wooden paddles
        for (int i = 0; i < PADDLE_COUNT; i++) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.XP.rotationDegrees(i * (360.0f / PADDLE_COUNT)));
            ElnRenderPrimitives.drawBox(poseStack, vc,
                    -0.22f, 0.07f, -0.03f, 0.22f, 0.62f, 0.03f,
                    0.54f, 0.36f, 0.20f, 1.0f, packedLight, packedOverlay);
            // Outer blade edge
            ElnRenderPrimitives.drawBox(poseStack, vc,
                    -0.24f, 0.56f, -0.045f, 0.24f, 0.66f, 0.045f,
                    0.42f, 0.27f, 0.14f, 1.0f, packedLight, packedOverlay);
            poseStack.popPose();
        }

        if (powerW > 1.0) {
            ElnRenderPrimitives.drawIndicatorLed(
                    poseStack, bufferSource,
                    -0.04f, 0.46f, -0.04f, 0.04f, 0.52f, 0.04f,
                    0.18f, 0.78f, 1.0f, packedOverlay
            );
        }

        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(WaterTurbineBlockEntity be) {
        return true;
    }

    private float stepAngle(WaterTurbineBlockEntity be, float speedRadPerSec) {
        long now = System.nanoTime();
        SpinState spin = states.get(be);
        if (spin == null) {
            spin = new SpinState(now);
            states.put(be, spin);
            return 0f;
        }
        float dt = (now - spin.lastNanos) * 1.0e-9f;
        spin.lastNanos = now;
        if (dt > 0f) {
            if (dt > MAX_STEP_SECONDS) {
                dt = MAX_STEP_SECONDS;
            }
            spin.angleRad += speedRadPerSec * dt;
            if (spin.angleRad > (float) (Math.PI * 200.0)) {
                spin.angleRad = (float) (spin.angleRad % (Math.PI * 2.0));
            }
        }
        return spin.angleRad;
    }
}
