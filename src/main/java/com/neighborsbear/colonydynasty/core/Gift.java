package com.neighborsbear.colonydynasty.core;

import java.util.Locale;
import java.util.UUID;

/** 선물의 종류. 사람마다 좋아하는 것과 싫어하는 것이 하나씩 있다. */
public enum Gift {
    FLOWERS, SWEETS, JEWELS, BOOKS, MUSIC, ARMS;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** 특산품의 종류를 선물의 종류로 바꾼다. 어디에도 속하지 않으면 null. */
    public static Gift of(String kind) {
        if (kind == null) {
            return null;
        }
        return switch (kind) {
            case "food", "drink", "food_material" -> SWEETS;
            case "weapon", "tool", "armor", "metal" -> ARMS;
            case "jewel", "clothing", "decoration" -> JEWELS;
            case "scent" -> FLOWERS;
            case "music" -> MUSIC;
            case "book" -> BOOKS;
            default -> null;
        };
    }

    public static Gift favorite(UUID person) {
        return values()[Math.floorMod(person.getLeastSignificantBits(), values().length)];
    }

    public static Gift disliked(UUID person) {
        int favorite = favorite(person).ordinal();
        return values()[(favorite + 1 + Math.floorMod(person.getMostSignificantBits(), values().length - 1)) % values().length];
    }

    /** 취향에 따라 더해지는 호감도. kind는 null이어도 된다. */
    public static int taste(UUID person, Gift kind) {
        return kind == null ? 0 : kind == favorite(person) ? 8 : kind == disliked(person) ? -8 : 0;
    }
}
