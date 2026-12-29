package com.neighborsbear.colonydynasty.mixin;

import com.minecolonies.api.entity.citizen.AbstractCivilianEntity;
import com.minecolonies.api.entity.other.AbstractFastMinecoloniesEntity;
import com.neighborsbear.colonydynasty.world.Cradles;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MineColonies의 시민은 의자와 수레에만 앉는다. 아기는 플레이어의 품과 요람에도 있을 수 있게 한다. */
@Mixin(value = AbstractCivilianEntity.class)
public abstract class CivilianMixin extends AbstractFastMinecoloniesEntity {
    private CivilianMixin(EntityType<? extends AbstractFastMinecoloniesEntity> type, Level level) {
        super(type, level);
    }

    // MineColonies의 메서드라 자동 변환이 안 된다. 개발 환경의 이름과 배포 환경의 이름을 함께 적는다
    @Inject(method = {"startRiding(Lnet/minecraft/world/entity/Entity;Z)Z", "m_7998_(Lnet/minecraft/world/entity/Entity;Z)Z"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void colonydynasty$cradle(Entity vehicle, boolean force, CallbackInfoReturnable<Boolean> callback) {
        if (Cradles.holds(vehicle, this)) {
            callback.setReturnValue(super.startRiding(vehicle, force));
        }
    }
}
