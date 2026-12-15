package mods.eln.entity;

import mods.eln.ElnMod;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * 1.20.1 {@link HierarchicalModel} for {@link ReplicatorEntity}, ported from 1.7.10 {@code ReplicatorModel}.
 */
public class ReplicatorModel extends HierarchicalModel<ReplicatorEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ElnMod.MOD_ID, "replicator"), "main");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart rightHindLeg;
    private final ModelPart leftHindLeg;
    private final ModelPart rightMidHindLeg;
    private final ModelPart leftMidHindLeg;
    private final ModelPart rightMidFrontLeg;
    private final ModelPart leftMidFrontLeg;
    private final ModelPart rightFrontLeg;
    private final ModelPart leftFrontLeg;

    public ReplicatorModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.rightHindLeg = root.getChild("right_hind_leg");
        this.leftHindLeg = root.getChild("left_hind_leg");
        this.rightMidHindLeg = root.getChild("right_mid_hind_leg");
        this.leftMidHindLeg = root.getChild("left_mid_hind_leg");
        this.rightMidFrontLeg = root.getChild("right_mid_front_leg");
        this.leftMidFrontLeg = root.getChild("left_mid_front_leg");
        this.rightFrontLeg = root.getChild("right_front_leg");
        this.leftFrontLeg = root.getChild("left_front_leg");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(32, 4).addBox(-4.0f, -4.0f, -8.0f, 8.0f, 8.0f, 8.0f),
                PartPose.offset(0.0f, 15.0f, -3.0f));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.0f, -3.0f, -3.0f, 6.0f, 6.0f, 6.0f),
                PartPose.offset(0.0f, 15.0f, 0.0f));
        root.addOrReplaceChild("rear_end", CubeListBuilder.create()
                        .texOffs(0, 12).addBox(-5.0f, -4.0f, -6.0f, 10.0f, 8.0f, 12.0f),
                PartPose.offset(0.0f, 15.0f, 9.0f));

        CubeListBuilder legRight = CubeListBuilder.create().texOffs(18, 0).addBox(-15.0f, -1.0f, -1.0f, 16.0f, 2.0f, 2.0f);
        CubeListBuilder legLeft = CubeListBuilder.create().texOffs(18, 0).addBox(-1.0f, -1.0f, -1.0f, 16.0f, 2.0f, 2.0f);

        root.addOrReplaceChild("right_hind_leg", legRight, PartPose.offset(-4.0f, 15.0f, 2.0f));
        root.addOrReplaceChild("left_hind_leg", legLeft, PartPose.offset(4.0f, 15.0f, 2.0f));
        root.addOrReplaceChild("right_mid_hind_leg", legRight, PartPose.offset(-4.0f, 15.0f, 1.0f));
        root.addOrReplaceChild("left_mid_hind_leg", legLeft, PartPose.offset(4.0f, 15.0f, 1.0f));
        root.addOrReplaceChild("right_mid_front_leg", legRight, PartPose.offset(-4.0f, 15.0f, 0.0f));
        root.addOrReplaceChild("left_mid_front_leg", legLeft, PartPose.offset(4.0f, 15.0f, 0.0f));
        root.addOrReplaceChild("right_front_leg", legRight, PartPose.offset(-4.0f, 15.0f, -1.0f));
        root.addOrReplaceChild("left_front_leg", legLeft, PartPose.offset(4.0f, 15.0f, -1.0f));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(ReplicatorEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.head.yRot = netHeadYaw * ((float) Math.PI / 180.0f);
        this.head.xRot = headPitch * ((float) Math.PI / 180.0f);

        float zAngle = (float) Math.PI / 4.0f;
        this.rightHindLeg.zRot = -zAngle;
        this.leftHindLeg.zRot = zAngle;
        this.rightMidHindLeg.zRot = -zAngle * 0.74f;
        this.leftMidHindLeg.zRot = zAngle * 0.74f;
        this.rightMidFrontLeg.zRot = -zAngle * 0.74f;
        this.leftMidFrontLeg.zRot = zAngle * 0.74f;
        this.rightFrontLeg.zRot = -zAngle;
        this.leftFrontLeg.zRot = zAngle;

        float ySwing = (float) Math.PI / 8.0f;
        this.rightHindLeg.yRot = ySwing * 2.0f;
        this.leftHindLeg.yRot = -ySwing * 2.0f;
        this.rightMidHindLeg.yRot = ySwing;
        this.leftMidHindLeg.yRot = -ySwing;
        this.rightMidFrontLeg.yRot = -ySwing;
        this.leftMidFrontLeg.yRot = ySwing;
        this.rightFrontLeg.yRot = -ySwing * 2.0f;
        this.leftFrontLeg.yRot = ySwing * 2.0f;

        float f3 = -(Mth.cos(limbSwing * 0.6662f * 2.0f) * 0.4f) * limbSwingAmount;
        float f4 = -(Mth.cos(limbSwing * 0.6662f * 2.0f + (float) Math.PI) * 0.4f) * limbSwingAmount;
        float f5 = -(Mth.cos(limbSwing * 0.6662f * 2.0f + ((float) Math.PI / 2.0f)) * 0.4f) * limbSwingAmount;
        float f6 = -(Mth.cos(limbSwing * 0.6662f * 2.0f + ((float) Math.PI * 1.5f)) * 0.4f) * limbSwingAmount;

        this.rightHindLeg.yRot += f3;
        this.leftHindLeg.yRot -= f3;
        this.rightMidHindLeg.yRot += f4;
        this.leftMidHindLeg.yRot -= f4;
        this.rightMidFrontLeg.yRot += f5;
        this.leftMidFrontLeg.yRot -= f5;
        this.rightFrontLeg.yRot += f6;
        this.leftFrontLeg.yRot -= f6;
    }
}
