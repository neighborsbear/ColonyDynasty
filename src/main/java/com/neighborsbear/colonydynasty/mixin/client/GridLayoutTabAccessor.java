package com.neighborsbear.colonydynasty.mixin.client;

import net.minecraft.client.gui.components.tabs.GridLayoutTab;
import net.minecraft.client.gui.layouts.GridLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 탭의 배치판. 하위 클래스에서 가리키면 매핑이 안 맞으니 선언한 클래스에서 연다. */
@Mixin(GridLayoutTab.class)
public interface GridLayoutTabAccessor {
    @Accessor("layout")
    GridLayout colonydynasty$layout();
}
