package com.neighborsbear.colonydynasty.core;

import java.util.UUID;

/** 정착지를 다스리는 왕조. */
public final class House {
    public final UUID id;
    public final String colony;
    public final UUID founder;

    public String name;
    /** 통치자. 공위 상태면 null. */
    public UUID ruler;
    /** 지명한 후계자. 없으면 null. */
    public UUID chosenHeir;
    public Law law = Law.ELDEST;
    public int prestige;
    /** 지금까지 즉위한 통치자 수. */
    public int reigns;

    public House(UUID id, String colony, UUID founder, String name) {
        this.id = id;
        this.colony = colony;
        this.founder = founder;
        this.name = name;
    }

    public Rank rank() {
        return Rank.of(prestige);
    }
}
