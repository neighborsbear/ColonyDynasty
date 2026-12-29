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
    TRADER("minecraft:cartographer", null),
    /** 모험가 길드의 접수원. */
    CLERK("minecraft:librarian", null),
    /** 마을을 떠도는 모험가. 자리가 없다. */
    ADVENTURER("mca:archer", null),
    /** 마구간의 말 상인. */
    WRANGLER("minecraft:leatherworker", null),
    /** 항구의 배 상인. */
    SHIPWRIGHT("minecraft:fisherman", null),
    /** 환전소의 환전상. */
    BANKER("minecraft:cartographer", null);

    /** 접수원의 자리. 마을이 아무리 커도 보통 사람의 자리와 겹치지 않는다. */
    public static final int DESK = 39;
    /** 무슨 일이 있은 뒤 며칠 동안 더 서는 경비병의 자리. */
    public static final int WATCH = 38;

    /** 말 상인의 자리. */
    public static final int YARD = 37;

    /** 배 상인의 자리. 항구의 판매대 뒤에 선다. */
    public static final int BERTH = 35;

    /** 환전상의 자리. */
    public static final int TILL = 36;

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
        return slot == DESK ? CLERK : slot == WATCH ? GUARD : slot == YARD ? WRANGLER : slot == BERTH ? SHIPWRIGHT : slot == TILL ? BANKER : ORDER.get(slot % ORDER.size());
    }
}
