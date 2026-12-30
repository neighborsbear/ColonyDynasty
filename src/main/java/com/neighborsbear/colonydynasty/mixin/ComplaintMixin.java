package com.neighborsbear.colonydynasty.mixin;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.core.colony.interactionhandling.ServerCitizenInteraction;
import com.minecolonies.core.colony.interactionhandling.StandardInteraction;
import com.neighborsbear.colonydynasty.world.Promises;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 주민의 하소연에 "그럴게요!"라고 답하면 약속으로 적는다. MineColonies는 이 답을 기록으로 남기지 않는다. */
@Mixin(value = ServerCitizenInteraction.class, remap = false)
public abstract class ComplaintMixin {
    @Shadow
    protected Component validatorId;

    @Inject(method = "onServerResponseTriggered(ILnet/minecraft/world/entity/player/Player;Lcom/minecolonies/api/colony/ICitizenData;)V", at = @At("HEAD"))
    private void colonydynasty$promise(int responseId, Player player, ICitizenData data, CallbackInfo callback) {
        ServerCitizenInteraction self = (ServerCitizenInteraction) (Object) this;
        if (self.getClass() != StandardInteraction.class || validatorId == null || !(player instanceof ServerPlayer served)) {
            return;
        }
        Component response = self.getPossibleResponses().get(responseId);
        if (response.getContents() instanceof TranslatableContents text && text.getKey().equals(StandardInteraction.INTERACTION_R_OKAY)) {
            Promises.note(served, data, validatorId, self.getInquiry());
        }
    }
}
