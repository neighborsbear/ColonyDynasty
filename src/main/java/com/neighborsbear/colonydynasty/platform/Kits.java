package com.neighborsbear.colonydynasty.platform;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

/** 전투 물건의 설명 한 줄. 이름의 설명은 tip.colonydynasty.이름 에 있다. */
final class Kits {
    private static final Set<String> TIPPED = Set.of("rope", "net", "sleeping_draught", "numbing_arrow", "snare");

    private Kits() {
    }

    static void describe(ItemStack stack, List<Component> tooltip) {
        String name = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (TIPPED.contains(name)) {
            tooltip.add(Component.translatable("tip.colonydynasty." + name).withStyle(ChatFormatting.GRAY));
        }
    }
}
