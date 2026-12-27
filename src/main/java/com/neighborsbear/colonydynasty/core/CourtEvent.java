package com.neighborsbear.colonydynasty.core;

import java.util.List;
import java.util.Locale;

/** 궁정 사건의 종류와 고를 수 있는 답. 마지막 답은 아무것도 하지 않는 것이고, 제때 답하지 않으면 그것이 된다. */
public enum CourtEvent {
    /** 첫째 사람이 병들었다. */
    ILLNESS(1,
            new Choice("physician", 8, 0.9, Act.NONE, new Effect(0, 15, 0, 0, 0, 0), new Effect(0, 5, 0, 0, -1, 10)),
            new Choice("rest", 0, 0.6, Act.NONE, new Effect(0, 8, 0, 0, 0, 0), new Effect(0, 0, 0, 0, -2, 20)),
            new Choice("ignore", 0, 0.35, Act.NONE, new Effect(0, -5, 0, 0, 0, 0), new Effect(0, -15, 0, 0, -2, 20))),
    /** 첫째 사람이 재능을 펼치게 도와 달라고 한다. */
    PATRONAGE(1,
            new Choice("fund", 6, 1, Act.NONE, new Effect(5, 20, 0, 0, 3, 0), Effect.NONE),
            new Choice("encourage", 0, 0.5, Act.NONE, new Effect(0, 6, 0, 0, 1, 0), new Effect(0, -4, 0, 0, 0, 0)),
            new Choice("refuse", 0, 1, Act.NONE, new Effect(0, -12, 0, 0, 0, 0), Effect.NONE)),
    /** 첫째 사람이 후계자인 둘째 사람의 자리를 탐낸다. */
    INHERITANCE(2,
            new Choice("heir", 0, 1, Act.NONE, new Effect(10, -25, 15, 0, 0, 0), Effect.NONE),
            new Choice("claimant", 0, 1, Act.NAME_HEIR, new Effect(-15, 25, -25, 0, 0, 0), Effect.NONE),
            new Choice("settle", 10, 0.75, Act.NONE, new Effect(5, 5, 5, 0, 0, 0), new Effect(-5, -10, 0, 0, 0, 0)),
            new Choice("ignore", 0, 1, Act.NONE, new Effect(-10, -5, -5, 0, 0, 0), Effect.NONE)),
    /** 첫째 사람이 배우자인 둘째 사람을 두고 셋째 사람을 만난다. */
    AFFAIR(3,
            new Choice("judge", 0, 1, Act.NONE, new Effect(5, -30, 15, -20, 0, 0), Effect.NONE),
            new Choice("hush", 8, 0.7, Act.NONE, new Effect(0, 10, 0, 0, 0, 0), new Effect(-25, 0, -25, 0, 0, 0)),
            new Choice("part", 0, 1, Act.REMARRY, new Effect(-10, 25, -25, 20, 0, 0), Effect.NONE),
            new Choice("ignore", 0, 0.5, Act.NONE, Effect.NONE, new Effect(-15, 0, -15, 0, 0, 0)));

    /** 수치로 나타낼 수 없는 결과. */
    public enum Act {
        NONE,
        /** 첫째 사람을 후계자로 지명한다. */
        NAME_HEIR,
        /** 첫째와 둘째가 헤어지고, 첫째와 셋째가 혼인한다. */
        REMARRY
    }

    /**
     * 답의 결과.
     *
     * @param prestige 위신
     * @param first    첫째, second 둘째, third 셋째 사람이 답한 플레이어에게 품은 호감도의 변화
     * @param levels   첫째 사람의 능력 레벨. 양수면 가장 뛰어난 재능, 음수면 무력에 속한 능력에 더한다
     * @param days     첫째 사람이 더 늙는 날수
     */
    public record Effect(int prestige, int first, int second, int third, int levels, int days) {
        public static final Effect NONE = new Effect(0, 0, 0, 0, 0, 0);

        /** 사람 순서대로의 호감도 변화. */
        public int opinion(int index) {
            return index == 0 ? first : index == 1 ? second : third;
        }
    }

    /** 답 하나. gold는 드는 금괴, chance는 good이 될 확률이다. */
    public record Choice(String key, int gold, double chance, Act act, Effect good, Effect bad) {
        public Effect effect(boolean success) {
            return success ? good : bad;
        }
    }

    /** 얽힌 사람의 수. */
    public final int people;
    public final List<Choice> choices;

    CourtEvent(int people, Choice... choices) {
        this.people = people;
        this.choices = List.of(choices);
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** 모르는 이름이면 null. */
    public static CourtEvent byKey(String key) {
        for (CourtEvent event : values()) {
            if (event.key().equals(key)) {
                return event;
            }
        }
        return null;
    }
}
