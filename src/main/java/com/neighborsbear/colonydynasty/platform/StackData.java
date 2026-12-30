package com.neighborsbear.colonydynasty.platform;

import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.entity.LivingEntity;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.UUID;

/** 아이템에 붙이는 데이터. 저장 방식이 마인크래프트 버전마다 다르다. */
public final class StackData {
    private StackData() {
    }

    static UUID getId(ItemStack stack, String key) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.hasUUID(key) ? tag.getUUID(key) : null;
    }

    public static ListTag getList(ItemStack stack, String key) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new ListTag() : data.copyTag().getList(key, Tag.TAG_COMPOUND);
    }

    public static void setList(ItemStack stack, String key, ListTag list) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(key, list));
    }

    /** 특산품 파일의 아이템. 1.21.1에서는 components에 적는다. */
    public static ItemStack read(RegistryAccess registries, JsonObject json, Item item) {
        ItemStack stack = new ItemStack(item);
        if (json.has("components")) {
            stack.applyComponents(DataComponentPatch.CODEC.parse(registries.createSerializationContext(JsonOps.INSTANCE), json.get("components")).getOrThrow(IllegalArgumentException::new));
        }
        return stack;
    }

    public static CompoundTag save(RegistryAccess registries, ItemStack stack) {
        return (CompoundTag) stack.save(registries);
    }

    public static ItemStack load(RegistryAccess registries, CompoundTag tag) {
        return ItemStack.parseOptional(registries, tag);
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

    /** 읽기만 하는 자료. 없으면 빈 것이다. */
    private static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    public static String getText(ItemStack stack, String key) {
        return data(stack).getString(key);
    }

    public static void setText(ItemStack stack, String key, String value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(key, value));
    }

    public static int getInt(ItemStack stack, String key) {
        return data(stack).getInt(key);
    }

    public static void setInt(ItemStack stack, String key, int value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(key, value));
    }

    public static long getLong(ItemStack stack, String key) {
        return data(stack).getLong(key);
    }

    public static void setLong(ItemStack stack, String key, long value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(key, value));
    }

    public static boolean getFlag(ItemStack stack, String key) {
        return data(stack).getBoolean(key);
    }

    public static void setFlag(ItemStack stack, String key, boolean value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(key, value));
    }

    public static CompoundTag getCompound(ItemStack stack, String key) {
        return data(stack).getCompound(key);
    }

    public static void setCompound(ItemStack stack, String key, CompoundTag value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(key, value));
    }

    /** 먹었을 때 차는 배. 먹을 수 없으면 0이다. */
    static int nutrition(ItemStack stack, LivingEntity eater) {
        FoodProperties food = stack.getFoodProperties(eater);
        return food == null ? 0 : food.nutrition();
    }
}
