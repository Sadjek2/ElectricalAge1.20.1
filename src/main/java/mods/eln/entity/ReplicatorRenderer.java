package mods.eln.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import mods.eln.ElnMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Client renderer for {@link ReplicatorEntity}.
 */
public class ReplicatorRenderer extends MobRenderer<ReplicatorEntity, ReplicatorModel> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/entity/replicator.png");

    public ReplicatorRenderer(EntityRendererProvider.Context context) {
        super(context, new ReplicatorModel(context.bakeLayer(ReplicatorModel.LAYER_LOCATION)), 0.35f);
    }

    @Override
    protected void scale(ReplicatorEntity entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(0.55f, 0.55f, 0.55f);
    }

    @Override
    public ResourceLocation getTextureLocation(ReplicatorEntity entity) {
        return TEXTURE;
    }
}
