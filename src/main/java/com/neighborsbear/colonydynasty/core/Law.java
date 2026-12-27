package com.neighborsbear.colonydynasty.core;

import java.util.Locale;

/** 계승법. */
public enum Law {
    ELDEST,
    YOUNGEST,
    MERIT;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Law byKey(String key) {
        for (Law law : values()) {
            if (law.key().equals(key)) {
                return law;
            }
        }
        return ELDEST;
    }
}
