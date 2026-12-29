package com.neighborsbear.colonydynasty.platform;

import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.entity.LivingEntity;
import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.Item;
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

    /** 특산품 파일의 아이템. 1.20.1에서는 nbt에 글로 적는다. */
    public static ItemStack read(RegistryAccess registries, JsonObject json, Item item) {
        ItemStack stack = new ItemStack(item);
        if (json.has("nbt")) {
            try {
                stack.setTag(TagParser.parseTag(json.get("nbt").getAsString()));
            } catch (CommandSyntaxException error) {
                throw new IllegalArgumentException(error.getMessage());
            }
        }
        return stack;
    }

    public static CompoundTag save(RegistryAccess registries, ItemStack stack) {
        return stack.save(new CompoundTag());
    }

    public static ItemStack load(RegistryAccess registries, CompoundTag tag) {
        return ItemStack.of(tag);
    }

    static void setId(ItemStack stack, String key, UUID id) {
        if (id == null) {
            stack.removeTagKey(key);
        } else {
            stack.getOrCreateTag().putUUID(key, id);
        }
    }

    /** 먹었을 때 차는 배. 먹을 수 없으면 0이다. */
    static int nutrition(ItemStack stack, LivingEntity eater) {
        FoodProperties food = stack.getFoodProperties(eater);
        return food == null ? 0 : food.getNutrition();
    }
}
