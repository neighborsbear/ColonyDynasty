package com.neighborsbear.colonydynasty.world;

import java.util.UUID;

/** 믹스인으로 MineColonies의 CitizenData에 붙는다. 시민이 가계도의 누구인지 기억한다. */
public interface PersonHolder {
    UUID colonydynasty$getPerson();

    void colonydynasty$setPerson(UUID person);
}
