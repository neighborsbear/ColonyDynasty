package com.neighborsbear.colonydynasty.mixin;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.core.entity.citizen.citizenhandlers.CitizenHappinessHandler;
import com.neighborsbear.colonydynasty.world.Skills;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 시민의 특성과 플레이어의 기지가 행복에 더해진다. */
@Mixin(value = CitizenHappinessHandler.class, remap = false)
public abstract class CitizenHappinessMixin {
    @Inject(method = "getHappiness", at = @At("RETURN"), cancellable = true)
    private void colonydynasty$mood(IColony colony, ICitizenData citizen, CallbackInfoReturnable<Double> callback) {
        if (colony != null && citizen != null) {
            callback.setReturnValue(Skills.mood(citizen, callback.getReturnValueD()));
        }
    }
}
