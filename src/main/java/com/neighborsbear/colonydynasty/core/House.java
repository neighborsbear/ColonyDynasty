package com.neighborsbear.colonydynasty.core;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 가문. 정착지마다 다스리는 왕조가 하나 있고, 시민 플레이어가 이끄는 귀족 가문이 여럿 있을 수 있다. */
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
    /** 답을 기다리는 궁정 사건. 없으면 null. */
    public Court court;
    /** 지난번에 일어난 사건. 같은 일이 잇달아 일어나지 않게 한다. */
    public CourtEvent lastCourt;
    /** 사건이 있으면 답할 수 있는 남은 틱, 없으면 다음 사건까지의 틱. */
    public long courtTicks;
    /** 다스리지 않는 귀족 가문인지. */
    public boolean noble;
    /** 귀족 가문을 이끄는 플레이어 계정. 없으면 null. 다스리는 왕조는 정착지의 주인이 이끈다. */
    public UUID lord;
    /** 왕이 뒤를 잇게 하려고 정한 플레이어 계정. 없으면 null. */
    public UUID successor;
    /** 왕의 답을 기다리는 청원. 한 사람에 하나씩이다. */
    public final List<Petition> petitions = new ArrayList<>();
    /** 조정의 자리를 맡은 시민의 사람 id. */
    public final Map<Office, UUID> offices = new EnumMap<>(Office.class);
    /** 왕관을 쓰고 옥좌에 오른 왕의 사람 id. 아직 대관식을 하지 않았으면 null. */
    public UUID anointed;
    /** 지금 벌어진 반란. 없으면 null. */
    public Rebellion rebellion;

    public House(UUID id, String colony, UUID founder, String name) {
        this.id = id;
        this.colony = colony;
        this.founder = founder;
        this.name = name;
    }

    public Petition petition(UUID player) {
        return petitions.stream().filter(p -> p.player().equals(player)).findFirst().orElse(null);
    }

    public Rank rank() {
        return Rank.of(prestige);
    }
}
