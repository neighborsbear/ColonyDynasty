package com.neighborsbear.colonydynasty.core;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/** 이 모드에 든 화폐 네 벌. 지역마다 그 가운데 하나를 쓴다. */
public enum Mint {
    /** 10씩 올라간다. */
    RUDEN(10, 10, 10, 10),
    /** 옛 유럽의 돈처럼 제멋대로 올라간다. */
    SEPTIM(5, 12, 20, 5),
    /** 12씩 올라간다. */
    GROVA(6, 12, 12, 12),
    /** 이것도 제멋대로다. */
    JAHAL(10, 6, 25, 8);

    /** 동전 하나의 값. 금괴 하나를 1000으로 센다. {@link Coin}의 차례와 같다. */
    private final int[] worth;

    /**
     * @param copper   동화 하나의 값
     * @param silver   은화 하나가 동화 몇 닢인지
     * @param gold     금화 하나가 은화 몇 닢인지
     * @param platinum 백금화 하나가 금화 몇 닢인지
     */
    Mint(int copper, int silver, int gold, int platinum) {
        worth = new int[]{copper, copper * silver, copper * silver * gold, copper * silver * gold * platinum};
    }

    public int worth(Coin coin) {
        return worth[coin.ordinal()];
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** 동전 아이템의 이름. */
    public String item(Coin coin) {
        return key() + "_" + coin.key();
    }

    /** 설정에 적는 한 줄. 거기서는 금괴 하나를 100으로 센다. */
    public String line() {
        return key() + " = " + Arrays.stream(Coin.values()).map(coin -> "colonydynasty:" + item(coin) + " " + number(worth(coin))).collect(Collectors.joining(", "));
    }

    private static String number(int value) {
        return value % 10 == 0 ? String.valueOf(value / 10) : String.valueOf(value / 10.0);
    }
}
