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
            new Choice("ignore", 0, 0.5, Act.NONE, Effect.NONE, new Effect(-15, 0, -15, 0, 0, 0))),
    /** 첫째 사람이 불만을 품은 시민을 모아 요구를 내민다. */
    FACTION(1,
            new Choice("concede", 12, 0.85, Act.CALM, new Effect(0, 25, 0, 0, 0, 0), new Effect(-5, 10, 0, 0, 0, 0)),
            new Choice("office", 0, 1, Act.SEAT, new Effect(0, 35, 0, 0, 0, 0), Effect.NONE),
            new Choice("punish", 0, 0.6, Act.OUST, new Effect(5, -40, 0, 0, 0, 0), new Effect(-15, -50, 0, 0, 0, 0)),
            new Choice("ignore", 0, 0.3, Act.NONE, new Effect(0, -5, 0, 0, 0, 0), new Effect(-20, -10, 0, 0, 0, 0))),
    /** 고향을 잃은 첫째 사람이 받아 달라고 한다. 아직 시민이 아니다. */
    REFUGEE(1, true,
            new Choice("welcome", 0, 1, Act.RECRUIT, new Effect(5, 25, 0, 0, 0, 0), Effect.NONE),
            new Choice("supplies", 5, 1, Act.NONE, new Effect(8, 10, 0, 0, 0, 0), Effect.NONE),
            new Choice("refuse", 0, 1, Act.NONE, new Effect(-5, -20, 0, 0, 0, 0), Effect.NONE)),
    /** 잊힌 방계의 자손인 첫째 사람이 가문의 권리를 주장한다. 아직 시민이 아니다. */
    CLAIMANT(1, true,
            new Choice("embrace", 0, 1, Act.RECRUIT, new Effect(10, 30, 0, 0, 0, 0), Effect.NONE),
            new Choice("buy", 10, 0.8, Act.NONE, new Effect(5, 5, 0, 0, 0, 0), new Effect(-10, -10, 0, 0, 0, 0)),
            new Choice("deny", 0, 0.5, Act.NONE, new Effect(0, -30, 0, 0, 0, 0), new Effect(-20, -40, 0, 0, 0, 0)));

    /** 수치로 나타낼 수 없는 결과. */
    public enum Act {
        NONE,
        /** 첫째 사람을 후계자로 지명한다. */
        NAME_HEIR,
        /** 첫째와 둘째가 헤어지고, 첫째와 셋째가 혼인한다. */
        REMARRY,
        /** 시민들의 마음이 조금 풀린다. */
        CALM,
        /** 첫째 사람에게 조정의 자리를 준다. */
        SEAT,
        /** 첫째 사람이 자리를 잃고, 시민들이 왕을 두려워한다. */
        OUST,
        /** 첫째 사람이 시민이 된다. */
        RECRUIT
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
    /** 첫째 사람이 시민이 아니라 밖에서 온 사람인지. */
    public final boolean guest;
    public final List<Choice> choices;

    CourtEvent(int people, Choice... choices) {
        this(people, false, choices);
    }

    CourtEvent(int people, boolean guest, Choice... choices) {
        this.people = people;
        this.guest = guest;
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
