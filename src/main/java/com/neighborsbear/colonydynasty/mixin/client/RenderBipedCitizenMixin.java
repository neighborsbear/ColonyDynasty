package com.neighborsbear.colonydynasty.mixin.client;

import com.minecolonies.api.client.render.modeltype.CitizenModel;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.client.render.RenderBipedCitizen;
import com.mojang.blaze3d.vertex.PoseStack;
import com.neighborsbear.colonydynasty.client.Puppets;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 시민을 MCA의 모습으로 그린다. 이름표와 상태 그림은 MineColonies의 것을 쓴다. */
@Mixin(value = RenderBipedCitizen.class)
public abstract class RenderBipedCitizenMixin extends MobRenderer<AbstractEntityCitizen, CitizenModel<AbstractEntityCitizen>> {
    private RenderBipedCitizenMixin(EntityRendererProvider.Context context) {
        super(context, null, 0);
    }

    // MineColonies의 메서드라 자동 변환이 안 된다. 개발 환경의 이름과 배포 환경의 이름을 함께 적는다
    @Inject(method = {"render(Lcom/minecolonies/api/entity/citizen/AbstractEntityCitizen;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            "m_7392_(Lcom/minecolonies/api/entity/citizen/AbstractEntityCitizen;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"},
            at = @At("HEAD"), cancellable = true, remap = false)
    private void colonydynasty$drawAsMca(AbstractEntityCitizen citizen, float yaw, float partialTicks, PoseStack matrices, MultiBufferSource buffers, int light, CallbackInfo callback) {
        // 유령 시간과, 후원자의 전용 그림이 있는 시민은 원래대로 그린다
        if (RenderBipedCitizen.isItGhostTime || citizen.getCitizenDataView() != null && citizen.getCitizenDataView().getCustomTexture() != null) {
            return;
        }
        if (!Puppets.render(citizen, yaw, partialTicks, matrices, buffers, light)) {
            if (Puppets.waiting(citizen)) {
                callback.cancel();
            }
            return;
        }
        if (shouldShowName(citizen)) {
            renderNameTag(citizen, citizen.getDisplayName(), matrices, buffers, light);
        }
        callback.cancel();
    }
}
