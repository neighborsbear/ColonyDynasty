package com.neighborsbear.colonydynasty.mixin;

import com.minecolonies.api.colony.CitizenNameFile;
import com.minecolonies.core.colony.Colony;
import com.neighborsbear.colonydynasty.core.Names;
import com.neighborsbear.colonydynasty.world.KoreanNames;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 한국어를 켜면 마인콜로니 정착지가 쓰는 이름 목록을 한글로 바꾼 것으로 돌려준다. 원래 목록은 그대로 남는다. */
@Mixin(value = Colony.class, remap = false)
public abstract class CitizenNamesMixin {
    @Inject(method = "getCitizenNameFile", at = @At("RETURN"), cancellable = true, require = 0)
    private void colonydynasty$korean(CallbackInfoReturnable<CitizenNameFile> cir) {
        CitizenNameFile file = cir.getReturnValue();
        if (Names.korean() && file != null) {
            cir.setReturnValue(KoreanNames.file(file));
        }
    }
}
