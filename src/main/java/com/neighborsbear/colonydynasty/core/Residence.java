package com.neighborsbear.colonydynasty.core;

import java.util.Locale;
import java.util.UUID;

/** NPC가 다스리는 이웃에서 주민으로 사는 플레이어. 아무것도 더 하지 않고 이대로 살아도 된다. */
public final class Residence {
    /** 평판이 쌓이면 차례로 열리는 자리. */
    public enum Place {
        WORKER(0, 2), RESIDENT(30, 3), OFFICER(90, 5), NOBLE(180, 8);

        /** 필요한 평판. */
        public final int standing;
        /** 하루 일의 삯(에메랄드). */
        public final int wage;

        Place(int standing, int wage) {
            this.standing = standing;
            this.wage = wage;
        }

        public static Place of(int standing) {
            Place result = WORKER;
            for (Place place : values()) {
                if (standing >= place.standing) {
                    result = place;
                }
            }
            return result;
        }

        public Place next() {
            return ordinal() + 1 < values().length ? values()[ordinal() + 1] : null;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public final UUID land;
    public int standing;
    /** 오늘의 일. 끝냈거나 아직 받지 않았으면 null. */
    public Errand errand;
    public int progress;
    /** 마지막으로 일을 끝낸 날. */
    public long worked = -1;
    public final long since;

    public Residence(UUID land, long since) {
        this.land = land;
        this.since = since;
    }

    public Place place() {
        return Place.of(standing);
    }

    /** 일을 끝낸다. 자리가 올랐으면 새 자리, 아니면 null. */
    public Place finish(long day) {
        Place before = place();
        standing += 6;
        worked = day;
        errand = null;
        progress = 0;
        return place() == before ? null : place();
    }

    /**
     * 다른 플레이어가 맡은 사람을 암살하는 일이 잘될 확률.
     *
     * @param guard 노려진 사람이 왕일 때 그 첩보관이 막아 주는 정도(0~0.5)
     */
    public static double murder(int wit, int targetWit, double guard) {
        return Math.max(0.05, Math.min(0.7, 0.35 + (wit - targetWit) / 200.0 - guard));
    }

    /**
     * 통치자를 암살하는 일이 잘될 확률.
     *
     * @param wit      플레이어가 맡은 사람의 기지(1~100)
     * @param opinion  통치자가 플레이어를 믿는 정도
     * @param guards   이웃의 규모(0~4). 클수록 지키는 사람이 많다
     */
    public static double plot(int wit, int opinion, Place place, int guards) {
        return Math.max(0.05, Math.min(0.85, 0.25 + wit / 250.0 + opinion / 500.0 + 0.06 * place.ordinal() - 0.09 * guards));
    }
}
