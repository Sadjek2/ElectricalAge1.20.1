package mods.eln.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import mods.eln.largemachines.LargeWindTurbineBlock;
import mods.eln.largemachines.LargeWindTurbineBlockEntity;
import mods.eln.mechanical.WindTurbineBlock;
import mods.eln.mechanical.WindTurbineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.WeakHashMap;

/**
 * Renders animated 3-blade rotor assemblies for {@link WindTurbineBlockEntity}
 * and {@link LargeWindTurbineBlockEntity}.
 */
public final class WindTurbineBlockEntityRenderer {
    private static final float MAX_STEP_SECONDS = 0.05f;
    private static final float BLADE_COUNT = 3.0f;

    private static final class SpinState {
        float angleRad;
        long lastNanos;

        SpinState(long nowNanos) {
            this.lastNanos = nowNanos;
        }
    }

    private WindTurbineBlockEntityRenderer() {
    }

    public static class Small implements BlockEntityRenderer<WindTurbineBlockEntity> {
        private final WeakHashMap<BlockEntity, SpinState> states = new WeakHashMap<>();

        public Small(BlockEntityRendererProvider.Context context) {
        }

        @Override
        public void render(WindTurbineBlockEntity be, float partialTick, PoseStack poseStack,
                           MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
            BlockState state = be.getBlockState();
            Direction facing = state.hasProperty(WindTurbineBlock.FACING)
                    ? state.getValue(WindTurbineBlock.FACING)
                    : Direction.NORTH;
            double rads = be.getCore().getRotorRads();
            float visualSpeed = (float) (rads * 0.22);
            float angleDeg = (float) Math.toDegrees(stepAngle(states, be, visualSpeed));
            renderRotor(poseStack, bufferSource, facing, 0.55f, 1.35f, 0.06f, 0.45f, angleDeg, rads > 0.5, packedLight, packedOverlay);
        }

        @Override
        public boolean shouldRenderOffScreen(WindTurbineBlockEntity be) {
            return true;
        }
    }

    public static class Large implements BlockEntityRenderer<LargeWindTurbineBlockEntity> {
        private final WeakHashMap<BlockEntity, SpinState> states = new WeakHashMap<>();

        public Large(BlockEntityRendererProvider.Context context) {
        }

        @Override
        public void render(LargeWindTurbineBlockEntity be, float partialTick, PoseStack poseStack,
                           MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
            BlockState state = be.getBlockState();
            Direction facing = state.hasProperty(LargeWindTurbineBlock.FACING)
                    ? state.getValue(LargeWindTurbineBlock.FACING)
                    : Direction.NORTH;
            double windFactor = be.getCore().isDestroyed() ? 0.0 : be.getCore().getWindFactor();
            float visualSpeed = windFactor > 0.01 ? (float) (0.8 + windFactor * 4.2) : 0.0f;
            float angleDeg = (float) Math.toDegrees(stepAngle(states, be, visualSpeed));
            renderRotor(poseStack, bufferSource, facing, 0.65f, 2.25f, 0.10f, 0.58f, angleDeg, windFactor > 0.05, packedLight, packedOverlay);
        }

        @Override
        public boolean shouldRenderOffScreen(LargeWindTurbineBlockEntity be) {
            return true;
        }
    }

    private static void renderRotor(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            Direction facing,
            float hubOffsetY,
            float bladeLength,
            float bladeHalfWidth,
            float forwardOffset,
            float angleDeg,
            boolean active,
            int packedLight,
            int packedOverlay
    ) {
        poseStack.pushPose();
        poseStack.translate(0.5f, hubOffsetY, 0.5f);
        float yRot = switch (facing) {
            case SOUTH -> 180f;
            case EAST -> -90f;
            case WEST -> 90f;
            default -> 0f;
        };
        poseStack.mulPose(Axis.YP.rotationDegrees(yRot));
        poseStack.translate(0f, 0f, -forwardOffset);
        poseStack.mulPose(Axis.ZP.rotationDegrees(angleDeg));

        VertexConsumer vc = ElnRenderPrimitives.solidBuffer(bufferSource);

        // Nose cone hub
        ElnRenderPrimitives.drawBox(poseStack, vc,
                -0.12f, -0.12f, -0.14f, 0.12f, 0.12f, 0.10f,
                0.78f, 0.62f, 0.25f, 1.0f, packedLight, packedOverlay);

        // 3 aerodynamic blades
        for (int i = 0; i < (int) BLADE_COUNT; i++) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.ZP.rotationDegrees(i * (360.0f / BLADE_COUNT)));
            ElnRenderPrimitives.drawBox(poseStack, vc,
                    -bladeHalfWidth, 0.08f, -0.025f,
                    bladeHalfWidth, bladeLength, 0.025f,
                    0.90f, 0.92f, 0.95f, 1.0f, packedLight, packedOverlay);
            // Red/amber tip accent for high-contrast motion readability
            ElnRenderPrimitives.drawBox(poseStack, vc,
                    -bladeHalfWidth * 0.85f, bladeLength - 0.24f, -0.028f,
                    bladeHalfWidth * 0.85f, bladeLength, 0.028f,
                    0.85f, 0.28f, 0.18f, 1.0f, packedLight, packedOverlay);
            poseStack.popPose();
        }

        if (active) {
            ElnRenderPrimitives.drawIndicatorLed(
                    poseStack, bufferSource,
                    -0.04f, -0.04f, -0.16f, 0.04f, 0.04f, -0.13f,
                    0.18f, 0.95f, 0.35f, packedOverlay
            );
        }

        poseStack.popPose();
    }

    private static float stepAngle(WeakHashMap<BlockEntity, SpinState> map, BlockEntity be, float speedRadPerSec) {
        long now = System.nanoTime();
        SpinState spin = map.get(be);
        if (spin == null) {
            spin = new SpinState(now);
            map.put(be, spin);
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
