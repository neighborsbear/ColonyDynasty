package com.neighborsbear.colonydynasty.core;

/** 가까운 친척의 혼인. 시민끼리는 형제자매를 맺지 않고, 그 밖에는 막지 않지만 가까울수록 꺼리고 뒷말이 커진다. kinship은 근친계수(남매 0.25, 사촌 0.0625)이고 strength는 설정의 배율이다. */
public final class Kin {
    /** 남매, 삼촌과 조카처럼 가까운 사이. */
    public static final double NEAR = 0.125;
    /** 이보다 먼 친척은 아무도 신경 쓰지 않는다. */
    private static final double FAR = 0.01;

    private Kin() {
    }

    /** 청혼을 받아들이는 데 더 필요한 호감도. */
    public static int aversion(double kinship, double strength) {
        return kinship < FAR ? 0 : (int) Math.min(Bond.LIMIT - Bond.PROPOSE, Math.round(240 * kinship * strength));
    }

    /** 정해 준 혼인을 그날 거절할 확률. */
    public static double refusal(double kinship, double strength) {
        return kinship < FAR ? 0 : Math.min(0.9, 2.5 * kinship * strength);
    }

    /** 가문이 잃는 위신. */
    public static int disgrace(double kinship, double strength) {
        return kinship < FAR ? 0 : (int) Math.round(400 * kinship * strength);
    }

    /** 사람들이 혼인을 맺어 준 왕에게서 거두는 호감도. 친척은 두 배다. */
    public static int murmur(double kinship, double strength) {
        return kinship < FAR ? 0 : (int) Math.round(60 * kinship * strength);
    }
}
