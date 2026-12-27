package com.neighborsbear.colonydynasty.mixin;

import com.neighborsbear.colonydynasty.world.DynastyService;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.entity.citizen.Skill;
import com.minecolonies.core.entity.citizen.citizenhandlers.CitizenSkillHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** 재능에 따라 경험치를 더 많이 또는 적게 얻는다. */
@Mixin(value = CitizenSkillHandler.class, remap = false)
public abstract class CitizenSkillHandlerMixin {
    @ModifyVariable(method = "addXpToSkill", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private double colonydynasty$learn(double xp, Skill skill, double original, ICitizenData citizen) {
        return xp > 0 && citizen != null ? xp * DynastyService.learning(citizen, skill) : xp;
    }
}
