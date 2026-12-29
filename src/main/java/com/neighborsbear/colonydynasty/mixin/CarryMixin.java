package com.neighborsbear.colonydynasty.mixin;

import com.neighborsbear.colonydynasty.world.Cradles;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 플레이어에게 안긴 아기는 머리 위가 아니라 품에 있다. */
@Mixin(Entity.class)
public abstract class CarryMixin {
    @Inject(method = "positionRider(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V", at = @At("HEAD"), cancellable = true)
    private void colonydynasty$inArms(Entity rider, Entity.MoveFunction move, CallbackInfo callback) {
        if ((Object) this instanceof Player player && rider instanceof AbstractEntityCitizen baby) {
            Vec3 at = Cradles.arms(player);
            move.accept(rider, at.x, at.y, at.z);
            baby.setYRot(player.yBodyRot + 180);
            baby.yBodyRot = player.yBodyRot + 180;
            baby.yHeadRot = player.yBodyRot + 180;
            callback.cancel();
        }
    }
}
