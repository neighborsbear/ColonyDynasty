package com.neighborsbear.colonydynasty.core;

import java.util.List;

/**
 * 평화 협상의 셈. 화면과 서버가 같은 값을 쓴다. 받을 것은 우리가 달라는 것, 내줄 것은 우리가 주는 것이다.
 * balance가 0 이상이면 상대가 받아들인다.
 */
public final class Peace {
    /** 힘의 차이가 점수에 더해지는 한계. */
    public static final int LEAD = 40;
    /** 힘의 차이 한 단계당 점수. 힘이 두 배면 25점이다. */
    private static final double SWING = 25;
    /** 금 한 개의 값. 받을 때는 1.2, 내줄 때는 1.5다. */
    private static final double GOLD_RECEIVE = 1.2;
    private static final double GOLD_GIVE = 1.5;
    private static final double HOMAGE = 60;
    private static final double MARRIAGE = 12;
    private static final double VASSAL = 70;
    private static final int SOLDIER = 4;
    private static final int RULER = 25;
    /** 땅 값의 밑과 규모마다 더하는 값. */
    private static final double LAND = 18;
    private static final double LAND_SIZE = 8;

    private Peace() {
    }

    /**
     * 협상에 올라간 조건들.
     *
     * @param receiveGold  상대가 내는 금
     * @param receiveLands 상대가 거느린 땅마다의 규모(0부터)
     * @param vassal       상대 땅을 속국으로 삼기
     * @param giveGold     우리가 내는 금
     * @param giveLands    우리 땅마다의 규모
     * @param captives     이웃 출신 포로를 모두 돌려보내기
     * @param soldiers     돌려보낼 병사 수
     * @param rulers       돌려보낼 통치자 수
     * @param homage       우리가 이웃을 섬기기
     * @param marriage     혼인 동맹
     * @param truce        휴전 날수
     */
    public record Terms(int receiveGold, List<Integer> receiveLands, boolean vassal, int giveGold, List<Integer> giveLands,
                        boolean captives, int soldiers, int rulers, boolean homage, boolean marriage, int truce) {
    }

    /** 지금까지의 점수에 힘의 차이를 더한 값. 힘의 차이는 -40에서 40까지만 든다. */
    public static double lead(int score, double own, double enemy) {
        double ratio = Math.log(Math.max(0.1, own) / Math.max(0.1, enemy)) / Math.log(2);
        return score + Math.max(-LEAD, Math.min(LEAD, SWING * ratio));
    }

    /** 땅 하나의 값. */
    public static double land(int size) {
        return LAND + LAND_SIZE * size;
    }

    /** 휴전 날수의 값. 짧을수록 상대가 쉽게 받는다. */
    public static double truce(int days) {
        return days <= 10 ? 5 : days >= 40 ? -5 : 0;
    }

    /** 상대가 받아들이는 정도. 0 이상이면 받아들인다. */
    public static double balance(Terms terms, int score, double own, double enemy) {
        double give = terms.giveGold() * GOLD_GIVE + (terms.homage() ? HOMAGE : 0) + (terms.marriage() ? MARRIAGE : 0) + truce(terms.truce());
        for (int size : terms.giveLands()) {
            give += land(size);
        }
        if (terms.captives()) {
            give += SOLDIER * terms.soldiers() + RULER * terms.rulers();
        }
        return lead(score, own, enemy) + give - received(terms);
    }

    /** 상대에게 받는 것의 값. 마음이 이만큼 낮아진다. */
    public static double received(Terms terms) {
        double value = terms.receiveGold() * GOLD_RECEIVE + (terms.vassal() ? VASSAL : 0);
        for (int size : terms.receiveLands()) {
            value += land(size);
        }
        return value;
    }

    /** 모자란 금 개수. 금 한 개는 1.5만큼 더한다. 0 이상이면 0이다. */
    public static int shortGold(double balance) {
        return balance >= 0 ? 0 : (int) Math.ceil(-balance / GOLD_GIVE);
    }

    /** 상대가 줄 수 있는 금의 최대. */
    public static int ransomCap(double wealth) {
        return (int) Math.min(256, 5 + wealth / 10);
    }

    /** 약탈로 얻는 금. */
    public static int plunderGold(double wealth) {
        return (int) Math.min(128, 6 + wealth / 16);
    }

    /** 섬기는 이웃에게 열흘마다 내는 금. */
    public static int tribute(int citizens) {
        return 3 + citizens / 15;
    }
}
