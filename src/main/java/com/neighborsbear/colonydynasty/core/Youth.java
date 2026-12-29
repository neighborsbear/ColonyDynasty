package com.neighborsbear.colonydynasty.core;

import java.util.UUID;

/** 가문의 아이가 아기 티를 벗고 어른이 될 때까지의 어린 시절. */
public final class Youth {
    /** 어린 시절의 이만큼이 지날 때마다 일이 하나씩 생긴다. */
    public static final double[] EVENTS = {0.2, 0.5, 0.8};
    /** 한 재능을 배워서 올릴 수 있는 가장 큰 값. */
    public static final double MOST = 30;
    /** 어린 시절 내내 배웠을 때 스승의 성격을 닮을 확률. */
    public static final double TAKE_AFTER = 0.4;
    /** 플레이어가 직접 가르치면 이만큼 더 배운다. */
    public static final double PLAYER = 1.25;
    /** 한 사람이 함께 가르칠 수 있는 아이. */
    public static final int PUPILS = 2;

    /** 지나간 시간(틱). */
    public long time;
    /** 스승과 배우는 재능. 정하지 않았으면 null. */
    public UUID tutor;
    public Aptitude lesson;
    /** 스승에게서 물려받으려는 특성이나 고치려는 버릇. 없으면 null. */
    public Trait aim;
    /** 스승과 함께 보낸 시간(틱). */
    public long together;
    /** 이미 지나간 일의 수. */
    public int events;

    /** ticks 동안 배우는 재능. 어린 시절(total) 내내 배우면 스승의 재능이 40일 때 10, 100일 때 17.5다. */
    public static double gain(int skill, long ticks, long total) {
        return (5 + Math.max(0, Math.min(120, skill)) / 8.0) * ticks / total;
    }
}
