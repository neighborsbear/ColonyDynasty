package com.neighborsbear.colonydynasty.mixin;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.research.ILocalResearch;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingUniversity;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.world.Skills;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** 플레이어의 학식이 높을수록 연구가 빨리 끝난다. */
@Mixin(value = BuildingUniversity.class, remap = false)
public abstract class UniversityMixin {
    @Shadow
    public abstract void onSuccess(ILocalResearch research);

    @Inject(method = "onColonyTick", at = @At("HEAD"))
    private void colonydynasty$study(IColony colony, CallbackInfo callback) {
        BuildingUniversity self = (BuildingUniversity) (Object) this;
        if (self.getAllAssignedCitizen().isEmpty() || Math.random() >= 0.6 * Skills.help(colony, Aptitude.LEARNING)) {
            return;
        }
        var manager = colony.getResearchManager();
        List<ILocalResearch> all = manager.getResearchTree().getResearchInProgress();
        if (!all.isEmpty()) {
            ILocalResearch research = all.get(0);
            if (manager.getResearchTree().getResearch(research.getBranch(), research.getId()).research(manager.getResearchEffects(), manager.getResearchTree())) {
                onSuccess(research);
            }
            manager.markDirty();
        }
    }
}
