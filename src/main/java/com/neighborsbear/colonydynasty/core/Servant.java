package com.neighborsbear.colonydynasty.core;

import java.util.Locale;

/** 플레이어가 급여를 주고 두는 고용인의 일. */
public enum Servant {
    NURSE(Aptitude.LEARNING, 0.5), MAID(Aptitude.FINESSE, 0.4), BUTLER(Aptitude.WIT, 0.8);

    /** 이만큼 급여를 못 받으면 그만둔다. */
    public static final int PATIENCE = 3;

    public final Aptitude aptitude;
    /** 하루 급여. 금괴로 센다. */
    private final double wage;

    Servant(Aptitude aptitude, double wage) {
        this.aptitude = aptitude;
        this.wage = wage;
    }

    /** 이 사람이 바라는 하루 급여. 나를 좋아하면 덜 받고, 욕심이 많으면 더 받는다. */
    public double wage(int opinion, Personality nature) {
        return Math.round(wage * (1.5 - opinion / 200.0) * (nature == Personality.GREEDY ? 1.5 : 1) * 20) / 20.0;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** 모르는 이름이면 null. */
    public static Servant byKey(String key) {
        for (Servant servant : values()) {
            if (servant.key().equals(key)) {
                return servant;
            }
        }
        return null;
    }
}
