package com.neighborsbear.colonydynasty.core;

/** 공성 무기를 세울 자리인지 판정한다. 화면과 서버가 같이 쓴다. 마인크래프트와 상관없는 숫자만 다룬다. */
public final class Site {
    /** 설 수 없는 까닭. OK면 설 수 있다. */
    public enum Reason {
        OK, UNEVEN, BLOCKED, FAR
    }

    /** 바닥 높이 차가 이보다 크면 고르지 않다고 본다. */
    public static final int MAX_STEP = 1;

    private Site() {
    }

    /**
     * 자리 판정. heights는 몸이 닿는 바닥 높이들이고, blocked는 몸이 들어갈 자리가 막혔는지, distance는 전투 중심까지의 거리, reach는 최대 거리다.
     * 순서는 먼 것, 막힘, 고르지 않음이다.
     */
    public static Reason check(int[] heights, boolean blocked, double distance, double reach) {
        if (distance > reach) {
            return Reason.FAR;
        }
        if (blocked) {
            return Reason.BLOCKED;
        }
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int h : heights) {
            low = Math.min(low, h);
            high = Math.max(high, h);
        }
        if (heights.length > 0 && high - low > MAX_STEP) {
            return Reason.UNEVEN;
        }
        return Reason.OK;
    }
}
