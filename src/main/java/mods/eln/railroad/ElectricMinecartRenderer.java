package mods.eln.railroad;

import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MinecartRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Client renderer for {@link ElectricMinecartEntity}.
 */
public class ElectricMinecartRenderer extends MinecartRenderer<ElectricMinecartEntity> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("minecraft", "textures/entity/minecart.png");

    public ElectricMinecartRenderer(EntityRendererProvider.Context context) {
        super(context, ModelLayers.MINECART);
    }

    @Override
    public ResourceLocation getTextureLocation(ElectricMinecartEntity entity) {
        return TEXTURE;
    }
}
