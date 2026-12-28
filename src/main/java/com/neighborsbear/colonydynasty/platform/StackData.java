package com.neighborsbear.colonydynasty.platform;

import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** 아이템에 붙이는 데이터. 저장 방식이 마인크래프트 버전마다 다르다. */
public final class StackData {
    private StackData() {
    }

    static UUID getId(ItemStack stack, String key) {
        return stack.getTag() != null && stack.getTag().hasUUID(key) ? stack.getTag().getUUID(key) : null;
    }

    public static ListTag getList(ItemStack stack, String key) {
        return stack.getTag() == null ? new ListTag() : stack.getTag().getList(key, Tag.TAG_COMPOUND);
    }

    public static void setList(ItemStack stack, String key, ListTag list) {
        stack.getOrCreateTag().put(key, list);
    }

    static void setId(ItemStack stack, String key, UUID id) {
        if (id == null) {
            stack.removeTagKey(key);
        } else {
            stack.getOrCreateTag().putUUID(key, id);
        }
    }
}
