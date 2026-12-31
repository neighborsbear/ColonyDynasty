package com.neighborsbear.colonydynasty.core;

import java.util.UUID;

/**
 * 제도의 숫자. 마인크래프트와 상관없이 계산한다. 나설 확률은 사람과 날로 정해져 같은 날에는 늘 같다.
 */
public final class Service {
    /** 징집된 병사의 피해 배수. */
    public static final double LEVY_DAMAGE = 0.7;
    /** 모병제에서 돈을 받지 못한 지원병의 체력과 피해 배수. */
    public static final double UNPAID = 0.85;
    /** 지원병 넷마다 드는 금. */
    private static final int PER_GOLD = 4;

    private Service() {
    }

    private static double clamp(double value, double low, double high) {
        return Math.max(low, Math.min(high, value));
    }

    /** 행복(0~10)에 따른 지원 확률(0.1~0.7). 행복이 7 이상이면 0.1 더한다. */
    public static double volunteerChance(double happiness) {
        double mood = clamp(happiness, 0, 10);
        return clamp(0.1 + 0.05 * mood + (mood >= 7 ? 0.1 : 0), 0, 1);
    }

    /** 사람과 날로 0~1의 값을 정한다. 같은 사람과 같은 날이면 늘 같다. */
    static double draw(UUID person, long day) {
        long x = person.getMostSignificantBits() ^ Long.rotateLeft(person.getLeastSignificantBits(), 21) ^ (day * 0x9E3779B97F4A7C15L);
        x = (x ^ (x >>> 30)) * 0xBF58476D1CE4E5B9L;
        x = (x ^ (x >>> 27)) * 0x94D049BB133111EBL;
        x ^= x >>> 31;
        return (x >>> 11) * 0x1.0p-53;
    }

    /** 오늘 이 사람이 스스로 나서는지. */
    public static boolean volunteers(UUID person, long day, double happiness) {
        return draw(person, day) < volunteerChance(happiness);
    }

    /** 지원병의 체력과 피해 배수(행복 0~10에 따라 0.85~1.15). 돈을 받지 못했으면 0.85다. */
    public static double volunteerScale(double happiness, boolean paid) {
        return paid ? 0.85 + 0.03 * clamp(happiness, 0, 10) : UNPAID;
    }

    /** 싸움에 나가는 병사의 체력 배수. 징집병은 그대로다. 지원병만 행복에 따라 달라진다. */
    public static double healthScale(Battle.Origin origin, double happiness, boolean paid) {
        return origin == Battle.Origin.VOLUNTEER ? volunteerScale(happiness, paid) : 1;
    }

    /** 싸움에 나가는 병사의 피해 배수. 징집병은 0.7배, 지원병은 체력과 같다. */
    public static double damageScale(Battle.Origin origin, double happiness, boolean paid) {
        return origin == Battle.Origin.LEVY ? LEVY_DAMAGE : healthScale(origin, happiness, paid);
    }

    /** 지원병 volunteers명에게 드는 금. 넷마다 1이고 올림이다. */
    public static int levyGold(int volunteers) {
        return (Math.max(0, volunteers) + PER_GOLD - 1) / PER_GOLD;
    }

    /** 금 gold로 돈을 받는 지원병 수. 넷마다 하나씩 받는다. */
    public static int paidVolunteers(int gold, int volunteers) {
        return Math.min(Math.max(0, volunteers), Math.max(0, gold) * PER_GOLD);
    }

    /** 하루 세금에 세기를 곱한다. 0원은 그대로 0원이다. */
    public static int tax(int due, Levy levy) {
        return (int) Math.round(due * levy.factor);
    }

    /** 징집과 총동원제로 떨어지는 행복. 징집된 사람은 -1(총동원제는 -1.5)이고, 총동원제 정착지의 나머지 어른은 -0.3이다. */
    public static double draftMood(boolean drafted, boolean whole, boolean settlement) {
        if (drafted) {
            return whole ? -1.5 : -1;
        }
        return settlement ? -0.3 : 0;
    }
}
