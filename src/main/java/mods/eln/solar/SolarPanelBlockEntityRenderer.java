package mods.eln.solar;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mods.eln.ElnMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;

import java.util.WeakHashMap;

/**
 * Renders the tilting solar plate for rotating Solar Panels using 1.7.10 {@code RcInterpolator}
 * smoothing ({@code tau = 1.0 s}).
 */
public class SolarPanelBlockEntityRenderer implements BlockEntityRenderer<SolarPanelBlockEntity> {
    public static final ResourceLocation SMALL_ROTATING_PANEL_MODEL =
            new ResourceLocation(ElnMod.MOD_ID, "block/solar_panel_small_rotating_panel");
    public static final ResourceLocation BIG_ROTATING_PANEL_MODEL =
            new ResourceLocation(ElnMod.MOD_ID, "block/solar_panel_2x3_rotating_panel");

    private static final float RC_GAIN = 1.0f;
    private static final float MAX_STEP_SECONDS = 0.05f;

    private static final class AnimState {
        double alpha;
        long lastNanos;

        AnimState(double initialAlpha, long nowNanos) {
            this.alpha = initialAlpha;
            this.lastNanos = nowNanos;
        }
    }

    private final WeakHashMap<SolarPanelBlockEntity, AnimState> animStates = new WeakHashMap<>();

    public SolarPanelBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(
            SolarPanelBlockEntity blockEntity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        SolarPanelTier tier = blockEntity.getTier();
        if (!tier.canRotate) {
            return;
        }

        double targetAlpha = blockEntity.getPanelAlphaForRender();
        Level level = blockEntity.getLevel();
        if (blockEntity.hasTrackerForRender() && level != null) {
            double solarAlpha = SolarPanelCore.computeSolarAlpha(level.getSunAngle(partialTick));
            targetAlpha = tier.clampAlpha(solarAlpha);
        }

        double smoothedAlpha = stepAnimation(blockEntity, targetAlpha);
        float angleDeg = (float) (Math.toDegrees(smoothedAlpha) - 90.0);

        ResourceLocation modelId = tier == SolarPanelTier.BIG_2X3_ROTATING
                ? BIG_ROTATING_PANEL_MODEL
                : SMALL_ROTATING_PANEL_MODEL;
        float pivotY = tier == SolarPanelTier.BIG_2X3_ROTATING ? 0.9375f : 0.5f;

        Minecraft mc = Minecraft.getInstance();
        BakedModel panelModel = mc.getModelManager().getModel(modelId);
        BlockState state = blockEntity.getBlockState();

        poseStack.pushPose();
        poseStack.translate(0.5f, pivotY, 0.5f);
        poseStack.mulPose(Axis.ZP.rotationDegrees(angleDeg));
        poseStack.translate(-0.5f, -pivotY, -0.5f);

        mc.getBlockRenderer().getModelRenderer().renderModel(
                poseStack.last(),
                bufferSource.getBuffer(RenderType.cutout()),
                state,
                panelModel,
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

    private double stepAnimation(SolarPanelBlockEntity blockEntity, double targetAlpha) {
        long now = System.nanoTime();
        AnimState anim = animStates.get(blockEntity);
        if (anim == null) {
            anim = new AnimState(targetAlpha, now);
            animStates.put(blockEntity, anim);
            return targetAlpha;
        }
        float dt = (now - anim.lastNanos) * 1.0e-9f;
        anim.lastNanos = now;
        if (dt > 0.0f) {
            if (dt > MAX_STEP_SECONDS) {
                dt = MAX_STEP_SECONDS;
            }
            anim.alpha += (targetAlpha - anim.alpha) * RC_GAIN * dt;
        }
        return anim.alpha;
    }
}
