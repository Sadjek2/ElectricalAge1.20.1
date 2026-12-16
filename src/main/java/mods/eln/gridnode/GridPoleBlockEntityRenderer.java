package mods.eln.gridnode;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mods.eln.ElnMod;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Renders sagging two-phase overhead power lines between linked {@link GridPoleBlockEntity} nodes.
 */
public class GridPoleBlockEntityRenderer implements BlockEntityRenderer<GridPoleBlockEntity> {
    private static final ResourceLocation WIRE_TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/block/wire.png");
    private static final int SEGMENTS = 16;
    private static final double HALF_WIDTH = 0.045;

    public GridPoleBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public boolean shouldRenderOffScreen(GridPoleBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 192;
    }

    @Override
    public void render(
            GridPoleBlockEntity be,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        List<GridLinkRecord> links = be.getLinks();
        if (links.isEmpty()) {
            return;
        }
        Level level = be.getLevel();
        BlockPos posA = be.getBlockPos();
        int rotA = facingToYRot(be.getBlockState());
        double[] pALocal = be.getVariant().anchorP();
        double[] gALocal = be.getVariant().anchorG();
        GridCatenaryMath.Vec3d pA = GridCatenaryMath.rotateBlockSpacePoint(pALocal[0], pALocal[1], pALocal[2], rotA);
        GridCatenaryMath.Vec3d gA = GridCatenaryMath.rotateBlockSpacePoint(gALocal[0], gALocal[1], gALocal[2], rotA);

        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(WIRE_TEXTURE));
        PoseStack.Pose pose = poseStack.last();

        for (GridLinkRecord link : links) {
            BlockPos posB = link.targetPos();
            // Render each span once (from the lexicographically smaller BlockPos)
            if (posA.compareTo(posB) >= 0) {
                continue;
            }
            GridPoleVariant varB = GridPoleVariant.UTILITY_POLE;
            int rotB = 0;
            if (level != null) {
                BlockEntity otherBe = level.getBlockEntity(posB);
                if (otherBe instanceof GridPoleBlockEntity otherPole) {
                    varB = otherPole.getVariant();
                    rotB = facingToYRot(otherPole.getBlockState());
                }
            }
            double[] pBLocal = varB.anchorP();
            double[] gBLocal = varB.anchorG();
            GridCatenaryMath.Vec3d pBRel = GridCatenaryMath.rotateBlockSpacePoint(pBLocal[0], pBLocal[1], pBLocal[2], rotB);
            GridCatenaryMath.Vec3d gBRel = GridCatenaryMath.rotateBlockSpacePoint(gBLocal[0], gBLocal[1], gBLocal[2], rotB);

            double dx = posB.getX() - posA.getX();
            double dy = posB.getY() - posA.getY();
            double dz = posB.getZ() - posA.getZ();

            GridCatenaryMath.Vec3d pB = new GridCatenaryMath.Vec3d(dx + pBRel.x(), dy + pBRel.y(), dz + pBRel.z());
            GridCatenaryMath.Vec3d gB = new GridCatenaryMath.Vec3d(dx + gBRel.x(), dy + gBRel.y(), dz + gBRel.z());

            GridCatenaryMath.WirePair pair = GridCatenaryMath.selectNonCrossingPairs(pA, gA, pB, gB);
            int rgb = link.tier().tintColorRgb();
            int r = (rgb >> 16) & 0xFF;
            int g = (rgb >> 8) & 0xFF;
            int b = rgb & 0xFF;

            renderWire(vc, pose, pair.start1(), pair.end1(), r, g, b, packedLight);
            renderWire(vc, pose, pair.start2(), pair.end2(), r, g, b, packedLight);
        }
    }

    private static void renderWire(
            VertexConsumer vc,
            PoseStack.Pose pose,
            GridCatenaryMath.Vec3d start,
            GridCatenaryMath.Vec3d end,
            int r,
            int g,
            int b,
            int packedLight
    ) {
        List<GridCatenaryMath.Vec3d> pts = GridCatenaryMath.computeCatenaryPoints(start, end, SEGMENTS);
        for (int i = 0; i < pts.size() - 1; i++) {
            GridCatenaryMath.Vec3d a = pts.get(i);
            GridCatenaryMath.Vec3d c = pts.get(i + 1);
            GridCatenaryMath.Vec3d dir = c.subtract(a).normalize();

            // Perpendicular horizontal & vertical offsets for crossed ribbon cable
            double hx = -dir.z();
            double hz = dir.x();
            double hLen = Math.sqrt(hx * hx + hz * hz);
            if (hLen < 1e-5) {
                hx = 1.0;
                hz = 0.0;
                hLen = 1.0;
            }
            double wx = (hx / hLen) * HALF_WIDTH;
            double wz = (hz / hLen) * HALF_WIDTH;

            // Horizontal ribbon
            emitQuad(vc, pose,
                    (float) (a.x() - wx), (float) a.y(), (float) (a.z() - wz),
                    (float) (a.x() + wx), (float) a.y(), (float) (a.z() + wz),
                    (float) (c.x() + wx), (float) c.y(), (float) (c.z() + wz),
                    (float) (c.x() - wx), (float) c.y(), (float) (c.z() - wz),
                    r, g, b, packedLight);

            // Vertical ribbon
            emitQuad(vc, pose,
                    (float) a.x(), (float) (a.y() - HALF_WIDTH), (float) a.z(),
                    (float) a.x(), (float) (a.y() + HALF_WIDTH), (float) a.z(),
                    (float) c.x(), (float) (c.y() + HALF_WIDTH), (float) c.z(),
                    (float) c.x(), (float) (c.y() - HALF_WIDTH), (float) c.z(),
                    r, g, b, packedLight);
        }
    }

    private static void emitQuad(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            int r, int g, int b, int packedLight
    ) {
        vertex(vc, pose, x0, y0, z0, 0.0f, 0.0f, r, g, b, packedLight);
        vertex(vc, pose, x1, y1, z1, 1.0f, 0.0f, r, g, b, packedLight);
        vertex(vc, pose, x2, y2, z2, 1.0f, 1.0f, r, g, b, packedLight);
        vertex(vc, pose, x3, y3, z3, 0.0f, 1.0f, r, g, b, packedLight);
    }

    private static void vertex(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float x, float y, float z,
            float u, float v,
            int r, int g, int b, int packedLight
    ) {
        vc.vertex(pose.pose(), x, y, z)
                .color(r, g, b, 255)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(packedLight)
                .normal(pose.normal(), 0.0f, 1.0f, 0.0f)
                .endVertex();
    }

    private static int facingToYRot(BlockState state) {
        if (!state.hasProperty(GridPoleBlock.FACING)) {
            return 0;
        }
        Direction facing = state.getValue(GridPoleBlock.FACING);
        return switch (facing) {
            case WEST -> 0;
            case NORTH -> 90;
            case EAST -> 180;
            case SOUTH -> 270;
            default -> 0;
        };
    }
}
