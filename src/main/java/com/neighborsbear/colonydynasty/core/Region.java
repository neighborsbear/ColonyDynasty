package com.neighborsbear.colonydynasty.core;

import java.util.Random;

/** 같은 화폐를 쓰는 지역. 세계를 울퉁불퉁한 칸으로 나누고, 맞닿은 칸은 되도록 다른 화폐를 쓴다. */
public final class Region {
    /** 칸의 가운데가 흔들리는 정도. 1이면 칸 전체다. */
    private static final double SWAY = 0.6;

    private Region() {
    }

    /**
     * 이곳에서 쓰는 화폐의 번호.
     *
     * @param size  지역 하나의 너비(칸)
     * @param count 화폐의 수
     */
    public static int of(long seed, int x, int z, int size, int count) {
        int cellX = Math.floorDiv(x, size);
        int cellZ = Math.floorDiv(z, size);
        double best = Double.MAX_VALUE;
        int found = 0;
        for (int i = cellX - 1; i <= cellX + 1; i++) {
            for (int j = cellZ - 1; j <= cellZ + 1; j++) {
                Random random = new Random(seed ^ i * 341873128712L ^ j * 132897987541L);
                random.nextLong();
                double away = Math.hypot((i + 0.5 + SWAY * (random.nextDouble() - 0.5)) * size - x, (j + 0.5 + SWAY * (random.nextDouble() - 0.5)) * size - z);
                if (away < best) {
                    best = away;
                    // 네 가지면 둘레의 여덟 칸이 모두 이 칸과 다르다
                    found = (int) Math.floorMod(i + 2L * j + seed, (long) count);
                }
            }
        }
        return found;
    }
}
