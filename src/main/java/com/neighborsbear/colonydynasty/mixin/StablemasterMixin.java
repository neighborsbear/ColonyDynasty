package com.neighborsbear.colonydynasty.mixin;

import com.minecolonies.api.entity.ai.statemachine.AITarget;
import com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState;
import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import com.minecolonies.api.items.ModTags;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingStable;
import com.minecolonies.core.colony.jobs.JobStablemaster;
import com.minecolonies.core.entity.ai.workers.production.herders.AbstractEntityAIHerder;
import com.minecolonies.core.entity.ai.workers.production.herders.EntityAIWorkStablemaster;
import com.neighborsbear.colonydynasty.world.StableCare;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.Predicate;

/** 마구간지기가 주인 있는 말을 군마로 만들지 않고, 다친 말과 새끼를 먹이고, 남는 말을 팔게 한다. 바꿀 곳이 달라졌으면 그 부분만 쉰다. */
@Mixin(value = EntityAIWorkStablemaster.class, remap = false)
public abstract class StablemasterMixin extends AbstractEntityAIHerder<JobStablemaster, BuildingStable> {
    @Unique
    private AbstractHorse colonydynasty$horse;

    private StablemasterMixin(JobStablemaster job) {
        super(job);
    }

    @Shadow
    protected abstract int countCurrentMounts();

    @SuppressWarnings("unchecked")
    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void colonydynasty$learn(JobStablemaster job, CallbackInfo callback) {
        registerTargets(new AITarget<IAIState>(StableCare.State.TEND, this::colonydynasty$tend, 10), new AITarget<IAIState>(StableCare.State.SELL, this::colonydynasty$sell, 10));
    }

    @Inject(method = "decideWhatToDo", at = @At("HEAD"), cancellable = true, require = 0)
    private void colonydynasty$look(CallbackInfoReturnable<IAIState> callback) {
        // 군마를 돌보는 일이 밀리지 않게 가끔만 본다
        if (!StableCare.on() || worker.getRandom().nextInt(3) != 0) {
            return;
        }
        List<? extends Animal> animals = searchForAnimals(animal -> animal instanceof AbstractHorse);
        colonydynasty$horse = StableCare.needy(animals);
        if (colonydynasty$horse != null && checkIfRequestForTagExistOrCreateAsync(ModTags.feed, 4)) {
            callback.setReturnValue(StableCare.State.TEND);
            return;
        }
        colonydynasty$horse = StableCare.surplus(building, animals, countCurrentMounts() >= building.getBuildingLevel() * 2);
        if (colonydynasty$horse != null) {
            callback.setReturnValue(StableCare.State.SELL);
        }
    }

    /** 아직 다가가는 중이면 false. */
    @Unique
    private boolean colonydynasty$reach() {
        // 바로 옆에 있으면 길을 찾지 않는다
        return worker.distanceToSqr(colonydynasty$horse) < 9 || walkToSafePos(colonydynasty$horse.blockPosition());
    }

    @Unique
    private boolean colonydynasty$gone() {
        return colonydynasty$horse == null || !colonydynasty$horse.isAlive() || !building.isInBuilding(colonydynasty$horse.blockPosition());
    }

    @Unique
    private IAIState colonydynasty$tend() {
        if (!colonydynasty$gone()) {
            if (!colonydynasty$reach()) {
                return StableCare.State.TEND;
            }
            if (StableCare.feed(worker.getInventoryCitizen(), worker, colonydynasty$horse)) {
                worker.getCitizenExperienceHandler().addExperience(XP_PER_ACTION);
                incrementActionsDoneAndDecSaturation();
            }
        }
        colonydynasty$horse = null;
        return AIWorkerState.DECIDE;
    }

    @Unique
    private IAIState colonydynasty$sell() {
        if (!colonydynasty$gone()) {
            if (!colonydynasty$reach()) {
                return StableCare.State.SELL;
            }
            StableCare.sell(building, worker.getInventoryCitizen(), colonydynasty$horse);
            incrementActionsDone();
        }
        colonydynasty$horse = null;
        return AIWorkerState.DECIDE;
    }

    @Redirect(method = "convertMount", at = @At(value = "INVOKE", target = "Lcom/minecolonies/core/entity/ai/workers/production/herders/EntityAIWorkStablemaster;searchForAnimals(Ljava/util/function/Predicate;)Ljava/util/List;"), require = 0)
    private List<? extends Animal> colonydynasty$recruits(EntityAIWorkStablemaster self, Predicate<Animal> wanted) {
        return self.searchForAnimals(wanted.and(animal -> !StableCare.unfit(animal)));
    }

    @Inject(method = "findNearbyUnstabledHorses", at = @At("RETURN"), cancellable = true, require = 0)
    private void colonydynasty$leaveOwned(CallbackInfoReturnable<List<AbstractHorse>> callback) {
        List<AbstractHorse> found = callback.getReturnValue();
        if (found != null && found.stream().anyMatch(horse -> StableCare.kept((Entity) horse))) {
            callback.setReturnValue(new java.util.ArrayList<>(found.stream().filter(horse -> !StableCare.kept((Entity) horse)).toList()));
        }
    }
}
