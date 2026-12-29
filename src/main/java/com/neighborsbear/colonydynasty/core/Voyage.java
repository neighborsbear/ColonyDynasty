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
        GOLD, GOODS, RELIC, LAND, TALENT, ELIXIR, EMPTY, STORM, WOUND, LOST;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** 걸리는 날수. */
    public static int days(int reach) {
        return reach * reach + 1;
    }

    /** 채비에 드는 금괴. 사람이 많을수록 조금씩 더 든다. */
    public static int gold(Kind kind, int reach, int people) {
        return (int) Math.round((kind == Kind.SAIL ? 6 : 4) * reach * (1 + 0.5 * (people - 1)));
    }

    /** 불로초를 찾을 확률. 멀리 갈수록 높지만 언제나 매우 낮다. */
    public static double elixir(int reach) {
        return 0.003 * reach * reach;
    }

    /** 함께 가는 사람이 버티는 힘. 1명이면 0, 5명이면 0.5다. */
    public static double crew(int people) {
        return (people - 1.0) / (people + 3.0);
    }

    /** 길 한 구간을 무사히 지날 확률. 사람이 많고 재능이 높을수록 높다. */
    public static double success(double skill, int people) {
        return Math.max(0.1, Math.min(0.97, 0.6 + 0.35 * crew(people) + (skill - 50) / 250));
    }

    /** 사람 한 명이 다칠 확률. */
    public static double hurt(int reach, double skill, int people) {
        return Math.max(0.002 * reach, 0.05 * reach * (1.5 - skill / 100) * (1 - 0.6 * crew(people)));
    }

    /** 사람 한 명이 돌아오지 못할 확률. */
    public static double lost(int reach, double skill, int people) {
        return Math.max(0.002 * reach, 0.015 * reach * (1.5 - skill / 100) * (1 - 0.5 * crew(people)));
    }

    /** 여럿 가운데 한 명이라도 그러할 확률. */
    public static double any(double each, int people) {
        return 1 - Math.pow(1 - each, people);
    }

    /**
     * 길에서 겪은 일. 구간마다 성공하면 얻는 것이 있고 아니면 EMPTY다. 사람에게 생기는 일은 fates에서 나온다.
     *
     * @param skill 떠난 사람들의 평균 재능(1~100)
     */
    public List<Find> finds(double skill) {
        Random random = new Random(seed);
        int people = people().size();
        List<Find> finds = new ArrayList<>();
        if (random.nextDouble() < elixir(reach) * (1 + crew(people))) {
            finds.add(Find.ELIXIR);
        }
        double ok = success(skill, people);
        boolean sail = kind == Kind.SAIL;
        for (int i = 0; i < reach; i++) {
            if (random.nextDouble() >= ok) {
                finds.add(Find.EMPTY);
                continue;
            }
            double roll = random.nextDouble();
            finds.add(sail ? roll < 0.39 ? Find.GOODS : roll < 0.58 ? Find.GOLD : roll < 0.89 ? Find.LAND : roll < 0.91 ? Find.RELIC : Find.TALENT
                    : roll < 0.22 ? Find.GOODS : roll < 0.58 ? Find.GOLD : roll < 0.78 ? Find.LAND : roll < 0.91 ? Find.RELIC : Find.TALENT);
        }
        return finds;
    }

    /** 사람마다 겪는 일: 돌아오지 못함, 다침, 또는 무사(null). skills는 사람마다의 재능이다. */
    public List<Find> fates(double[] skills) {
        int people = people().size();
        List<Find> fates = new ArrayList<>();
        for (int i = 0; i < people; i++) {
            Random random = new Random(seed ^ (FATE_SALT * (i + 1)));
            double skill = skills[i];
            if (random.nextDouble() < lost(reach, skill, people)) {
                fates.add(Find.LOST);
            } else if (random.nextDouble() < hurt(reach, skill, people)) {
                fates.add(kind == Kind.SAIL ? Find.STORM : Find.WOUND);
            } else {
                fates.add(null);
            }
        }
        return fates;
    }

    private static final long FATE_SALT = 0x2545F4914F6CDD1DL;
}
