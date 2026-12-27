package com.neighborsbear.colonydynasty.mixin;

import com.minecolonies.core.colony.buildings.modules.LivingBuildingModule;
import com.neighborsbear.colonydynasty.world.DynastyService;
import com.neighborsbear.colonydynasty.world.SocialService;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.entity.citizen.citizenhandlers.ICitizenSkillHandler;
import com.minecolonies.api.colony.CitizenNameFile;
import com.minecolonies.core.colony.managers.ReproductionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;
import java.util.Random;

/** 정착지의 출생을 알아낸다. MineColonies는 출생 이벤트(BORN)를 정의만 하고 보내지 않는다. */
@Mixin(value = ReproductionManager.class, remap = false)
public abstract class ReproductionManagerMixin {
    @Unique
    private ICitizenData colonydynasty$parentA;
    @Unique
    private ICitizenData colonydynasty$parentB;

    /** 부모 후보를 고르는 곳. */
    @Redirect(method = "trySpawnChild", at = @At(value = "INVOKE", target = "Lcom/minecolonies/core/colony/buildings/modules/LivingBuildingModule;getAssignedCitizen()Ljava/util/List;"))
    private List<ICitizenData> colonydynasty$candidates(LivingBuildingModule module) {
        return SocialService.withoutPlayersPartners(module.getAssignedCitizen());
    }

    /** 부모가 정해지는 곳. */
    @Redirect(method = "trySpawnChild", at = @At(value = "INVOKE", target = "Lcom/minecolonies/api/entity/citizen/citizenhandlers/ICitizenSkillHandler;init(Lcom/minecolonies/api/colony/IColony;Lcom/minecolonies/api/colony/ICitizenData;Lcom/minecolonies/api/colony/ICitizenData;Ljava/util/Random;)V"))
    private void colonydynasty$rememberParents(ICitizenSkillHandler handler, IColony colony, ICitizenData a, ICitizenData b, Random random) {
        handler.init(colony, a, b, random);
        colonydynasty$parentA = a;
        colonydynasty$parentB = b;
    }

    /** 아이의 이름이 정해지는 곳. 여기서부터 아이의 정보가 모두 갖춰진다. */
    @Redirect(method = "trySpawnChild", at = @At(value = "INVOKE", target = "Lcom/minecolonies/api/colony/ICitizenData;generateName(Ljava/util/Random;Ljava/lang/String;Ljava/lang/String;Lcom/minecolonies/api/colony/CitizenNameFile;)V"))
    private void colonydynasty$born(ICitizenData child, Random random, String nameA, String nameB, CitizenNameFile names) {
        child.generateName(random, nameA, nameB, names);
        ICitizenData a = colonydynasty$parentA;
        ICitizenData b = colonydynasty$parentB;
        colonydynasty$parentA = null;
        colonydynasty$parentB = null;
        DynastyService.onBirth(child, a, b);
    }
}
