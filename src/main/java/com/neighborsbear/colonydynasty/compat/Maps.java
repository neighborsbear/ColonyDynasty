package com.neighborsbear.colonydynasty.compat;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Boundless Atlas의 지도와 지도 조각을 읽는다. 없어도 되고 1.21.1에만 있는 모드라 이름으로 부른다. */
public final class Maps {
    private static final String PACKAGE = "bear.boundlessatlas.";
    /** 그 모드가 지도를 나누어 세는 한 칸(32x32청크)에서 이만큼은 그려야 그 땅을 그린 것으로 친다. */
    private static final int HALF = 32 * 32 / 2;

    private static boolean broken;

    private Maps() {
    }

    public static boolean loaded() {
        return !broken && ModList.get().isLoaded("boundless_atlas");
    }

    /** 가지고 있는 지도 가운데 자기가 그리는 데 함께한 것에 담긴 땅. 차원과 자리로 된 이름이다. */
    public static Set<String> drawn(ServerPlayer player) {
        Set<String> places = new HashSet<>();
        if (loaded()) {
            try {
                Inventory inventory = player.getInventory();
                for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                    ItemStack stack = inventory.getItem(slot);
                    if (!stack.isEmpty()) {
                        Object sheet = component(stack, "SHEET");
                        Object survey = sheet == null ? component(stack, "SURVEY") : call(sheet, "survey");
                        if (survey != null) {
                            read(player, (UUID) survey, sheet, places);
                        }
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                // 지도를 읽지 못해도 길드의 다른 일은 그대로 된다
                broken = true;
                ColonyDynasty.LOGGER.error("Could not read a map of Boundless Atlas", error);
            }
        }
        return places;
    }

    private static Object call(Object target, String method) throws ReflectiveOperationException {
        return target.getClass().getMethod(method).invoke(target);
    }

    private static Object component(ItemStack stack, String name) throws ReflectiveOperationException {
        Object type = ((Supplier<?>) Class.forName(PACKAGE + "BoundlessAtlas").getField(name).get(null)).get();
        Method get = ItemStack.class.getMethod("get", Class.forName("net.minecraft.core.component.DataComponentType"));
        return get.invoke(stack, type);
    }

    /** @param sheet 지도에서 잘라 낸 조각이면 그 조각. 조각에 담긴 땅만 센다. 지도 전체면 null */
    private static void read(ServerPlayer player, UUID id, Object sheet, Set<String> places) throws ReflectiveOperationException {
        Class<?> type = Class.forName(PACKAGE + "server.SurveyStore");
        Object store = type.getMethod("get", MinecraftServer.class).invoke(null, player.server);
        Object survey = type.getMethod("find", UUID.class).invoke(store, id);
        if (survey == null || !((Collection<?>) survey.getClass().getField("contributors").get(survey)).contains(player.getUUID())) {
            return;
        }
        for (Map.Entry<?, ?> dimension : ((Map<?, ?>) survey.getClass().getField("dims").get(survey)).entrySet()) {
            if (sheet != null && !dimension.getKey().equals(call(sheet, "dim"))) {
                continue;
            }
            Object dim = dimension.getValue();
            for (Map.Entry<?, ?> region : ((Map<?, ?>) dim.getClass().getField("regions").get(dim)).entrySet()) {
                if ((Integer) region.getValue() >= HALF && (sheet == null || covers(call(sheet, "rect"), (Long) region.getKey()))) {
                    places.add(dimension.getKey() + "/" + region.getKey());
                }
            }
        }
    }

    /** 조각이 이 땅의 반을 담고 있는지. */
    private static boolean covers(Object rect, long region) throws ReflectiveOperationException {
        return overlap(rect, "X", ChunkPos.getX(region)) * overlap(rect, "Z", ChunkPos.getZ(region)) >= HALF;
    }

    private static int overlap(Object rect, String axis, int region) throws ReflectiveOperationException {
        int from = Math.max((Integer) call(rect, "min" + axis), region * 32);
        int to = Math.min((Integer) call(rect, "max" + axis), region * 32 + 31);
        return Math.max(0, to - from + 1);
    }
}
