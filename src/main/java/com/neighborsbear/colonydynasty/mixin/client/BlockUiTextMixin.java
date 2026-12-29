package com.neighborsbear.colonydynasty.mixin.client;

import com.ldtteam.blockui.controls.AbstractTextElement;
import com.neighborsbear.colonydynasty.client.Literals;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** 마인콜로니의 글자 요소가 그릴 글을 번역 표로 바꾼다. 대상이 없으면 아무 일도 없다. */
@Mixin(value = AbstractTextElement.class, remap = true)
public abstract class BlockUiTextMixin {
    @ModifyArg(method = "innerDrawSelf", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;drawInBatch(Lnet/minecraft/util/FormattedCharSequence;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;II)I"),
            index = 0)
    private FormattedCharSequence colonydynasty$translate(FormattedCharSequence line) {
        return Literals.draw(line);
    }
}
