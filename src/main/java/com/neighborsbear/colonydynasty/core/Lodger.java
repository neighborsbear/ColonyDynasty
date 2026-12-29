package com.neighborsbear.colonydynasty.core;

import java.util.UUID;

/**
 * 정착지 없이 사는 사람. 집에 살거나, 플레이어를 따라다니거나, 한 자리에서 기다린다.
 * 살던 이웃 마을은 land에 적는다.
 */
public final class Lodger {
    /** 집에 산다. */
    public static final int HOME = 0;
    /** 플레이어를 따라다닌다. */
    public static final int FOLLOW = 1;
    /** 지금 자리에서 기다린다. */
    public static final int WAIT = 2;

    public final UUID person;
    public final UUID land;
    /** 함께 사는 플레이어. 없으면 null. */
    public UUID keeper;
    /** 사는 집. 처음에는 살던 자리다. */
    public Spot home;
    /** 살던 마을의 자리. 이혼하거나 떠나면 돌아간다. */
    public final Spot origin;
    /** 일. Folk의 이름 */
    public String job;
    public int mode;
    /** 기다리는 자리. WAIT일 때만 쓴다. */
    public Spot wait;

    public Lodger(UUID person, UUID land, UUID keeper, Spot home, Spot origin, String job) {
        this.person = person;
        this.land = land;
        this.keeper = keeper;
        this.home = home;
        this.origin = origin;
        this.job = job;
    }
}
