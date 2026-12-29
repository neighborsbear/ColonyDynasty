package com.neighborsbear.colonydynasty.core;

import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/** 시민이 빌려 쓰는 MCA의 대사. 글은 MCA의 언어 파일에 있고 여기에는 그 이름만 있다. 다른 이름이 들어가는 대사와 분위기에 안 맞는 대사는 뺐다. */
public final class Lines {
    /** 말하는 사람이 듣는 플레이어의 누구인지. */
    public enum Speaker {
        CITIZEN, CHILD, OWN_CHILD, SPOUSE,
        /** 플레이어의 부모와, 다 자란 플레이어의 자식. MCA에 없어 모두 우리 대사다. */
        PARENT, GROWN_CHILD;

        /** 우리 대사의 이름에 붙는 앞머리. */
        public String prefix(String key) {
            return this == PARENT ? "parent_" + key : this == GROWN_CHILD && key.startsWith("hug") ? "grown_" + key : key;
        }
    }

    private record Set(String name, int... numbers) {
    }

    /** 시민의 말과 섞을 대사의 수. */
    private static final int OURS = 3;

    private static final Map<String, List<Set>> CITIZEN = Map.ofEntries(
            Map.entry("chat.good", List.of(new Set("dialogue.chat.success", 4, 8, 13, 14, 16, 17, 18, 19, 20))),
            Map.entry("chat.bad", List.of(new Set("dialogue.chat.fail", 1, 9, 10, 16, 17, 20))),
            Map.entry("joke.good", List.of(new Set("dialogue.joke.creative.success", 1, 2, 3, 6, 8), new Set("dialogue.joke.animal.success", 3, 4))),
            Map.entry("joke.bad", List.of(new Set("dialogue.joke.creative.failed", 2, 4, 6, 7))),
            Map.entry("story.good", List.of(new Set("dialogue.story.exploring.success", 1, 2, 3))),
            Map.entry("story.bad", List.of(new Set("dialogue.story.exploring.fail", 1, 3))),
            Map.entry("hug.good", List.of(new Set("dialogue.hug.success", 2, 3, 4, 5, 6))),
            Map.entry("hug.bad", List.of(new Set("dialogue.hug.fail", 2, 3, 7))),
            Map.entry("flirt.good", List.of(new Set("dialogue.flirt.success", 1, 2, 3, 5, 6, 7))),
            Map.entry("flirt.bad", List.of(new Set("dialogue.flirt.fail", 1, 3))),
            Map.entry("gift.good", List.of(new Set("gift.good", 1, 2, 3, 4, 5), new Set("gift.better", 4, 5), new Set("gift.best", 3, 4, 5))),
            Map.entry("gift.bad", List.of(new Set("gift.fail", 1, 6))));

    private static final Map<String, List<Set>> SPOUSE = Map.ofEntries(
            Map.entry("chat.good", List.of(new Set("spouse.dialogue.chat.success", 1, 2, 3, 4, 5, 7, 8, 9, 11, 12, 13))),
            Map.entry("chat.bad", List.of(new Set("spouse.dialogue.chat.fail", 2, 4, 6, 10, 12))),
            Map.entry("joke.good", List.of(new Set("spouse.dialogue.joke.creative.success", 1, 3, 4, 5))),
            Map.entry("joke.bad", List.of(new Set("spouse.dialogue.joke.creative.fail", 1, 2, 3))),
            Map.entry("hug.good", List.of(new Set("spouse.dialogue.hug.success", 1, 2, 5))),
            Map.entry("hug.bad", List.of(new Set("spouse.dialogue.hug.fail", 2, 4))),
            Map.entry("kiss.good", List.of(new Set("spouse.dialogue.kiss.success", 1, 2, 3, 4, 5, 7))),
            Map.entry("kiss.bad", List.of(new Set("spouse.dialogue.kiss.fail", 1, 2, 4))),
            Map.entry("flirt.good", List.of(new Set("spouse.dialogue.flirt.success", 2, 3, 5))),
            Map.entry("flirt.bad", List.of(new Set("spouse.dialogue.flirt.fail", 1, 2, 5))),
            Map.entry("gift.good", List.of(new Set("spouse.gift.good", 2, 3, 4, 5), new Set("spouse.gift.better", 1, 2, 3, 4), new Set("spouse.gift.best", 2, 4))),
            Map.entry("gift.bad", List.of(new Set("spouse.gift.fail", 1, 4))));

    private static final Map<String, List<Set>> CHILD = Map.of(
            "chat.good", List.of(new Set("child.dialogue.chat.success", 1, 2, 4, 5, 6)),
            "chat.bad", List.of(new Set("child.dialogue.chat.fail", 2, 5, 6)),
            "joke.good", List.of(new Set("child.dialogue.joke.creative.success", 1, 2, 3, 4, 5)),
            "joke.bad", List.of(new Set("child.dialogue.joke.creative.fail", 1, 2, 3, 5, 6)),
            "hug.good", List.of(new Set("childp.dialogue.hug.success", 3, 4)),
            "hug.bad", List.of(new Set("childp.dialogue.hug.fail", 1, 2)),
            "gift.good", List.of(new Set("child.gift.good", 1, 2, 3), new Set("child.gift.better", 1), new Set("child.gift.best", 3)),
            "gift.bad", List.of(new Set("child.gift.fail", 1, 2, 4)));

    private static final Map<String, List<Set>> OWN_CHILD = Map.of(
            "chat.good", List.of(new Set("childp.dialogue.chat.success", 1, 2, 3, 4, 5, 6, 7, 8, 9)),
            "chat.bad", List.of(new Set("childp.dialogue.chat.fail", 9, 10)),
            "joke.good", List.of(new Set("childp.dialogue.joke.creative.success", 1, 2, 3)),
            "joke.bad", List.of(new Set("childp.dialogue.joke.creative.fail", 2, 3, 5)),
            "hug.good", List.of(new Set("childp.dialogue.hug.success", 1, 2, 3, 4)),
            "hug.bad", List.of(new Set("childp.dialogue.hug.fail", 1, 2, 4)),
            "gift.good", List.of(new Set("childp.gift.good", 1, 3, 4), new Set("childp.gift.better", 1, 2, 3, 5), new Set("childp.gift.best", 3, 4)),
            "gift.bad", List.of(new Set("childp.gift.fail", 2, 4)));

    private Lines() {
    }

    private static List<Set> of(Speaker speaker, String key) {
        return (switch (speaker) {
            case CITIZEN -> CITIZEN;
            case CHILD -> CHILD;
            case OWN_CHILD -> OWN_CHILD;
            case SPOUSE -> SPOUSE;
            case PARENT, GROWN_CHILD -> Map.<String, List<Set>>of();
        }).getOrDefault(key, List.of());
    }

    /** 이 상황에 쓸 수 있는 모든 대사의 이름. */
    public static List<String> all(Speaker speaker, String key) {
        return of(speaker, key).stream().flatMap(set -> java.util.Arrays.stream(set.numbers).mapToObj(n -> set.name + "/" + n)).toList();
    }

    /** 대사 하나의 이름. 우리 대사를 쓸 차례면 null. */
    public static String pick(Speaker speaker, String key, RandomGenerator random) {
        List<String> all = all(speaker, key);
        // 배우자와 아이에게는 우리 대사가 어울리지 않는다
        int ours = speaker == Speaker.CITIZEN || all.isEmpty() ? OURS : 0;
        int roll = random.nextInt(all.size() + ours);
        return roll < all.size() ? all.get(roll) : null;
    }
}
