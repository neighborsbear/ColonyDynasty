package com.neighborsbear.colonydynasty.mixin;

import com.neighborsbear.colonydynasty.world.Cradles;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 품에 안긴 아기는 머리 위가 아니라 품에 있다. 아기는 시민일 수도, 어린 플레이어일 수도 있다. */
@Mixin(Entity.class)
public abstract class CarryMixin {
    @Inject(method = "positionRider(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V", at = @At("HEAD"), cancellable = true)
    private void colonydynasty$inArms(Entity rider, Entity.MoveFunction move, CallbackInfo callback) {
        boolean baby = rider instanceof AbstractEntityCitizen && (Object) this instanceof Player;
        boolean player = rider instanceof Player && ((Object) this instanceof Player || (Object) this instanceof AbstractEntityCitizen);
        if ((baby || player) && (Object) this instanceof LivingEntity holder) {
            Vec3 at = Cradles.arms(holder);
            move.accept(rider, at.x, at.y, at.z);
            LivingEntity held = (LivingEntity) rider;
            held.yBodyRot = holder.yBodyRot + 180;
            if (baby) {
                // 어린 플레이어는 자기가 보고 싶은 곳을 본다
                held.setYRot(held.yBodyRot);
                held.yHeadRot = held.yBodyRot;
            }
            callback.cancel();
        }
    }
}
