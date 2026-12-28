package com.neighborsbear.colonydynasty.core;

import java.util.List;
import java.util.UUID;

/** 상단이 오가는 교역로. 첫 정착지에서 이웃들을 차례로 지난다. 길수록 한 번에 버는 것이 많다. */
public final class Route {
    /** 이만큼의 이웃을 이으면 이름난 길이 된다. */
    public static final int FAMOUS = 4;

    public final UUID id;
    public final UUID player;
    public final String home;
    public final List<UUID> stops;
    /** 상단이 돌아오는 날. */
    public long due;
    /** 지금까지 다녀온 횟수. */
    public int trips;

    public Route(UUID id, UUID player, String home, List<UUID> stops) {
        this.id = id;
        this.player = player;
        this.home = home;
        this.stops = stops;
    }

    /** 다녀오는 데 걸리는 날수. 길이는 칸 수다. */
    public static int days(double length) {
        return Math.max(2, (int) Math.ceil(length / 1200));
    }

    /**
     * 한 번 다녀와서 버는 금괴.
     *
     * @param length  길의 길이(칸)
     * @param matches 앞선 곳의 특산품이 모자란 곳을 지난 횟수
     */
    public static int profit(double length, int stops, int matches, double steward) {
        double far = 1 + Math.min(4, length / 3000);
        return (int) Math.round((2 + 1.5 * stops + 3 * matches) * far * (1 + steward) * (stops >= FAMOUS ? 1.5 : 1));
    }

    public boolean famous() {
        return stops.size() >= FAMOUS;
    }
}
