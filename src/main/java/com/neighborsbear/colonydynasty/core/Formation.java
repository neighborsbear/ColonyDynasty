package com.neighborsbear.colonydynasty.core;

/** 여럿을 한 자리로 보낼 때의 네모꼴 배치. 칸 사이는 1.5칸이고, 앞줄이 가는 방향 쪽이다. 마인크래프트와 상관없다. */
public final class Formation {
    /** 이웃한 병사 사이의 거리(칸). */
    public static final double GAP = 1.5;

    private Formation() {
    }

    /**
     * 병사 count명의 자리를 가운데를 기준으로 돌려준다. 앞줄부터 차례로 나열하므로 앞 번호일수록 가는 방향 쪽이다.
     * facingX, facingZ는 가는 방향이고 0이면 +Z로 본다. 돌려주는 배열의 i번째는 {x, z} 옮김이다.
     */
    public static double[][] layout(int count, double facingX, double facingZ) {
        double[][] out = new double[Math.max(0, count)][2];
        if (count <= 0) {
            return out;
        }
        double length = Math.hypot(facingX, facingZ);
        double fx = length < 1e-9 ? 0 : facingX / length;
        double fz = length < 1e-9 ? 1 : facingZ / length;
        int cols = (int) Math.ceil(Math.sqrt(count));
        int rows = (count + cols - 1) / cols;
        for (int i = 0; i < count; i++) {
            int row = i / cols;
            int col = i % cols;
            double depth = ((rows - 1) / 2.0 - row) * GAP;
            double lateral = (col - (cols - 1) / 2.0) * GAP;
            // 옆 방향은 가는 방향을 시계 반대로 돌린 것이다
            out[i][0] = depth * fx - lateral * fz;
            out[i][1] = depth * fz + lateral * fx;
        }
        return out;
    }
}
