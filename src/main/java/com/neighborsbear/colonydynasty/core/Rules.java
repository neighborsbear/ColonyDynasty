package com.neighborsbear.colonydynasty.core;

/** 설정에서 바꿀 수 있는 수치. */
public record Rules(
        double mutation,
        double legacy,
        double inbreedingPenalty,
        double birthLevelMultiplier,
        double learningMultiplier,
        int prestigeBirth,
        int prestigeAdult,
        int prestigeBuildingLevel,
        int prestigeTopGrade,
        int prestigeSuccession,
        double crisisLoss,
        double familyShield) {

    public static final Rules DEFAULT = new Rules(4.0, 8.0, 80.0, 1.0, 1.0, 10, 5, 5, 25, 20, 0.3, 1.0);
}
