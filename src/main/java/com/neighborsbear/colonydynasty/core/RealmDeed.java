package com.neighborsbear.colonydynasty.core;

import java.util.Locale;

/** 왕과 시민 플레이어가 서로에게 할 수 있는 일. */
public enum RealmDeed {
    // 자기 자신에게
    SETTLE, GOLD, OFFICE, WITHDRAW, FOUND, REBEL, YIELD, LEAVE,
    // 왕이 다른 플레이어에게
    ACCEPT, REFUSE, APPOINT, DISMISS, SUCCESSOR, UNNAME, ABDICATE, BANISH,
    // 왕과 시민 누구나 다른 플레이어에게
    ASSASSINATE;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** 자기 자신을 두고 하는 일인지. 아니면 왕이 다른 사람에게 하는 일이다. */
    public boolean personal() {
        return ordinal() <= LEAVE.ordinal();
    }

    /** 되돌리기 어려워 한 번 더 묻는 일인지. */
    public boolean grave() {
        return this == REBEL || this == LEAVE || this == YIELD || this == ABDICATE || this == BANISH || this == ASSASSINATE;
    }

    public static RealmDeed byKey(String key) {
        for (RealmDeed deed : values()) {
            if (deed.key().equals(key)) {
                return deed;
            }
        }
        return null;
    }
}
