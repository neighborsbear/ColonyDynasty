package com.neighborsbear.colonydynasty.core;

import java.util.Locale;

/** 왕조의 작위. */
public enum Rank {
    BARONY(0, 0.0, 0),
    COUNTY(150, 0.05, 1),
    DUCHY(500, 0.10, 2),
    KINGDOM(1500, 0.15, 3),
    EMPIRE(4000, 0.25, 5);

    public final int prestige;
    public final double learning;
    public final int birthLevels;

    Rank(int prestige, double learning, int birthLevels) {
        this.prestige = prestige;
        this.learning = learning;
        this.birthLevels = birthLevels;
    }

    public static Rank of(int prestige) {
        Rank result = BARONY;
        for (Rank rank : values()) {
            if (prestige >= rank.prestige) {
                result = rank;
            }
        }
        return result;
    }

    /** 다음 작위. 마지막 작위면 null. */
    public Rank next() {
        return ordinal() + 1 < values().length ? values()[ordinal() + 1] : null;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
