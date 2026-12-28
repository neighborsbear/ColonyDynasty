package com.neighborsbear.colonydynasty.platform;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.entity.LivingEntity;

/** 머리에 쓴 왕관. 상자 목록과 그림은 tools/crown.py가 만들고 아이템 모양과 같다. */
final class CrownModel extends HumanoidModel<LivingEntity> {
    /** 어두운 곳에서도 은은하게 보이는 밝기. */
    private static final int GLOW = 9;
    private static CrownModel model;

    private CrownModel(ModelPart root) {
        super(root);
        ModelPart crown = root.getChild("head").getChild("crown");
        crown.xScale = 0.5F;
        crown.yScale = 0.5F;
        crown.zScale = 0.5F;
    }

    static CrownModel get() {
        if (model == null) {
            model = new CrownModel(layer().bakeRoot());
        }
        return model;
    }

    @Override
    public void renderToBuffer(PoseStack matrices, VertexConsumer buffer, int light, int overlay, float red, float green, float blue, float alpha) {
        int glow = LightTexture.pack(Math.max(GLOW, LightTexture.block(light)), LightTexture.sky(light));
        super.renderToBuffer(matrices, buffer, glow, overlay, red, green, blue, alpha);
    }

    private static LayerDefinition layer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        head.addOrReplaceChild("crown", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-11, -2, -11, 22, 2, 22)
                .texOffs(0, 24).addBox(-10, -4, -10, 20, 2, 20)
                .texOffs(0, 0).addBox(-11, -6, -11, 22, 2, 22)
                .texOffs(0, 60).addBox(-10, -15, -10, 8, 9, 8)
                .texOffs(0, 60).addBox(-10, -15, 2, 8, 9, 8)
                .texOffs(0, 60).addBox(2, -15, -10, 8, 9, 8)
                .texOffs(0, 60).addBox(2, -15, 2, 8, 9, 8)
                .texOffs(0, 46).addBox(-11, -16, -2, 22, 10, 4)
                .texOffs(76, 46).addBox(-2, -16, -11, 4, 10, 22)
                .texOffs(32, 60).addBox(-3, -17, -3, 6, 2, 6)
                .texOffs(32, 68).addBox(-1, -21, -1, 2, 4, 2)
                .texOffs(40, 68).addBox(2, -18, -0.5F, 2, 1, 1)
                .texOffs(40, 68).addBox(-4, -18, -0.5F, 2, 1, 1)
                .texOffs(40, 68).addBox(-0.5F, -18, 2, 1, 1, 2)
                .texOffs(40, 68).addBox(-0.5F, -18, -4, 1, 1, 2)
                .texOffs(56, 60).addBox(4, -23, -0.5F, 1, 5, 1)
                .texOffs(56, 60).addBox(-5, -23, -0.5F, 1, 5, 1)
                .texOffs(56, 60).addBox(-0.5F, -23, 4, 1, 5, 1)
                .texOffs(56, 60).addBox(-0.5F, -23, -5, 1, 5, 1)
                .texOffs(40, 68).addBox(3, -24, -0.5F, 1, 1, 1)
                .texOffs(40, 68).addBox(-4, -24, -0.5F, 1, 1, 1)
                .texOffs(40, 68).addBox(-0.5F, -24, 3, 1, 1, 1)
                .texOffs(40, 68).addBox(-0.5F, -24, -4, 1, 1, 1)
                .texOffs(40, 68).addBox(0.5F, -25, -0.5F, 2, 1, 1)
                .texOffs(40, 68).addBox(-2.5F, -25, -0.5F, 2, 1, 1)
                .texOffs(40, 68).addBox(-0.5F, -25, 0.5F, 1, 1, 2)
                .texOffs(40, 68).addBox(-0.5F, -25, -2.5F, 1, 1, 2)
                .texOffs(56, 60).addBox(-0.5F, -29, -0.5F, 1, 5, 1)
                .texOffs(60, 60).addBox(-1.5F, -27, -0.5F, 3, 1, 1), PartPose.offset(0, -5.5F, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }
}
