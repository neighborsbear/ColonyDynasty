package com.neighborsbear.colonydynasty.mixin;

import com.neighborsbear.colonydynasty.world.DynastyService;
import com.neighborsbear.colonydynasty.world.PersonHolder;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.core.colony.CitizenData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

/** 시민에게 가계도 id를 붙이고, 아이가 어른이 되는 때를 알아낸다. */
@Mixin(value = CitizenData.class, remap = false)
public abstract class CitizenDataMixin implements PersonHolder {
    @Unique
    private static final String colonydynasty$TAG = "colonydynastyPerson";

    @Unique
    private UUID colonydynasty$person;

    @Override
    public UUID colonydynasty$getPerson() {
        return colonydynasty$person;
    }

    @Override
    public void colonydynasty$setPerson(UUID person) {
        colonydynasty$person = person;
    }

    @Inject(method = "serializeNBT(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/nbt/CompoundTag;", at = @At("RETURN"))
    private void colonydynasty$save(HolderLookup.Provider registries, CallbackInfoReturnable<CompoundTag> callback) {
        if (colonydynasty$person != null) {
            callback.getReturnValue().putUUID(colonydynasty$TAG, colonydynasty$person);
        }
    }

    @Inject(method = "deserializeNBT(Lnet/minecraft/core/HolderLookup$Provider;Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"))
    private void colonydynasty$load(HolderLookup.Provider registries, CompoundTag tag, CallbackInfo callback) {
        colonydynasty$person = tag.hasUUID(colonydynasty$TAG) ? tag.getUUID(colonydynasty$TAG) : null;
    }

    @Inject(method = "setIsChild", at = @At("HEAD"))
    private void colonydynasty$growUp(boolean child, CallbackInfo callback) {
        ICitizenData self = (ICitizenData) this;
        if (!child && self.isChild() && self.getColony() != null) {
            DynastyService.onAdult(self);
        }
    }
}
