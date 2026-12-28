package com.neighborsbear.colonydynasty.core;

import java.util.Locale;
import java.util.Random;
import java.util.UUID;

/** 주민으로 사는 플레이어가 하루에 하나 맡는 일. item은 GATHER일 때만, target은 MESSAGE일 때만 있다. */
public record Errand(Kind kind, String item, int count, UUID target, long day) {
    public enum Kind {
        /** 물건을 가져다준다. */
        GATHER,
        /** 마을 둘레의 괴물을 잡는다. */
        PATROL,
        /** 마을의 다른 사람에게 말을 전한다. */
        MESSAGE;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Kind byKey(String key) {
            for (Kind kind : values()) {
                if (kind.key().equals(key)) {
                    return kind;
                }
            }
            return null;
        }
    }

    /** 어디서든 구할 수 있는 것만 시킨다. */
    private static final String[][] GOODS = {
            {"wheat", "12"}, {"carrot", "12"}, {"potato", "12"}, {"bread", "6"}, {"oak_log", "16"}, {"cobblestone", "32"}, {"coal", "10"},
            {"white_wool", "6"}, {"leather", "4"}, {"egg", "6"}, {"iron_ingot", "4"}, {"torch", "16"}, {"clay_ball", "12"}, {"sugar_cane", "10"},
            {"cooked_beef", "5"}, {"arrow", "16"}, {"string", "6"}, {"apple", "4"}};

    /** 그날의 일. folk는 말을 전할 수 있는 사람들이고 비어 있어도 된다. */
    public static Errand of(long seed, long day, java.util.List<UUID> folk) {
        Random random = new Random(seed * 41 + day * 104729);
        double roll = random.nextDouble();
        if (roll < 0.25) {
            return new Errand(Kind.PATROL, "", 3 + random.nextInt(3), null, day);
        }
        if (roll < 0.5 && !folk.isEmpty()) {
            return new Errand(Kind.MESSAGE, "", 1, folk.get(random.nextInt(folk.size())), day);
        }
        String[] pick = GOODS[random.nextInt(GOODS.length)];
        return new Errand(Kind.GATHER, "minecraft:" + pick[0], Integer.parseInt(pick[1]), null, day);
    }
}
