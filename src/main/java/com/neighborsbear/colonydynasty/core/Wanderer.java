package com.neighborsbear.colonydynasty.core;

import java.util.UUID;

/** 마을에서 마을로 떠도는 NPC 모험가 한 명. 어디에 있는지는 시각만으로 정해진다. */
public final class Wanderer {
    public final int index;
    /** 이 자리의 사람이 지금까지 바뀐 수. 정착하거나 늙어 죽으면 새 사람이 온다. */
    public int turn;
    /** 떠돌이가 된 마을 사람. 처음부터 떠돌이였으면 null. */
    public UUID person;
    /** 떠나온 마을. 처음이면 null. */
    public UUID from;
    /** 가고 있거나 머물고 있는 마을. */
    public UUID to;
    /** 길을 떠난 때, 닿는 때, 다시 떠날 때(틱). */
    public long depart;
    public long arrive;
    public long leave;

    public Wanderer(int index) {
        this.index = index;
    }

    public UUID id(long seed) {
        return person != null ? person : new UUID(seed ^ 0xADE4_7F31L * (index + 1), index + 1000L * turn);
    }

    public boolean stays(UUID land, long now) {
        return now >= arrive && land.equals(to);
    }

    public boolean walks(long now) {
        return from != null && now > depart && now < arrive;
    }
}
