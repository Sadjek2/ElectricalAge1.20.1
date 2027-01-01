package mods.eln.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Shared procedural 3D box and emissive indicator helpers for ElectricalAge {@code BlockEntityRenderer}s.
 * Uses vanilla {@code white_concrete.png} so every part participates in normal lighting, fog, and vertex tinting.
 */
public final class ElnRenderPrimitives {
    private static final ResourceLocation WHITE_TEXTURE =
            new ResourceLocation("minecraft", "textures/block/white_concrete.png");

    private ElnRenderPrimitives() {
    }

    public static VertexConsumer solidBuffer(MultiBufferSource bufferSource) {
        return bufferSource.getBuffer(RenderType.entitySolid(WHITE_TEXTURE));
    }

    public static VertexConsumer emissiveBuffer(MultiBufferSource bufferSource) {
        return bufferSource.getBuffer(RenderType.entityCutoutNoCull(WHITE_TEXTURE));
    }

    /**
     * Draws an axis-aligned solid box from {@code (x0, y0, z0)} to {@code (x1, y1, z1)} with RGB tint.
     */
    public static void drawBox(
            PoseStack poseStack,
            VertexConsumer consumer,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float r, float g, float b, float a,
            int packedLight,
            int packedOverlay
    ) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();

        // Down (-Y)
        quad(consumer, pose, normal, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, r * 0.72f, g * 0.72f, b * 0.72f, a, packedLight, packedOverlay);
        // Up (+Y)
        quad(consumer, pose, normal, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0, r, g, b, a, packedLight, packedOverlay);
        // North (-Z)
        quad(consumer, pose, normal, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1, r * 0.86f, g * 0.86f, b * 0.86f, a, packedLight, packedOverlay);
        // South (+Z)
        quad(consumer, pose, normal, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, r * 0.86f, g * 0.86f, b * 0.86f, a, packedLight, packedOverlay);
        // West (-X)
        quad(consumer, pose, normal, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, r * 0.80f, g * 0.80f, b * 0.80f, a, packedLight, packedOverlay);
        // East (+X)
        quad(consumer, pose, normal, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0, r * 0.80f, g * 0.80f, b * 0.80f, a, packedLight, packedOverlay);
    }

    /**
     * Draws a full-bright indicator box (used for status LEDs on instruments and switches).
     */
    public static void drawIndicatorLed(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float r, float g, float b,
            int packedOverlay
    ) {
        drawBox(poseStack, emissiveBuffer(bufferSource),
                x0, y0, z0, x1, y1, z1,
                r, g, b, 1.0f,
                LightTexture.FULL_BRIGHT,
                packedOverlay);
    }

    private static void quad(
            VertexConsumer consumer,
            Matrix4f pose,
            Matrix3f normal,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float nx, float ny, float nz,
            float r, float g, float b, float a,
            int packedLight,
            int packedOverlay
    ) {
        consumer.vertex(pose, x0, y0, z0).color(r, g, b, a).uv(0f, 0f).overlayCoords(packedOverlay).uv2(packedLight).normal(normal, nx, ny, nz).endVertex();
        consumer.vertex(pose, x1, y1, z1).color(r, g, b, a).uv(1f, 0f).overlayCoords(packedOverlay).uv2(packedLight).normal(normal, nx, ny, nz).endVertex();
        consumer.vertex(pose, x2, y2, z2).color(r, g, b, a).uv(1f, 1f).overlayCoords(packedOverlay).uv2(packedLight).normal(normal, nx, ny, nz).endVertex();
        consumer.vertex(pose, x3, y3, z3).color(r, g, b, a).uv(0f, 1f).overlayCoords(packedOverlay).uv2(packedLight).normal(normal, nx, ny, nz).endVertex();
    }
}
