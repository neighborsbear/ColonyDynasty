package com.neighborsbear.colonydynasty.core;

import java.util.Locale;

/** 이 모드의 화폐. 값은 동화를 1로 센다. 금화 하나가 금괴 하나와 같은 값이다. */
public enum Coin {
    COPPER(1), SILVER(10), GOLD(100), PLATINUM(1000);

    public final int value;

    Coin(int value) {
        this.value = value;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** 아이템의 이름. */
    public String item() {
        return key() + "_coin";
    }

    /** 이 값을 가장 적은 닢으로 나눈 수. 순서는 {@link #values()}와 같다. */
    public static long[] split(long amount) {
        long[] counts = new long[values().length];
        for (int i = counts.length - 1; i >= 0; i--) {
            counts[i] = amount / values()[i].value;
            amount %= values()[i].value;
        }
        return counts;
    }

    /**
     * 환전할 때 내는 것.
     *
     * @param pieces 내는 개수
     * @param change 거스름(동화)
     */
    public record Swap(long pieces, long change) {
    }

    /** 하나의 값이 to인 것을 count개 받는 데 드는 값(동화). 수수료는 끝자리를 올린다. */
    public static long cost(long to, long count, int fee) {
        return (to * count * (100 + fee) + 99) / 100;
    }

    /** 하나의 값이 from인 것을 내고 to인 것을 count개 받는다. */
    public static Swap swap(long from, long to, long count, int fee) {
        long cost = cost(to, count, fee);
        long pieces = (cost + from - 1) / from;
        return new Swap(pieces, pieces * from - cost);
    }

    /** from을 have개 가지고 to를 몇 개까지 받을 수 있는지. */
    public static long most(long from, long have, long to, int fee) {
        long count = from * have * 100 / (to * (100 + fee));
        while (count > 0 && swap(from, to, count, fee).pieces > have) {
            count--;
        }
        return count;
    }
}
