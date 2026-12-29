package com.neighborsbear.colonydynasty.core;

/**
 * 왕의 화폐 개혁. 다스리는 곳이 모두 이 화폐를 쓴다.
 *
 * @param coin 화폐 아이템의 이름. 비어 있으면 지역의 화폐로 돌아간 것이다
 * @param day  개혁한 날
 */
public record Reform(String coin, long day) {
    /** 다시 개혁할 수 있을 때까지의 날. */
    public static final int WAIT = 30;

    /** 새 돈을 찍는 값(금괴). 다스리는 곳이 많을수록 많이 든다. */
    public static int cost(int holdings) {
        return 16 + 4 * holdings;
    }
}
