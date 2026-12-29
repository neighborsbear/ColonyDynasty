package com.neighborsbear.colonydynasty.core;

import java.util.Arrays;

/** 타고난 것: 재능 값, 혈통 특성 등급, 근친 여부. 태어난 뒤에는 바뀌지 않는다. */
public final class Genome {
    public static final int MIN_GRADE = -1;
    public static final int MAX_GRADE = 3;
    private static final int[] GRADE_BONUS = {-12, 0, 8, 16, 28};
    private static final int INBRED_PENALTY = 15;
    private static final int PURE = 3;
    private static final int PURE_BONUS = 8;

    private final int[] base;
    private final int[] grades;
    private final boolean inbred;
    /** 결함 없이 친척끼리 이어 온 대수. */
    private final int lineage;

    public Genome(int[] base, int[] grades, boolean inbred) {
        this(base, grades, inbred, 0);
    }

    public Genome(int[] base, int[] grades, boolean inbred, int lineage) {
        this.base = new int[Aptitude.COUNT];
        this.grades = new int[Aptitude.COUNT];
        for (int i = 0; i < Aptitude.COUNT; i++) {
            // 저장 파일이 손상돼 길이가 모자라도 읽을 수 있게 한다
            this.base[i] = clamp(i < base.length ? base[i] : 40, 1, 100);
            this.grades[i] = clamp(i < grades.length ? grades[i] : 0, MIN_GRADE, MAX_GRADE);
        }
        this.inbred = inbred;
        this.lineage = clamp(lineage, 0, 7);
    }

    public int base(Aptitude aptitude) {
        return base[aptitude.ordinal()];
    }

    public int grade(Aptitude aptitude) {
        return grades[aptitude.ordinal()];
    }

    public boolean inbred() {
        return inbred;
    }

    public int lineage() {
        return lineage;
    }

    /** 순수한 혈통. 친척끼리 여러 대를 이어도 결함이 없던 드문 가문의 사람이다. */
    public boolean pure() {
        return lineage >= PURE;
    }

    /** 특성과 근친을 반영한 재능. 1~136. */
    public int effective(Aptitude aptitude) {
        int value = base(aptitude) + GRADE_BONUS[grade(aptitude) - MIN_GRADE] - (inbred ? INBRED_PENALTY : 0) + (pure() ? PURE_BONUS : 0);
        return Math.max(1, value);
    }

    /** 능력 계승법에서 비교하는 값. */
    public int total() {
        int sum = 0;
        for (Aptitude aptitude : Aptitude.values()) {
            sum += effective(aptitude);
        }
        return sum;
    }

    public boolean hasTopGrade() {
        return Arrays.stream(grades).anyMatch(g -> g == MAX_GRADE);
    }

    public int[] baseArray() {
        return base.clone();
    }

    public int[] gradeArray() {
        return grades.clone();
    }

    /** 모든 값을 숫자 하나에 담는다. 오래된 기록을 작게 저장할 때 쓴다. */
    public long pack() {
        long packed = lineage << 1 | (inbred ? 1 : 0);
        for (int i = 0; i < Aptitude.COUNT; i++) {
            packed = packed << 10 | base[i] << 3 | grades[i] - MIN_GRADE;
        }
        return packed;
    }

    public static Genome unpack(long packed) {
        int[] base = new int[Aptitude.COUNT];
        int[] grades = new int[Aptitude.COUNT];
        for (int i = Aptitude.COUNT - 1; i >= 0; i--) {
            grades[i] = (int) (packed & 7) + MIN_GRADE;
            base[i] = (int) (packed >> 3 & 127);
            packed >>= 10;
        }
        return new Genome(base, grades, (packed & 1) != 0, (int) (packed >> 1));
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
