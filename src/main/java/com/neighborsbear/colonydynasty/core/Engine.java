package com.neighborsbear.colonydynasty.core;

import java.util.Locale;

/** 공성 무기의 종류. 크기, 미는 사람 수, 내구도, 값을 가진다. 마인크래프트와 상관없는 숫자만 다룬다. */
public enum Engine {
    /** 파성추: 문과 벽을 친다. */
    RAM(2.2, 2.0, 2, 120, 24, 0, 8),
    /** 투석기: 목표에 돌을 던진다. */
    CATAPULT(2.2, 2.2, 3, 80, 24, 8, 4),
    /** 공성탑: 올라가는 길이 된다. */
    TOWER(2.8, 6.0, 4, 200, 48, 0, 4),
    /** 사다리: 올라가는 길이 된다. 단단하지 않다. */
    LADDER(1.0, 5.0, 1, 30, 6, 0, 0);

    /** 너비와 높이(칸). */
    public final double width;
    public final double height;
    /** 필요한 미는 사람 수. */
    public final int pushers;
    /** 내구도. */
    public final int durability;
    /** 값: 통나무, 끈, 철괴 수. 통나무는 minecraft:logs 태그 아무거나다. */
    public final int logs;
    public final int string;
    public final int iron;

    Engine(double width, double height, int pushers, int durability, int logs, int string, int iron) {
        this.width = width;
        this.height = height;
        this.pushers = pushers;
        this.durability = durability;
        this.logs = logs;
        this.string = string;
        this.iron = iron;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Engine byKey(String key) {
        for (Engine engine : values()) {
            if (engine.key().equals(key)) {
                return engine;
            }
        }
        return null;
    }

    /** 내구도 비율(0~1)을 0~100 정수로. 범위 밖이면 잘라낸다. */
    public static int percent(int health, int max) {
        if (max <= 0) {
            return 0;
        }
        return (int) Math.max(0, Math.min(100, Math.round(100.0 * health / max)));
    }
}
