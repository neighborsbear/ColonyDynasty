package com.neighborsbear.colonydynasty.core;

import java.util.Locale;

/** MCA의 특성. 외형과 함께 저장되고 자식에게 이어질 수 있다. 여기에 없는 것은 모습에만 나타나거나 쓰지 않는다. */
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
    COLOR_BLIND;

    /** 먹지 못하는 것이 있는지. 무엇인지는 아이템 태그 avoids/이름 이 정한다. */
    public final boolean diet;

    Trait() {
        this(false);
    }

    Trait(boolean diet) {
        this.diet = diet;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
