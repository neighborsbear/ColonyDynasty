package com.neighborsbear.colonydynasty.core;

/**
 * 사귐, 약혼, 혼인의 규칙. 마인크래프트와 무관하다.
 *
 * <ul>
 * <li>사귐: 나이, 성별과 상관없이 누구와도 할 수 있다. 헤어져도 기록이 남지 않는다.</li>
 * <li>약혼: 둘 중 한쪽이라도 아이일 때만 한다. 둘 다 어른이 되면 혼인으로 바뀐다. 파혼도 기록이 남지 않는다.</li>
 * <li>혼인: 둘 다 어른이어야 한다. 끊을 때는 이혼이 되어 기록이 남는다.</li>
 * </ul>
 */
public final class Courtship {
    private Courtship() {
    }

    /** 두 사람 사이의 지금 상태. 혼인 > 약혼 > 사귐 순으로 우선한다. */
    public enum Stage {
        NONE, DATING, ENGAGED, MARRIED
    }

    public static Stage stage(Person a, Person b) {
        if (a == null || b == null || a == b) {
            return Stage.NONE;
        }
        if (married(a, b)) {
            return Stage.MARRIED;
        }
        if (engaged(a, b)) {
            return Stage.ENGAGED;
        }
        return dating(a, b) ? Stage.DATING : Stage.NONE;
    }

    public static boolean married(Person a, Person b) {
        return b.id.equals(a.partner) || a.spouses.contains(b.id);
    }

    public static boolean engaged(Person a, Person b) {
        return b.id.equals(a.betrothed) && a.id.equals(b.betrothed);
    }

    public static boolean dating(Person a, Person b) {
        return a.dating.contains(b.id) && b.dating.contains(a.id);
    }

    /** a가 다른 사람과 약혼했거나 혼인하려 하지 않아도 되는지. b와 맺어도 깨지는 약속이 없다. */
    private static boolean free(Person a, Person b) {
        return a.betrothed == null || b.id.equals(a.betrothed);
    }

    /** 둘 중 하나라도 아이인지. 약혼은 이때만 한다. */
    public static boolean minors(Person a, Person b) {
        return !a.adult || !b.adult;
    }

    /** 사귈 수 있는지. 나이와 성별은 보지 않는다. 직계는 안 되고, 이미 혼인했으면 안 된다. */
    public static boolean canDate(Person a, Person b, boolean direct) {
        return a != b && a.alive && b.alive && !direct && !married(a, b);
    }

    /** 약혼할 수 있는지. 한쪽은 아이여야 하고, 서로 다른 사람과 약속이 없어야 한다. 사귀는 중인지는 행동에서 본다(부모가 정하면 사귀지 않아도 된다). */
    public static boolean canEngage(Person a, Person b, boolean direct) {
        return canDate(a, b, direct) && minors(a, b) && free(a, b) && free(b, a) && !engaged(a, b);
    }

    /** 혼인할 수 있는지. 둘 다 어른이어야 하고, 서로 다른 사람과 약속이 없어야 한다. */
    public static boolean canMarry(Person a, Person b, boolean direct) {
        return canDate(a, b, direct) && a.adult && b.adult && free(a, b) && free(b, a);
    }
}
