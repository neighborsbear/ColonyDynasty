package com.neighborsbear.colonydynasty.core;

import java.util.random.RandomGenerator;

/** 한 시민이 한 플레이어에게 품은 마음. */
public final class Bond {
    public static final int LIMIT = 100;
    public static final int HUG = 15;
    public static final int FLIRT = 20;
    /** 이만큼 친해지면 선물 취향을 알려 준다. */
    public static final int CONFIDE = 20;
    public static final int FOLLOW = 10;
    public static final int PROPOSE = 60;
    public static final int CHILD = 40;
    /** 하루에 이만큼 말을 걸면 지친다. */
    private static final int PATIENCE = 6;

    public int opinion;
    public long day = -1;
    public int talks;
    public boolean gifted;
    /** 왕이 이 혼인을 허락했는지. 왕가 사람과 결혼하려는 시민 플레이어에게만 쓴다. */
    public boolean blessed;

    public Bond(int opinion) {
        this.opinion = opinion;
    }

    public void change(int amount) {
        opinion = Math.max(-LIMIT, Math.min(LIMIT, opinion + amount));
    }

    /** 날이 바뀌면 다시 이야기할 수 있다. */
    public void today(long now) {
        if (now != day) {
            day = now;
            talks = 0;
            gifted = false;
        }
    }

    public boolean tired() {
        return talks >= PATIENCE;
    }

    /** 말을 걸었을 때 호감도의 변화. mood는 시민의 행복도(0~10)이고, 기분이 좋을수록 잘 받아 준다. */
    public int talk(Deed deed, Personality personality, double mood, RandomGenerator random) {
        int taste = personality.taste(deed);
        double chance = (deed == Deed.CHAT ? 0.8 : 0.6) + 0.25 * taste + opinion / 400.0 + (mood - 5) / 40 - 0.06 * talks;
        talks++;
        int change = random.nextDouble() < chance
                ? (deed == Deed.CHAT ? 3 : 5) + 2 * taste
                : deed == Deed.CHAT ? 0 : -3 + 2 * Math.min(0, taste);
        change(change);
        return change;
    }

    /** 선물은 하루에 한 번만 받는다. */
    public int gift(int value, int taste, Personality personality) {
        gifted = true;
        int change = value + taste + 3 * personality.taste(Deed.GIFT);
        change(change);
        return change;
    }
}
