package com.neighborsbear.colonydynasty.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** 플레이어 한 명의 비밀 의뢰. 길드의 부탁과는 따로이고 명성과도 관계없다. */
public final class Secret {
    /** 다음 의뢰까지 쉬는 날. */
    public static final int REST = 20;
    public static final int REST_GRAVE = 40;
    /** 맡은 뒤 기다려 주는 날. */
    public static final int WAIT = 5;
    public static final int WAIT_GRAVE = 10;
    /** 건넨 정보의 결과가 나오기까지의 날. */
    public static final int LATER = 3;
    /** 정보를 이만큼 건넨 사람에게만 위험한 일을 맡긴다. */
    public static final int TRUSTED = 2;
    /** 들킨 뒤 그 마을의 길드가 받아 주지 않는 날. */
    public static final int SHUT = 10;

    public enum Motive {
        RIVAL, HEIR, FAMILY;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Motive byKey(String key) {
            for (Motive motive : values()) {
                if (motive.key().equals(key)) {
                    return motive;
                }
            }
            return RIVAL;
        }
    }

    /** 지금 듣거나 맡은 의뢰 하나. */
    public static final class Quest {
        /** 정보를 구하는 일이 아니라 직접 해치는 일인지. */
        public boolean grave;
        public Motive motive = Motive.RIVAL;
        /** 의뢰를 전하는 사람과 만나는 곳. */
        public UUID contact;
        public UUID host;
        public int x;
        public int y;
        public int z;
        /** 대상이 사는 마을과 그 사람. 자리에 다른 사람이 오면 의뢰는 끝난다. */
        public UUID land;
        public UUID target;
        public int slot;
        /** 처음 나타난 날, 맡았으면 맡은 날. */
        public long day;
        public boolean taken;
        /** 사진 대신 눈으로 보아 두었는지. */
        public boolean seen;
        /** 부탁받은 일이 끝났는지. */
        public boolean done;
        /** 대상에게 알려 주었는지. */
        public boolean warned;
        /** 경비병의 눈에 띈 횟수. */
        public int noticed;

        public boolean over(long today) {
            return taken ? today - day >= (grave ? WAIT_GRAVE : WAIT) : today > day;
        }
    }

    /** 며칠 뒤에 나올 결과. */
    public record Later(long day, Motive motive, UUID land, UUID target, int slot) {
    }

    public Quest quest;
    /** 이 날부터 새로 듣는다. */
    public long next;
    public long nextGrave;
    /** 끝까지 해 준 정보 의뢰의 수. */
    public int told;
    /** 의뢰를 전하던 사람. */
    public UUID contact;
    /** 들킨 적이 있으면 위험한 일은 다시 맡기지 않는다. */
    public boolean exposed;
    public final List<Later> later = new ArrayList<>();
    /** 마을마다 처음 간 날. */
    public final Map<UUID, Long> met = new HashMap<>();
    /** 길드가 받아 주지 않는 마을과 그 마지막 날. */
    public final Map<UUID, Long> shut = new HashMap<>();

    /** 그날 밤에 의뢰인이 나오는지. 같은 밤에는 답이 같다. */
    public static boolean tonight(UUID player, long day, boolean rain) {
        return roll(player, day, 1).nextDouble() < (rain ? 0.25 : 0.125);
    }

    /** 나온다면 위험한 일을 맡기는지. */
    public boolean grave(UUID player, long day) {
        return told >= TRUSTED && !exposed && contact != null && day >= nextGrave && roll(player, day, 2).nextInt(20) == 0;
    }

    public static Random roll(UUID player, long day, int salt) {
        return new Random((player.getLeastSignificantBits() ^ player.getMostSignificantBits() + day * 7919 + salt) * 0x9E3779B97F4A7C15L);
    }

    /** 거짓말이 통할 확률. */
    public static double bluff(int wit) {
        return Math.max(0.15, Math.min(0.9, 0.2 + wit / 120.0));
    }

    /** 맡은 일을 끝냈다. */
    public void close(long today) {
        next = Math.max(next, today + REST);
        if (quest != null && quest.grave) {
            nextGrave = today + REST_GRAVE;
        }
        quest = null;
    }
}
