package com.neighborsbear.colonydynasty.core;

import java.util.List;

/** 시민이 성격대로 스스로 벌이는 일. */
public enum Whim {
    /** 누군가와 가까워진다. */
    BEFRIEND,
    /** 장난을 친다. 좋아하는 사람도, 화내는 사람도 있다. */
    PRANK,
    /** 마음에 안 드는 사람과 다툰다. */
    QUARREL,
    /** 사이 나쁜 두 사람을 화해시킨다. */
    MEND,
    /** 누군가를 마음에 품는다. */
    CRUSH,
    /** 후계자의 자리를 탐낸다. */
    COVET,
    /** 수상한 낌새를 알린다. */
    FRET,
    /** 바깥 소식을 가져온다. */
    NEWS,
    /** 플레이어에게 선물한다. */
    GIFT,
    /** 혼자 있는 것을 친구가 달랜다. */
    GLOOM,
    /** 일하다 존다. */
    NAP;

    /** 이 성격이 벌일 만한 일. */
    public static List<Whim> of(Personality personality) {
        return switch (personality) {
            case WARM -> List.of(BEFRIEND, MEND, GIFT);
            case JOVIAL -> List.of(BEFRIEND, PRANK);
            case PROUD -> List.of(QUARREL, COVET);
            case GREEDY -> List.of(COVET, QUARREL);
            case ROMANTIC -> List.of(CRUSH, CRUSH, GIFT);
            case SHY -> List.of(BEFRIEND, GIFT);
            case STERN -> List.of(QUARREL, MEND);
            case CURIOUS -> List.of(NEWS, BEFRIEND);
            case PLAYFUL -> List.of(PRANK);
            case SENSITIVE -> List.of(GIFT, QUARREL, GLOOM);
            case ODD -> List.of(values());
            case RELAXED -> List.of(NAP, BEFRIEND);
            case CRABBY -> List.of(QUARREL);
            case EXTROVERTED -> List.of(BEFRIEND, NEWS);
            case ANXIOUS -> List.of(FRET);
            case GLOOMY -> List.of(GLOOM);
            case PEACEFUL -> List.of(MEND);
        };
    }
}
