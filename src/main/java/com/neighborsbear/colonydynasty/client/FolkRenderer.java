package com.neighborsbear.colonydynasty.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.neighborsbear.colonydynasty.world.Townsman;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/** 이웃 사람과 병사를 MCA의 모습으로 그린다. */
public final class FolkRenderer extends EntityRenderer<Townsman> {
    public FolkRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.5F;
    }

    @Override
    public void render(Townsman townsman, float yaw, float partialTicks, PoseStack matrices, MultiBufferSource buffers, int light) {
        Puppets.render(townsman, yaw, partialTicks, matrices, buffers, light);
        super.render(townsman, yaw, partialTicks, matrices, buffers, light);
    }

    /** 가까이서 바라볼 때만 이름을 보인다. */
    @Override
    protected boolean shouldShowName(Townsman townsman) {
        return townsman.hasCustomName() && townsman == entityRenderDispatcher.crosshairPickEntity && entityRenderDispatcher.distanceToSqr(townsman) < 256;
    }

    /** 대역이 그리므로 쓰이지 않는다. */
    @Override
    public ResourceLocation getTextureLocation(Townsman townsman) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
