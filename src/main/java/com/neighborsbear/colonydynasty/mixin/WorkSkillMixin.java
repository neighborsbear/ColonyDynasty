package com.neighborsbear.colonydynasty.mixin;

import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.core.entity.ai.workers.AbstractAISkeleton;
import com.minecolonies.core.entity.ai.workers.AbstractEntityAIBasic;
import com.minecolonies.core.entity.ai.workers.AbstractEntityAIStructure;
import com.minecolonies.core.entity.ai.workers.crafting.AbstractEntityAICrafting;
import com.neighborsbear.colonydynasty.world.Skills;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 부지런하거나 게으른 시민은 일솜씨가 다르고, 플레이어의 기예는 만들고 짓는 시민을 돕는다. */
@Mixin(value = AbstractEntityAIBasic.class, remap = false)
public abstract class WorkSkillMixin<J extends IJob<?>> extends AbstractAISkeleton<J> {
    private WorkSkillMixin(J job) {
        super(job);
    }

    @Inject(method = "getPrimarySkillLevel", at = @At("RETURN"), cancellable = true)
    private void colonydynasty$work(CallbackInfoReturnable<Integer> callback) {
        Object self = this;
        if (worker.getCitizenData() != null) {
            callback.setReturnValue(Skills.work(worker.getCitizenData(), callback.getReturnValueI(), self instanceof AbstractEntityAICrafting || self instanceof AbstractEntityAIStructure));
        }
    }
}
