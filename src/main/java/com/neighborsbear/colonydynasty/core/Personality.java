package com.neighborsbear.colonydynasty.core;

import java.util.Locale;
import java.util.UUID;

/** 성격. 좋아하는 일과 싫어하는 일, 말을 받아 주는 태도가 다르다. 앞의 여덟 가지에 MCA의 성격을 더했고, 뜻이 같은 것은 합쳤다. */
public enum Personality {
    /** MCA의 friendly와 같다. */
    WARM(Deed.HUG, null, 0.05, 6),
    /** MCA의 upbeat와 같다. */
    JOVIAL(Deed.JOKE, Deed.PRAISE, 0, 6),
    PROUD(Deed.PRAISE, Deed.JOKE, 0, 6),
    GREEDY(Deed.GIFT, Deed.CHAT, 0, 6),
    /** MCA의 flirty와 같다. */
    ROMANTIC(Deed.FLIRT, null, 0, 6),
    /** MCA의 introverted와 같다. */
    SHY(Deed.CHAT, Deed.FLIRT, 0, 5),
    STERN(Deed.PRAISE, Deed.JOKE, 0, 6),
    CURIOUS(Deed.STORY, Deed.PRAISE, 0, 6),

    /** 장난을 좋아한다. */
    PLAYFUL(Deed.JOKE, null, 0, 6),
    /** 기쁨도 상처도 두 배로 받는다. */
    SENSITIVE(Deed.HUG, Deed.JOKE, 0, 6),
    /** 무엇을 좋아할지 아무도 모른다. */
    ODD(null, null, 0, 6),
    /** 느긋해서 웬만하면 받아 준다. */
    RELAXED(Deed.CHAT, null, 0.1, 8),
    /** 말 걸기 어렵다. */
    CRABBY(Deed.GIFT, Deed.HUG, -0.2, 4),
    /** 오래 이야기해도 지치지 않는다. */
    EXTROVERTED(Deed.CHAT, null, 0.05, 10),
    /** 친해지기 전에는 경계한다. */
    ANXIOUS(Deed.HUG, Deed.STORY, 0, 5),
    /** 잘 기뻐하지 않는다. */
    GLOOMY(Deed.STORY, Deed.JOKE, -0.1, 5),
    /** 화를 내지 않는다. */
    PEACEFUL(Deed.STORY, null, 0.05, 6);

    /** MCA의 성격을 더하기 전의 수. 그때 저장한 월드를 읽을 때 쓴다. */
    public static final int FIRST = 8;

    private final Deed likes;
    private final Deed dislikes;
    /** 말을 걸었을 때 잘 받아 줄 확률에 더한다. */
    public final double ease;
    /** 하루에 이만큼 말을 걸면 지친다. */
    public final int patience;

    Personality(Deed likes, Deed dislikes, double ease, int patience) {
        this.likes = likes;
        this.dislikes = dislikes;
        this.ease = ease;
        this.patience = patience;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** 모르는 이름이면 null. */
    public static Personality byKey(String key) {
        for (Personality personality : values()) {
            if (personality.key().equals(key)) {
                return personality;
            }
        }
        return null;
    }

    /** 1은 좋아함, -1은 싫어함. */
    public int taste(Deed deed) {
        return deed == likes ? 1 : deed == dislikes ? -1 : 0;
    }

    /** 타고난 성격. 자라면서 바뀔 수 있어 사람의 성격은 {@link Person#personality}에 묻는다. */
    public static Personality of(UUID person) {
        return of(person, values().length);
    }

    /** 성격이 앞의 count가지뿐이던 때의 타고난 성격. */
    public static Personality of(UUID person, int count) {
        return values()[Math.floorMod(person.hashCode() * 31 + 7, Math.min(count, values().length))];
    }
}
