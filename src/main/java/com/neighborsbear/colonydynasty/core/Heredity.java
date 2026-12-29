package com.neighborsbear.colonydynasty.core;

import java.util.Arrays;
import java.util.random.RandomGenerator;

/** 유전 규칙. */
public final class Heredity {
    /** 부모가 육촌보다 가까우면 핏줄이 짙어진다. */
    private static final double CLOSE = 0.03;
    /** 근친계수가 형제자매(0.25)일 때의 기준. 가까울수록 결함 확률이 이 값에 비례해 커진다. */
    private static final double SIBLINGS = 0.25;
    /** 4대부터 대마다 곱해지는 값. 세 대마다 50배다(cbrt 50). */
    private static final double GROWTH = Math.cbrt(50);

    private Heredity() {
    }

    /** 부모를 모르는 사람의 혈통. */
    public static Genome wild(RandomGenerator random, double mean) {
        int[] base = new int[Aptitude.COUNT];
        int[] grades = new int[Aptitude.COUNT];
        for (int i = 0; i < Aptitude.COUNT; i++) {
            base[i] = Genome.clamp((int) Math.round(mean + random.nextGaussian() * 10), 10, 80);
            double roll = random.nextDouble();
            grades[i] = roll < 0.01 ? 2 : roll < 0.05 ? 1 : roll < 0.09 ? -1 : 0;
        }
        return new Genome(base, grades);
    }

    /**
     * 아이의 혈통.
     *
     * @param trainingA  부모 A가 재능별로 쌓은 숙련 (0~1)
     * @param inbreeding 아이의 근친계수. 0.03 이상이면 친척끼리의 대이다
     */
    public static Genome child(Genome a, Genome b, double[] trainingA, double[] trainingB, double inbreeding,
                               Rules rules, RandomGenerator random) {
        int[] base = new int[Aptitude.COUNT];
        int[] grades = new int[Aptitude.COUNT];
        int lineage = Math.max(a.lineage(), b.lineage());
        int generation = inbreeding >= CLOSE ? lineage + 1 : 0;
        double defect = defectBonus(generation, inbreeding);
        for (Aptitude aptitude : Aptitude.values()) {
            int i = aptitude.ordinal();
            double mix = random.nextDouble();
            double value = a.base(aptitude) * mix + b.base(aptitude) * (1 - mix);
            value += random.nextGaussian() * rules.mutation();
            value += rules.legacy() * (trainingA[i] + trainingB[i]) / 2;
            value -= inbreeding * rules.inbreedingPenalty();
            base[i] = Genome.clamp((int) Math.round(value), 1, 100);
            grades[i] = childGrade(a.grade(aptitude), b.grade(aptitude), defect, inbreeding, random);
        }
        boolean flawless = Arrays.stream(grades).noneMatch(grade -> grade < 0);
        return new Genome(base, grades, !flawless ? 0 : inbreeding >= CLOSE ? lineage + 1 : lineage - 1);
    }

    /**
     * 친척끼리 이어 온 대수에 따라 결함이 더 생기는 확률(재능 하나마다).
     * 1~3대는 대마다 0.1%씩(0.1%, 0.2%, 0.3%). 4대부터는 세 대마다 50배씩 올라 6대에 15%가 된다.
     * 근친계수가 형제자매(0.25)보다 가까우면 그 비율만큼 더 크고, 사촌(0.0625)이면 1/4이다.
     *
     * @param generation 아이가 친척끼리 이어 온 대수(친척이 아니면 0)
     */
    static double defectBonus(int generation, double kinship) {
        if (generation <= 0 || kinship <= 0) {
            return 0;
        }
        double chance = generation <= 3 ? 0.001 * generation : 0.003 * Math.pow(GROWTH, generation - 3);
        return Math.min(1, chance * kinship / SIBLINGS);
    }

    static int childGrade(int a, int b, double defect, double inbreeding, RandomGenerator random) {
        if (random.nextDouble() < defect) {
            return -1;
        }
        int high = Math.max(a, b);
        int low = Math.min(a, b);
        double roll = random.nextDouble();
        if (high > 0) {
            int grade;
            if (high == low) {
                // 같은 재능을 가진 친척끼리는 그 재능이 더 잘 굳어진다
                grade = roll < 0.30 + 0.8 * inbreeding ? high + 1 : roll < 0.85 ? high : high - 1;
            } else if (low > 0) {
                grade = roll < 0.10 ? high + 1 : roll < 0.65 ? high : low;
            } else {
                grade = roll < 0.40 ? high : roll < 0.65 ? high - 1 : 0;
            }
            return Math.min(grade, Genome.MAX_GRADE);
        }
        double flaw = high < 0 ? 0.60 : low < 0 ? 0.30 : 0.02;
        if (roll < flaw) {
            return -1;
        }
        return roll > 0.97 ? 1 : 0;
    }
}
