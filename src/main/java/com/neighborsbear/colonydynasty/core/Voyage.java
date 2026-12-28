package com.neighborsbear.colonydynasty.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;

/** 시민을 멀리 보내는 원정과 항해. 결과는 돌아올 때 시드로 정한다. */
public record Voyage(UUID id, UUID player, String colony, Kind kind, int reach, List<UUID> people, long start, long end, long seed) {
    public static final int REACHES = 3;

    public enum Kind {
        /** 땅을 걸어 가는 원정대. 보물과 불로초를 찾는다. */
        TREK,
        /** 배를 타고 가는 대항해. 먼 나라와 특산품을 찾는다. */
        SAIL,
        /** 사이좋은 이웃에 아이를 맡긴다. id가 그 이웃이다. */
        FOSTER;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Kind byKey(String key) {
            for (Kind kind : values()) {
                if (kind.key().equals(key)) {
                    return kind;
                }
            }
            return TREK;
        }
    }

    public enum Find {
        GOLD, GOODS, RELIC, LAND, TALENT, ELIXIR, STORM, WOUND, LOST;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** 걸리는 날수. */
    public static int days(int reach) {
        return reach * reach + 1;
    }

    /** 채비에 드는 금괴. */
    public static int gold(Kind kind, int reach) {
        return (kind == Kind.SAIL ? 6 : 4) * reach;
    }

    /** 불로초를 찾을 확률. 멀리 갈수록 높지만 언제나 매우 낮다. */
    public static double elixir(int reach) {
        return 0.003 * reach * reach;
    }

    /**
     * 겪은 일들. LOST는 한 사람이 돌아오지 못한 것이고 마지막에만 나온다.
     *
     * @param skill 떠난 사람들의 평균 재능(1~100)
     */
    public List<Find> finds(double skill) {
        Random random = new Random(seed);
        List<Find> finds = new ArrayList<>();
        if (random.nextDouble() < elixir(reach)) {
            finds.add(Find.ELIXIR);
        }
        for (int i = 0; i < reach; i++) {
            double roll = random.nextDouble() + (skill - 50) / 500;
            boolean sail = kind == Kind.SAIL;
            finds.add(roll < 0.10 ? sail ? Find.STORM : Find.WOUND : roll < (sail ? 0.45 : 0.30) ? Find.GOODS : roll < 0.62 ? Find.GOLD
                    : roll < (sail ? 0.90 : 0.80) ? Find.LAND : roll < 0.92 ? Find.RELIC : Find.TALENT);
        }
        if (random.nextDouble() < 0.015 * reach * (1.5 - skill / 100)) {
            finds.add(Find.LOST);
        }
        return finds;
    }
}
