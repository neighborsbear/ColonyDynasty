package com.neighborsbear.colonydynasty.core;

import java.util.Locale;

/** 이웃에서 열흘 동안 벌어진 일. 저장하지 않고 시드와 날짜로 언제든 다시 만든다. */
public record Tale(Kind kind, long day, long seed) {
    public enum Kind {
        QUIET, HARVEST, FEAST, HERO, SCHOLAR, PLAGUE, FIRE, BANDITS, NEW_RULER;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
