package com.neighborsbear.colonydynasty.mixin;

import com.minecolonies.api.entity.ai.statemachine.AITarget;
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
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 플레이어를 따라가거나 기다리는 동안 시민의 다른 일을 멈춘다. */
@Mixin(value = CitizenAI.class, remap = false)
public abstract class CitizenAIMixin {
    @Shadow
    @Final
    private EntityCitizen citizen;

    @Shadow
    private IState lastState;

    /** 나갈 길이 없는 상태로는 들어가지 못하고 한가한 상태로 되돌아가므로, 우리가 데리고 있는 동안 머물 자리를 만든다. */
    @Inject(method = "<init>", at = @At("TAIL"))
    private void colonydynasty$hold(EntityCitizen owner, CallbackInfo callback) {
        owner.getCitizenAI().addTransition(new AITarget<>(CitizenAIState.INACTIVE, () -> false, () -> null, 20));
    }

    @Inject(method = "calculateNextState", at = @At("HEAD"), cancellable = true)
    private void colonydynasty$follow(CallbackInfoReturnable<IState> callback) {
        if (Followers.move(citizen)) {
            // 앞서 쉬게 한 뒤에 다른 일을 시작했으면, 이미 쉬는 줄 알고 넘어가지 않게 한다
            if (citizen.getCitizenAI().getState() != CitizenAIState.INACTIVE) {
                lastState = null;
            }
            callback.setReturnValue(CitizenAIState.INACTIVE);
        }
    }
}
