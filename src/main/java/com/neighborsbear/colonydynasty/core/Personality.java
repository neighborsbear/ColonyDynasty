package com.neighborsbear.colonydynasty.core;

import java.util.Locale;
import java.util.UUID;

/** 성격. 좋아하는 일과 싫어하는 일이 다르다. */
public enum Personality {
    WARM(Deed.HUG, null),
    JOVIAL(Deed.JOKE, Deed.PRAISE),
    PROUD(Deed.PRAISE, Deed.JOKE),
    GREEDY(Deed.GIFT, Deed.CHAT),
    ROMANTIC(Deed.FLIRT, null),
    SHY(Deed.CHAT, Deed.FLIRT),
    STERN(Deed.PRAISE, Deed.JOKE),
    CURIOUS(Deed.STORY, Deed.PRAISE);

    private final Deed likes;
    private final Deed dislikes;

    Personality(Deed likes, Deed dislikes) {
        this.likes = likes;
        this.dislikes = dislikes;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** 1은 좋아함, -1은 싫어함. */
    public int taste(Deed deed) {
        return deed == likes ? 1 : deed == dislikes ? -1 : 0;
    }

    /** 성격은 평생 바뀌지 않는다. */
    public static Personality of(UUID person) {
        return values()[Math.floorMod(person.hashCode() * 31 + 7, values().length)];
    }
}
