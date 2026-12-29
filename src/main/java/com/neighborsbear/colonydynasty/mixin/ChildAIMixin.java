package com.neighborsbear.colonydynasty.mixin;

import com.minecolonies.core.entity.ai.minimal.EntityAICitizenChild;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import com.neighborsbear.colonydynasty.world.Schooling;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MineColonies의 어린 시절은 가문의 아이에게 아기 시절이다. 그때가 끝나면 어른이 되는 대신 배우기 시작한다. */
@Mixin(value = EntityAICitizenChild.class, remap = false)
public abstract class ChildAIMixin {
    @Shadow
    @Final
    protected EntityCitizen child;

    @Inject(method = "tryGrowUp", at = @At("HEAD"), cancellable = true)
    private void colonydynasty$learning(CallbackInfoReturnable<Boolean> callback) {
        if (Schooling.learning(child.getCitizenData())) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "tryGrowUp", at = @At(value = "INVOKE", target = "Lcom/minecolonies/api/colony/IColony;getEventDescriptionManager()Lcom/minecolonies/api/colony/managers/interfaces/IEventDescriptionManager;"), cancellable = true)
    private void colonydynasty$wean(CallbackInfoReturnable<Boolean> callback) {
        if (Schooling.wean(child.getCitizenData())) {
            callback.setReturnValue(false);
        }
    }
}
