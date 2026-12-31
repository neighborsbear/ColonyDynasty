package com.neighborsbear.colonydynasty.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.core.Engine;
import com.neighborsbear.colonydynasty.platform.Ids;
import com.neighborsbear.colonydynasty.world.SiegeEngine;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** 공성 무기를 그린다. 내구도가 3분의 2와 3분의 1 밑으로 내려가면 금 간 그림을 쓴다. */
public final class SiegeRenderer extends EntityRenderer<SiegeEngine> {
    private final SiegeModel model;
    private final ResourceLocation[] textures = new ResourceLocation[3];

    public SiegeRenderer(EntityRendererProvider.Context context, Engine kind) {
        super(context);
        model = new SiegeModel(kind);
        for (int i = 0; i < 3; i++) {
            textures[i] = Ids.of(ColonyDynasty.MOD_ID, "textures/entity/siege/" + kind.key() + (i == 0 ? "" : "_" + i) + ".png");
        }
        shadowRadius = (float) kind.width / 2;
    }

    @Override
    public void render(SiegeEngine engine, float yaw, float partialTicks, PoseStack matrices, MultiBufferSource buffers, int light) {
        matrices.pushPose();
        matrices.mulPose(Axis.YP.rotationDegrees(-yaw));
        // 상자는 x와 y를 뒤집어 적었다
        matrices.scale(-1, -1, 1);
        model.pose(engine, partialTicks, (int) engine.level().getGameTime() - engine.act() + partialTicks);
        model.root.render(matrices, buffers.getBuffer(RenderType.entityCutout(getTextureLocation(engine))), light, OverlayTexture.NO_OVERLAY);
        matrices.popPose();
        super.render(engine, yaw, partialTicks, matrices, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(SiegeEngine engine) {
        return textures[engine.percent() > 66 ? 0 : engine.percent() > 33 ? 1 : 2];
    }
}
