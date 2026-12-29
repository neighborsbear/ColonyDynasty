package com.neighborsbear.colonydynasty.core;

/** 입양한 아이가 가문을 이을 수 있는지. 후계자로 직접 지명하는 것은 NEVER가 아니면 언제나 된다. */
public enum Adoption {
    /** 잇지 못한다. */
    NEVER,
    /** 핏줄이 모두 끊겼을 때 잇는다. */
    LAST,
    /** 친자식과 똑같이 잇는다. */
    EQUAL
}
