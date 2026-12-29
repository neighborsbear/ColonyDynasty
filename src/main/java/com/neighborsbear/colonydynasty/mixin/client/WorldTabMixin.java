package com.neighborsbear.colonydynasty.mixin.client;

import com.neighborsbear.colonydynasty.client.StartButtons;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 월드 만들기 화면의 월드 탭에 시작 왕국 버튼을 더한다. 여기서 this는 월드 탭 자신이다. */
@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$WorldTab")
public abstract class WorldTabMixin {
    // 바깥 화면은 안쪽 클래스 생성자의 첫 인자다
    @Inject(method = "<init>", at = @At("TAIL"))
    private void colonydynasty$addStartButtons(CreateWorldScreen screen, CallbackInfo callback) {
        StartButtons.add(((GridLayoutTabAccessor) (Object) this).colonydynasty$layout(), screen);
    }
}
