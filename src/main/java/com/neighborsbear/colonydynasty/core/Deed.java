package com.neighborsbear.colonydynasty.core;

import java.util.Locale;

/** 플레이어가 시민에게 할 수 있는 일. */
public enum Deed {
    CHAT, JOKE, STORY, PRAISE, GIFT, HUG, FLIRT, DATE, KISS, ENGAGE, PROPOSE, CHILD, CARRY, HOLD, ADOPT, FOLLOW, STAY, RELEASE, RAISE, PHOTO, HEIR, BECOME, BREAK_OFF, DIVORCE, TREE;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Deed byKey(String key) {
        for (Deed deed : values()) {
            if (deed.key().equals(key)) {
                return deed;
            }
        }
        return null;
    }
}
