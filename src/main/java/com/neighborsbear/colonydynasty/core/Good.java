package com.neighborsbear.colonydynasty.core;

import java.util.Locale;

/** 나라마다 나는 특산품. 나는 곳에서는 싸고, 모자란 곳과 먼 곳에서는 비싸다. */
public enum Good {
    SILK, SPICE, TEA, PORCELAIN, GLASSWARE, FUR, PEARL, WINE;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Good byKey(String key) {
        for (Good good : values()) {
            if (good.key().equals(key)) {
                return good;
            }
        }
        return null;
    }
}
