package com.neighborsbear.colonydynasty.core;

import java.util.Locale;

/** 세금의 세기. 이웃 영지에서 거두는 하루 세금에 곱하고, 영지의 충성도와 정착지 시민의 행복을 바꾼다. */
public enum Levy {
    /** 가벼운 세금: 0.6배. 충성도는 이틀에 한 번 오르고, 행복은 0.3 오른다. 연구 "세금 장부"가 필요하다. */
    LOW(0.6, 0.3),
    /** 보통 세금: 1배. 바뀌는 것이 없다. */
    NORMAL(1.0, 0),
    /** 무거운 세금: 1.5배. 충성도는 하루에 1 떨어지고, 행복은 0.5 떨어진다. 연구 "세금 장부"가 필요하다. */
    HIGH(1.5, -0.5);

    /** 하루 세금에 곱하는 값. */
    public final double factor;
    /** 정착지 시민의 행복에 더하는 값. */
    public final double mood;

    Levy(double factor, double mood) {
        this.factor = factor;
        this.mood = mood;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Levy byKey(String key) {
        for (Levy levy : values()) {
            if (levy.key().equals(key)) {
                return levy;
            }
        }
        return NORMAL;
    }

    /** 그날 영지의 충성도가 바뀌는 값. 가벼운 세금은 0.5를 셈하려고 짝수 날에만 1 오른다. 무거운 세금은 날마다 1 떨어진다. */
    public int loyalty(long day) {
        return switch (this) {
            case LOW -> Math.floorMod(day, 2) == 0 ? 1 : 0;
            case NORMAL -> 0;
            case HIGH -> -1;
        };
    }
}
