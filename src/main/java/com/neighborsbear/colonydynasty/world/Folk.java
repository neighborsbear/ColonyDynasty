package com.neighborsbear.colonydynasty.world;

import java.util.List;
import java.util.Locale;

/** 이웃 사람의 일. profession은 바닐라 주민의 직업이고, 있으면 그 직업의 거래를 한다. */
public enum Folk {
    RULER("mca:guard", null),
    GUARD("mca:guard", null),
    SOLDIER("mca:guard", null),
    FARMER("minecraft:farmer", "farmer"),
    LIBRARIAN("minecraft:librarian", "librarian"),
    CLERIC("minecraft:cleric", "cleric"),
    TOOLSMITH("minecraft:toolsmith", "toolsmith"),
    WEAPONSMITH("minecraft:weaponsmith", "weaponsmith"),
    ARMORER("minecraft:armorer", "armorer"),
    FLETCHER("minecraft:fletcher", "fletcher"),
    MASON("minecraft:mason", "mason"),
    BUTCHER("minecraft:butcher", "butcher"),
    FISHERMAN("minecraft:fisherman", "fisherman"),
    SHEPHERD("minecraft:shepherd", "shepherd"),
    LEATHERWORKER("minecraft:leatherworker", "leatherworker"),
    CARTOGRAPHER("minecraft:cartographer", "cartographer"),
    /** 특산품을 사고파는 상인. */
    TRADER("minecraft:cartographer", null);

    /** 자리 순서대로의 일. 작은 마을에도 꼭 필요한 사람부터 있다. */
    private static final List<Folk> ORDER = List.of(RULER, TRADER, GUARD, FARMER, LIBRARIAN, TOOLSMITH, CLERIC, GUARD, FLETCHER, ARMORER, MASON,
            GUARD, WEAPONSMITH, BUTCHER, FISHERMAN, GUARD, SHEPHERD, LEATHERWORKER, CARTOGRAPHER, GUARD, LIBRARIAN, FARMER, GUARD, CLERIC, TOOLSMITH, GUARD, FARMER, LIBRARIAN, GUARD, MASON);

    public final String outfit;
    public final String profession;

    Folk(String outfit, String profession) {
        this.outfit = outfit;
        this.profession = profession;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Folk of(int slot) {
        return ORDER.get(slot % ORDER.size());
    }
}
