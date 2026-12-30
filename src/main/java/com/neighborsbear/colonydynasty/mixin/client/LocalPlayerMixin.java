package com.neighborsbear.colonydynasty.mixin.client;

import com.neighborsbear.colonydynasty.client.CommandScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 지휘 화면에서 카메라가 떠나 있어도 몸은 계속 떨어지고 밀려나며 서버에 자리를 알린다. 알리지 않으면 떠 있는 것으로 보고 서버가 내보낼 수 있다. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Inject(method = "isControlledCamera", at = @At("HEAD"), cancellable = true)
    private void colonydynasty$keepBody(CallbackInfoReturnable<Boolean> callback) {
        if (Minecraft.getInstance().screen instanceof CommandScreen) {
            callback.setReturnValue(true);
        }
    }
}
