package com.neighborsbear.colonydynasty.mixin.client;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.WalkAnimationState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 대역이 시민의 걸음을 그대로 따라 걷게 한다. */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Mutable
    @Final
    @Accessor("walkAnimation")
    void colonydynasty$setWalkAnimation(WalkAnimationState state);
}
