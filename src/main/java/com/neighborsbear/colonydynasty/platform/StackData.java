package com.neighborsbear.colonydynasty.platform;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.UUID;

/** 아이템에 붙이는 데이터. 저장 방식이 마인크래프트 버전마다 다르다. */
final class StackData {
    private StackData() {
    }

    static UUID getId(ItemStack stack, String key) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.hasUUID(key) ? tag.getUUID(key) : null;
    }

    static void setId(ItemStack stack, String key, UUID id) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (id == null) {
                tag.remove(key);
            } else {
                tag.putUUID(key, id);
            }
        });
    }
}
