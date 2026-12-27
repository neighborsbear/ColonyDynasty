package com.neighborsbear.colonydynasty.core;

import java.util.Locale;
import java.util.UUID;

/** 시민 플레이어가 왕에게 올린 청원. player는 계정의 id이고, subject는 혼인하려는 시민의 사람 id다(혼인이 아니면 null). */
public record Petition(UUID player, Kind kind, UUID subject) {
    public enum Kind {
        /** 정착지의 시민이 되게 해 달라. */
        SETTLE,
        /** 하사금을 달라. */
        GOLD,
        /** 대신으로 삼아 달라. */
        OFFICE,
        /** 왕가 사람과의 혼인을 허락해 달라. */
        MARRIAGE;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Kind byKey(String key) {
            for (Kind kind : values()) {
                if (kind.key().equals(key)) {
                    return kind;
                }
            }
            return null;
        }
    }
}
