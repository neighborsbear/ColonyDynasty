package com.neighborsbear.colonydynasty.core;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/** 이 모드에 든 화폐 네 벌. 지역마다 그 가운데 하나를 쓴다. */
public enum Mint {
    RUDEN(1), TALOS(1.2), TORGEN(0.8), SAHAR(1.5);

    /** 동화 한 닢의 값. 금괴 하나를 100으로 센다. */
    public final double worth;

    Mint(double worth) {
        this.worth = worth;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** 동전 아이템의 이름. */
    public String item(Coin coin) {
        return key() + "_" + coin.key();
    }

    /** 설정에 적는 한 줄. */
    public String line() {
        return key() + " = " + Arrays.stream(Coin.values()).map(coin -> "colonydynasty:" + item(coin) + " " + number(worth * coin.pieces)).collect(Collectors.joining(", "));
    }

    private static String number(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }
}
