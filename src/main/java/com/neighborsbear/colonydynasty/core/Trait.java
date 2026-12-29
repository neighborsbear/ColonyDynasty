package com.neighborsbear.colonydynasty.core;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** 사람의 특성. MCA의 것은 외형과 함께, 이 모드의 것은 사람과 함께 저장된다. MCA의 특성 가운데 여기에 없는 것은 모습에만 나타나거나 쓰지 않는다. */
public enum Trait {
    ATHLETIC,
    TOUGH,
    WEAK,
    INFERTILE,
    VEGETARIAN(true),
    DIABETES(true),
    LACTOSE_INTOLERANCE(true),
    COELIAC_DISEASE(true),
    DWARFISM,
    ALBINISM,
    HETEROCHROMIA,
    LEFT_HANDED,
    COLOR_BLIND,

    // 이 모드의 특성. 몸으로 타고나는 것은 핏줄로만 이어진다
    /** 처음 만난 사람도 호감을 품는다. */
    BEAUTY(Kind.BORN, 1),
    /** 상처가 금방 낫는다. */
    RECOVERY(Kind.BORN, 1),
    /** 먹고 자주 탈이 난다. */
    UPSET(Kind.BORN, -1),
    /** 자다가 엉뚱한 곳에서 깬다. */
    SLEEPWALK(Kind.BORN, 0),
    // 사는 모습에 따라 생기고 사라지는 것
    DILIGENT(Kind.HABIT, 1),
    STEADFAST(Kind.HABIT, 1),
    LAZY(Kind.HABIT, -1),
    GLUTTON(Kind.HABIT, -1),
    COWARD(Kind.HABIT, -1),
    JEALOUS(Kind.HABIT, -1),
    NIGHT_OWL(Kind.HABIT, 0),
    RAIN_LOVER(Kind.HABIT, 0),
    HONEST(Kind.HABIT, 0),
    /** 불임을 치료했다. 겪은 일의 흔적이라 물려주지 않는다. */
    TREATED(Kind.MARK, 0);

    public enum Kind {
        /** MCA의 특성. */
        MCA,
        /** 타고난다. */
        BORN,
        /** 버릇. 생활로 얻고 잃으며, 가르쳐서 물려줄 수 있다. */
        HABIT,
        /** 겪은 일의 흔적. 타고나지도 버릇도 아니며, 특성을 뽑거나 물려주는 곳에 들어가지 않는다. */
        MARK
    }

    public static final List<Trait> OWN = Arrays.stream(values()).filter(trait -> trait.kind != Kind.MCA && trait.kind != Kind.MARK).toList();
    public static final List<Trait> HABITS = OWN.stream().filter(trait -> trait.kind == Kind.HABIT).toList();

    public final Kind kind;
    /** 1은 좋은 것, -1은 나쁜 것, 0은 별난 것이다. */
    public final int worth;

    /** 먹지 못하는 것이 있는지. 무엇인지는 아이템 태그 avoids/이름 이 정한다. */
    public final boolean diet;

    Trait() {
        this(false);
    }

    Trait(boolean diet) {
        this.diet = diet;
        kind = Kind.MCA;
        worth = 0;
    }

    Trait(Kind kind, int worth) {
        this.kind = kind;
        this.worth = worth;
        diet = false;
    }

    /** 함께 가질 수 없는 특성. 없으면 null. */
    public Trait opposite() {
        return switch (this) {
            case DILIGENT -> LAZY;
            case LAZY -> DILIGENT;
            case STEADFAST -> COWARD;
            case COWARD -> STEADFAST;
            default -> null;
        };
    }

    /** 모르는 이름이면 null. */
    public static Trait byKey(String key) {
        return Arrays.stream(values()).filter(trait -> trait.key().equals(key)).findFirst().orElse(null);
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
