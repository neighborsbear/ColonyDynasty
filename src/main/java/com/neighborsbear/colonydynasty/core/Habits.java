package com.neighborsbear.colonydynasty.core;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** 이 모드의 특성이 처음 정해지고, 이어지고, 사는 모습에 따라 달라지는 규칙. */
public final class Habits {
    /** 처음 보는 사람이 특성을 하나 가졌을 확률. */
    private static final double WILD = 0.4;
    /** 몸으로 타고나는 것이 이어질 확률: 부모 한 명, 두 명. */
    private static final double BORN_ONE = 0.25;
    private static final double BORN_BOTH = 0.6;
    /** 버릇이 핏줄로 이어질 확률. */
    private static final double HABIT_ONE = 0.1;
    private static final double HABIT_BOTH = 0.3;
    /** 부모에게 없던 것이 나타날 확률. */
    private static final double NEW = 0.06;
    /** 하루를 그렇게 살았을 때 버릇이 드는 정도. 다섯 날이면 몸에 밴다. */
    public static final double DAY = 0.2;

    private Habits() {
    }

    /** 부모를 모르는 사람의 특성. 같은 사람은 늘 같다. */
    static Set<Trait> wild(UUID id) {
        Random random = new Random(id.getLeastSignificantBits() ^ 0x5DEECE66DL);
        Set<Trait> traits = EnumSet.noneOf(Trait.class);
        if (random.nextDouble() < WILD) {
            traits.add(Trait.OWN.get(random.nextInt(Trait.OWN.size())));
        }
        return traits;
    }

    /** 부모에게서 이어받는 특성. 모르는 부모는 null이다. */
    static Set<Trait> inherit(Person a, Person b, Random random) {
        Set<Trait> traits = EnumSet.noneOf(Trait.class);
        for (Trait trait : Trait.OWN) {
            int parents = (a != null && a.has(trait) ? 1 : 0) + (b != null && b.has(trait) ? 1 : 0);
            if (random.nextDouble() < chance(trait, parents)) {
                give(traits, trait);
            }
        }
        if (random.nextDouble() < NEW) {
            give(traits, Trait.OWN.get(random.nextInt(Trait.OWN.size())));
        }
        return traits;
    }

    /** 이 특성을 가진 부모의 수에 따라 아이에게 이어질 확률. */
    public static double chance(Trait trait, int parents) {
        return parents == 0 ? 0 : trait.kind == Trait.Kind.BORN ? parents == 1 ? BORN_ONE : BORN_BOTH : parents == 1 ? HABIT_ONE : HABIT_BOTH;
    }

    private static void give(Set<Trait> traits, Trait trait) {
        if (trait.opposite() == null || !traits.contains(trait.opposite())) {
            traits.add(trait);
        }
    }

    /** 배우는 동안 특성을 물려받거나 버릇을 고칠 확률. together는 어린 시절 가운데 스승과 함께 보낸 몫이다. */
    public static double teach(int opinion, double together) {
        return Math.min(0.9, 0.3 + 0.3 * Math.max(0, Math.min(100, opinion)) / 100 + 0.3 * Math.max(0, Math.min(1, together)));
    }
}
