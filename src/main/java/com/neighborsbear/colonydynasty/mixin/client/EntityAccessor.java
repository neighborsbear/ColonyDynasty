package com.neighborsbear.colonydynasty.mixin.client;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 대역이 시민과 같은 의자에 앉은 자세를 하게 한다. */
@Mixin(Entity.class)
public interface EntityAccessor {
    @Accessor("vehicle")
    void colonydynasty$setVehicle(Entity vehicle);
}
