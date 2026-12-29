package com.neighborsbear.colonydynasty.core;

import java.util.Arrays;
import java.util.random.RandomGenerator;

/** 유전 규칙. */
public final class Heredity {
    /** 부모가 육촌보다 가까우면 핏줄이 짙어진다. */
    private static final double CLOSE = 0.03;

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
        return new Genome(base, grades, false);
    }

    /**
     * 아이의 혈통.
     *
     * @param trainingA  부모 A가 재능별로 쌓은 숙련 (0~1)
     * @param inbreeding 아이의 근친계수
     */
    public static Genome child(Genome a, Genome b, double[] trainingA, double[] trainingB, double inbreeding,
                               Rules rules, RandomGenerator random) {
        int[] base = new int[Aptitude.COUNT];
        int[] grades = new int[Aptitude.COUNT];
        for (Aptitude aptitude : Aptitude.values()) {
            int i = aptitude.ordinal();
            double mix = random.nextDouble();
            double value = a.base(aptitude) * mix + b.base(aptitude) * (1 - mix);
            value += random.nextGaussian() * rules.mutation();
            value += rules.legacy() * (trainingA[i] + trainingB[i]) / 2;
            value -= inbreeding * rules.inbreedingPenalty();
            base[i] = Genome.clamp((int) Math.round(value), 1, 100);
            grades[i] = childGrade(a.grade(aptitude), b.grade(aptitude), inbreeding, random);
        }
        boolean inbred = random.nextDouble() < inbreeding * 2.5;
        int lineage = Math.max(a.lineage(), b.lineage());
        boolean flawless = !inbred && Arrays.stream(grades).noneMatch(grade -> grade < 0);
        return new Genome(base, grades, inbred, !flawless ? 0 : inbreeding >= CLOSE ? lineage + 1 : lineage - 1);
    }

    static int childGrade(int a, int b, double inbreeding, RandomGenerator random) {
        if (random.nextDouble() < inbreeding * 1.5) {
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
        double defect = high < 0 ? 0.60 : low < 0 ? 0.30 : 0.02;
        if (roll < defect) {
            return -1;
        }
        return roll > 0.97 ? 1 : 0;
    }
}
