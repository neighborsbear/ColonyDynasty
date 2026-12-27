package com.neighborsbear.colonydynasty.mixin;

import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.conczin.mca.server.SpawnQueue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 마을 주민과 좀비 주민을 MCA 주민으로 바꾸지 못하게 한다. 그러면 바닐라 주민이 그대로 남는다. */
@Mixin(value = SpawnQueue.class, remap = false)
public abstract class McaSpawnMixin {
    @Inject(method = "canConvertAutomatically", at = @At("HEAD"), cancellable = true)
    private static void colonydynasty$keepVanilla(CallbackInfoReturnable<Boolean> callback) {
        if (!ModConfig.mcaVillagers()) {
            callback.setReturnValue(false);
        }
    }
}
