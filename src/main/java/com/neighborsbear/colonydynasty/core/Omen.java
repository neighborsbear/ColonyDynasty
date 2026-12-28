package com.neighborsbear.colonydynasty.core;

import java.util.Locale;
import java.util.UUID;

/** 지난 선택이 나중에 돌아오는 일. day가 되면 일어난다. */
public record Omen(Kind kind, long day, UUID player, UUID land, long seed) {
    public enum Kind {
        /** 불태운 마을의 아이가 원수로 찾아온다. */
        AVENGER,
        /** 살려 준 사람의 자손이 도우러 온다. */
        GRATEFUL,
        /** 무너진 나라의 사람이 받아 달라고 온다. */
        REFUGEE;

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
