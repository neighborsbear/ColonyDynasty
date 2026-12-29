package com.neighborsbear.colonydynasty.core;

import java.util.Locale;

/** 화폐 한 벌에 드는 동전. 어느 화폐든 네 닢이 있고, 이름과 모양은 {@link Mint}마다 다르다. */
public enum Coin {
    COPPER(1), SILVER(10), GOLD(100), PLATINUM(1000);

    /** 동화 몇 닢의 값인지. */
    public final int pieces;

    Coin(int pieces) {
        this.pieces = pieces;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * 환전할 때 내는 것.
     *
     * @param pieces 내는 개수
     * @param change 거스름(값)
     */
    public record Swap(long pieces, long change) {
    }

    /** 하나의 값이 to인 것을 count개 받는 데 드는 값. 수수료는 끝자리를 올린다. */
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
