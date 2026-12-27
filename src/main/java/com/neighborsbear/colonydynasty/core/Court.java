package com.neighborsbear.colonydynasty.core;

import java.util.List;
import java.util.UUID;

/** 답을 기다리는 궁정 사건. people의 순서는 CourtEvent의 첫째, 둘째, 셋째 사람이다. */
public record Court(UUID id, CourtEvent event, List<UUID> people) {
    /** 같은 사건도 이야기가 두 가지다. */
    public int story() {
        return Math.floorMod(id.hashCode(), 2) + 1;
    }
}
