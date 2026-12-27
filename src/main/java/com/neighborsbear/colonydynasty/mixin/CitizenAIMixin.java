package com.neighborsbear.colonydynasty.mixin;

import com.minecolonies.api.entity.ai.statemachine.states.CitizenAIState;
import com.minecolonies.api.entity.ai.statemachine.states.IState;
import com.minecolonies.core.entity.ai.workers.CitizenAI;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import com.neighborsbear.colonydynasty.world.Followers;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 플레이어를 따라가거나 기다리는 동안 시민의 다른 일을 멈춘다. */
@Mixin(value = CitizenAI.class, remap = false)
public abstract class CitizenAIMixin {
    @Shadow
    @Final
    private EntityCitizen citizen;

    @Inject(method = "calculateNextState", at = @At("HEAD"), cancellable = true)
    private void colonydynasty$follow(CallbackInfoReturnable<IState> callback) {
        if (Followers.move(citizen)) {
            callback.setReturnValue(CitizenAIState.INACTIVE);
        }
    }
}
