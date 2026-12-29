package com.neighborsbear.colonydynasty.core;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 플레이어 한 명의 모험가 기록. 모험가는 어디에 살든 이름을 올릴 수 있고, 한 번 올린 이름은 온 세계의 길드에서 통한다.
 * 밖에서 한 일은 길드에 알려야 명성이 된다. 명성은 줄지 않고, 가문의 위신과는 따로 센다.
 */
public final class Adventurer {
    /** 끝낸 부탁 하나의 명성. */
    public static final int DEED = 8;

    /** 이름이 얼마나 알려졌는지. */
    public enum Renown {
        NEW(0), KNOWN(40), TRUSTED(120), FAMED(280), LEGEND(600);

        public final int fame;

        Renown(int fame) {
            this.fame = fame;
        }

        public static Renown of(int fame) {
            Renown result = NEW;
            for (Renown renown : values()) {
                if (fame >= renown.fame) {
                    result = renown;
                }
            }
            return result;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** 처음 한 번만 세는 것. */
    public enum Sight {
        LAND(6), BIOME(4), CREATURE(2), PLACE(3),
        /** 지도에 그려 온 512칸 넓이의 땅. */
        MAP(2);

        public final int fame;

        Sight(int fame) {
            this.fame = fame;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** 길드에 이름을 올린 날. 올리지 않았으면 -1. */
    public long since = -1;
    public int fame;
    /** 끝냈지만 아직 알리지 않은 부탁의 수. */
    public int deeds;
    /** 지금까지 본 것. 알린 것도 들어 있다. */
    public final Set<String> seen = new LinkedHashSet<>();
    /** 보았지만 아직 알리지 않은 것. */
    public final Set<String> untold = new LinkedHashSet<>();

    public Renown renown() {
        return Renown.of(fame);
    }

    public boolean knows(Sight sight, String name) {
        return seen.contains(sight.key() + "/" + name);
    }

    /** 무언가를 보았다. 처음이면 true. */
    public boolean see(Sight sight, String name) {
        String key = sight.key() + "/" + name;
        return seen.add(key) && untold.add(key);
    }

    /** 아직 알리지 않은 것의 수. */
    public int untold(Sight sight) {
        return (int) untold.stream().filter(key -> key.startsWith(sight.key() + "/")).count();
    }

    /** 길드에 모두 이야기한다. 오른 명성을 돌려준다. */
    public int tell() {
        int gained = deeds * DEED;
        for (Sight sight : Sight.values()) {
            gained += untold(sight) * sight.fame;
        }
        deeds = 0;
        untold.clear();
        fame += gained;
        return gained;
    }
}
