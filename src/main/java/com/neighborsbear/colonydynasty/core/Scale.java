package com.neighborsbear.colonydynasty.core;

import java.util.Locale;
import java.util.random.RandomGenerator;

/** 이웃의 규모. 가까운 곳에는 작은 마을만 있고, 제국은 멀리에만 있다. */
public enum Scale {
    HAMLET(20, 5, 7, 0.10),
    TOWN(60, 8, 11, 0.13),
    CITY(150, 11, 16, 0.16),
    REALM(400, 15, 22, 0.18),
    EMPIRE(1200, 20, 30, 0.20);

    /** 다음 규모. 제국이면 그대로다. */
    public Scale next() {
        return ordinal() + 1 < values().length ? values()[ordinal() + 1] : this;
    }

    /** 살 수 있는 최대 인구. */
    public final int people;
    /** 다 자랐을 때의 건물 수. */
    public final int buildings;
    /** 플레이어가 가까이 있을 때 실제로 돌아다니는 사람 수. */
    public final int visible;
    /** 인구에 대한 군사의 몫. */
    public final double levy;

    Scale(int people, int buildings, int visible, double levy) {
        this.people = people;
        this.buildings = buildings;
        this.visible = visible;
        this.levy = levy;
    }

    /**
     * 거리에 따라 규모를 고른다.
     *
     * @param distance 월드 스폰과 플레이어 정착지 가운데 가까운 쪽까지의 칸 수
     * @param safe     이 안에는 작은 마을만 있다
     */
    public static Scale roll(double distance, double safe, RandomGenerator random) {
        double far = safe <= 0 ? 6 : distance / safe;
        double roll = random.nextDouble();
        if (far < 1) {
            return roll < 0.75 ? HAMLET : TOWN;
        }
        if (far < 2.5) {
            return roll < 0.40 ? HAMLET : roll < 0.75 ? TOWN : roll < 0.95 ? CITY : REALM;
        }
        if (far < 4.5) {
            return roll < 0.30 ? HAMLET : roll < 0.58 ? TOWN : roll < 0.82 ? CITY : roll < 0.97 ? REALM : EMPIRE;
        }
        return roll < 0.25 ? HAMLET : roll < 0.48 ? TOWN : roll < 0.70 ? CITY : roll < 0.90 ? REALM : EMPIRE;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Scale byKey(String key) {
        for (Scale scale : values()) {
            if (scale.key().equals(key)) {
                return scale;
            }
        }
        return HAMLET;
    }
}
