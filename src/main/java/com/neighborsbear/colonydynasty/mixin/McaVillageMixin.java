package com.neighborsbear.colonydynasty.mixin;

import com.neighborsbear.colonydynasty.platform.ModConfig;
import forge.net.conczin.mca.server.world.data.VillageManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MCA의 마을을 멈춘다. 여관 방문객, 현상금 사냥꾼, 사신이 여기서 나온다. */
@Mixin(value = VillageManager.class, remap = false)
public abstract class McaVillageMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void colonydynasty$stopVillages(CallbackInfo callback) {
        if (!ModConfig.mcaVillagers()) {
            callback.cancel();
        }
    }
}
