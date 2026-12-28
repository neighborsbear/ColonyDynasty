package com.neighborsbear.colonydynasty.core;

/** 마을이 특산품을 사들이는 값. 가장 가까운 산지가 멀수록, 귀한 물건일수록 비싸다. */
public final class Haul {
    /** 아는 산지가 하나도 없는 물건은 이만큼 떨어진 곳에서 온 것으로 친다. */
    public static final double UNKNOWN = 3000;
    /** 이보다 먼 거리는 값을 더 올리지 않는다. */
    public static final double FARTHEST = 12000;

    /** 거리가 없을 때 산지의 값에 곱하는 수. */
    private static final double LACK = 2;
    private static final double WANT = 1.2;
    /** 이보다 귀한 물건도 먼 길의 몫은 더 커지지 않는다. */
    private static final int DEAREST = 10;

    private Haul() {
    }

    /** 1000칸마다 값이 오르는 비율. 귀한 물건일수록 크다. */
    public static double weight(int value) {
        return 0.1 + 0.04 * Math.min(value, DEAREST);
    }

    /**
     * 묶음 하나를 사들이는 값(금괴).
     *
     * @param value    나는 곳에서의 값
     * @param lack     그 마을에 가장 모자란 것인지
     * @param distance 가장 가까운 산지까지의 거리
     * @param scale    거리가 값에 미치는 정도. 1이 기본, 0이면 거리를 보지 않는다
     */
    public static double price(int value, boolean lack, double distance, double scale) {
        double far = Math.min(Math.max(0, distance), FARTHEST) / 1000;
        return value * (lack ? LACK : WANT) * (1 + weight(value) * far * scale);
    }
}
