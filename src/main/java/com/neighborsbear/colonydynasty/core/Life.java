package com.neighborsbear.colonydynasty.core;

/** 수명과 노화. */
public final class Life {
    /** 게임 속 하루의 틱. */
    public static final long DAY = 24000;
    /** 수명의 이만큼을 살면 노년이다. */
    private static final double ELDER = 0.8;

    private Life() {
    }

    /** 이 사람의 수명(틱). 사람마다 평균 days의 위아래 spread(0.2면 ±20%) 안에서 다르고, 무력이 높으면 긴 쪽에 가깝다. days가 0이면 늙지 않는다. */
    public static long lifespan(Person person, int days, double spread) {
        if (days <= 0) {
            return Long.MAX_VALUE;
        }
        double luck = 2 * (Math.floorMod(person.id.hashCode(), 1000) / 999.0) - 1;
        double might = (person.genome.effective(Aptitude.MIGHT) - 50) / 200.0;
        return Math.round(days * DAY * (1 + spread * Math.max(-1, Math.min(1, luck + might))));
    }

    public static boolean elder(Person person, int days, double spread) {
        return days > 0 && person.age >= lifespan(person, days, spread) * ELDER;
    }

    /** 나이를 먹인다. 이번에 노년이 되었으면 true. */
    public static boolean grow(Person person, int days, double spread, long ticks) {
        boolean before = elder(person, days, spread);
        person.age += ticks;
        return !before && elder(person, days, spread);
    }

    public static boolean over(Person person, int days, double spread) {
        return person.age >= lifespan(person, days, spread);
    }
}
