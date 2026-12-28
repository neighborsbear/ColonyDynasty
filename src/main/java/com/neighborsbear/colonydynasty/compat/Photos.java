package com.neighborsbear.colonydynasty.compat;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Caught on Camera의 사진 기록을 읽는다. 없어도 되고 1.21.1에만 있는 모드라 이름으로 부른다. */
public final class Photos {
    private static boolean broken;

    /**
     * 사진 한 장에 남은 것.
     *
     * @param photographer 찍은 사람
     * @param creatures    찍힌 생물의 종류
     * @param places       찍힌 정착지, 무역소, 구조물
     * @param people       이름이 있는 생물
     */
    public record Photo(UUID photographer, List<String> creatures, List<String> places, List<Named> people) {
    }

    public record Named(String type, String name) {
    }

    private Photos() {
    }

    public static boolean loaded() {
        return !broken && ModList.get().isLoaded("caughtoncamera");
    }

    /** 사진이 찍힌 사건의 종류. 그 모드가 없으면 null. */
    @SuppressWarnings("unchecked")
    public static Class<PlayerEvent> taken() {
        if (!loaded()) {
            return null;
        }
        try {
            return (Class<PlayerEvent>) (Class<?>) Class.forName("com.neighborsbear.caughtoncamera.api.PhotoTakenEvent");
        } catch (ReflectiveOperationException | LinkageError error) {
            ColonyDynasty.LOGGER.error("Could not listen to Caught on Camera", error);
            return null;
        }
    }

    /** 그 사건에서 막 찍힌 사진. 여기에 적은 것은 플레이어가 받는 사진에 남는다. */
    public static ItemStack photo(PlayerEvent taken) {
        try {
            return (ItemStack) get(taken, "getPhoto");
        } catch (ReflectiveOperationException | RuntimeException error) {
            broken = true;
            ColonyDynasty.LOGGER.error("Could not read a photo of Caught on Camera", error);
            return ItemStack.EMPTY;
        }
    }

    /** 기록이 있는 사진이 아니면 null. */
    public static Photo read(ItemStack stack) {
        if (stack.isEmpty() || !loaded()) {
            return null;
        }
        try {
            Object record = ((Optional<?>) Class.forName("com.neighborsbear.caughtoncamera.api.PhotoRecords").getMethod("get", ItemStack.class).invoke(null, stack)).orElse(null);
            if (record == null) {
                return null;
            }
            List<String> creatures = new ArrayList<>();
            List<Named> people = new ArrayList<>();
            for (Object subject : (Collection<?>) get(record, "subjects")) {
                String type = get(subject, "type").toString();
                creatures.add(type);
                ((Optional<?>) get(subject, "name")).ifPresent(name -> people.add(new Named(type, name.toString())));
            }
            List<String> places = new ArrayList<>();
            for (Object place : (Collection<?>) get(record, "places")) {
                places.add(get(place, "kind") + ":" + get(place, "id"));
            }
            return new Photo((UUID) get(record, "photographer"), creatures, places, people);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            // 사진을 읽지 못해도 길드의 다른 일은 그대로 된다
            broken = true;
            ColonyDynasty.LOGGER.error("Could not read a photo of Caught on Camera", error);
            return null;
        }
    }

    private static Object get(Object from, String name) throws ReflectiveOperationException {
        Method method = from.getClass().getMethod(name);
        return method.invoke(from);
    }
}
