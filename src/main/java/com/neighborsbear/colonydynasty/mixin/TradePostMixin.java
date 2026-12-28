package com.neighborsbear.colonydynasty.mixin;

import com.neighborsbear.colonydynasty.world.Lands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Rural Routes의 무역소는 바닐라 주민이 사는 마을 옆에서만 열린다. 콜로니 마을과 정착지도 마을로 친다. 그 모드가 없으면 아무 일도 없다. */
@Pseudo
@Mixin(targets = "github.mczme.ruralroutes.core.node.CommercialNodeManager", remap = false)
public abstract class TradePostMixin {
    @Inject(method = "hasVillageNearby", at = @At("HEAD"), cancellable = true, remap = false)
    private static void colonydynasty$countColonies(Level level, BlockPos pos, CallbackInfoReturnable<Boolean> callback) {
        if (level instanceof ServerLevel server && Lands.inhabited(server, pos)) {
            callback.setReturnValue(true);
        }
    }
}
