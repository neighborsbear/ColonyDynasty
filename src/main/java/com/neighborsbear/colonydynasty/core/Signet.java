package com.neighborsbear.colonydynasty.core;

import java.util.UUID;

/** 집단 하나의 인장 기록. seal이 null이면 기본 무늬를 쓴다. */
public final class Signet {
    /** 꾸민 무늬. 아직 꾸미지 않았으면 null. */
    public Seal seal;
    /** 새긴 번호. 다시 새길 때와 수장이 바뀔 때 오른다. 이 번호와 다른 인장은 지난 인장이다. */
    public int engraving;
    /** 지금 인장을 가진 수장 사람(Person)의 id. 수장이 없으면 null. */
    public UUID holder;
    /** 새긴 날. */
    public long day;
    /** 새 인장을 아직 수장에게 건네지 않았으면 true. 수장이 접속해 있을 때 건넨다. */
    public boolean pending;
}
