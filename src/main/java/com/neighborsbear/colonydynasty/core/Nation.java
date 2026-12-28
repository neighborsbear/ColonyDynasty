package com.neighborsbear.colonydynasty.core;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** 플레이어가 정착지 여럿을 모아 세운 국가. 직접 지은 곳과 빼앗은 곳을 가리지 않는다. */
public final class Nation {
    /** 다스리는 곳의 수로 정해지는 이름. */
    public enum Title {
        NATION(0, 0.05), GREAT(6, 0.10), EMPIRE(10, 0.15);

        public final int holdings;
        /** 정착지 시민의 경험치 보너스. */
        public final double learning;

        Title(int holdings, double learning) {
            this.holdings = holdings;
            this.learning = learning;
        }

        public static Title of(int holdings) {
            Title result = NATION;
            for (Title title : values()) {
                if (holdings >= title.holdings) {
                    result = title;
                }
            }
            return result;
        }

        public Title next() {
            return ordinal() + 1 < values().length ? values()[ordinal() + 1] : null;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public final UUID owner;
    public final long founded;
    public String name;
    /** 다른 플레이어가 지은 정착지 가운데 이 국가를 따르는 곳의 이름표. */
    public final Set<String> vassals = new HashSet<>();

    public Nation(UUID owner, String name, long founded) {
        this.owner = owner;
        this.name = name;
        this.founded = founded;
    }
}
