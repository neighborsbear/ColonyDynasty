package com.neighborsbear.colonydynasty.core;

import java.util.Locale;
import java.util.UUID;

/** 두 플레이어의 전쟁. 걸 것을 정해 신청하고, 상대가 받아들여야 시작된다. war의 점수는 신청한 쪽에서 본 것이다. */
public final class Rivalry {
    /** 진 쪽이 내놓는 것. */
    public enum Stake {
        /** 양쪽이 미리 낸 금괴를 이긴 쪽이 모두 갖는다. */
        GOLD,
        /** 진 쪽이 다스리던 이웃 하나가 넘어간다. */
        LAND,
        /** 진 쪽의 국가가 이긴 쪽의 국가에 들어간다. */
        NATION;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Stake byKey(String key) {
            for (Stake stake : values()) {
                if (stake.key().equals(key)) {
                    return stake;
                }
            }
            return GOLD;
        }
    }

    public enum State {
        ASKED, WAR, TRUCE
    }

    /** 금괴를 걸 때 한쪽이 내는 수. */
    public static final int GOLD = 32;
    /** 다른 편 사람을 직접 쓰러뜨렸을 때 기우는 점수. */
    public static final int DUEL = 10;

    public UUID attacker;
    public UUID defender;
    public final Stake stake;
    public State state = State.ASKED;
    public War war = new War(War.Cause.NONE, false);
    /** 화평을 청한 쪽. 없으면 null. */
    public UUID peace;
    /** 이 날까지는 다시 싸우지 못한다. */
    public long until;
    /** 전장의 싸움. 공격한 쪽(attacker)과 방어한 쪽(defender)의 것이다. 싸우는 동안만 있다. */
    public Battle attackerBattle;
    public Battle defenderBattle;
    /** 응한 사람이 싸움터에서 멀어 옮겨졌을 때 있던 자리. 싸움이 끝나면 한 번 돌아갈 수 있다. 없으면 null. */
    public Home home;
    /** 싸움을 걸며 부른 자리. 저장하지 않는다. 없으면 null. */
    public Call call;
    /** 한쪽이 접속을 끊은 틱. 저장하지 않는다. 없으면 PRESENT. */
    public long absentAt = PRESENT;
    public static final long PRESENT = Long.MIN_VALUE;

    /** 있던 자리: 옮겨진 사람, 차원, x, y, z. */
    public record Home(UUID player, String dimension, int x, int y, int z) {
    }

    /** 싸움을 걸며 누른 자리: 건 사람, 차원, x, y, z, 끝나는 게임 틱. */
    public record Call(UUID caller, String dimension, int x, int y, int z, long until) {
    }

    public Rivalry(UUID attacker, UUID defender, Stake stake) {
        this.attacker = attacker;
        this.defender = defender;
        this.stake = stake;
    }

    public boolean has(UUID player) {
        return attacker.equals(player) || defender.equals(player);
    }

    public UUID other(UUID player) {
        return attacker.equals(player) ? defender : attacker;
    }

    /** 이 플레이어가 보는 점수. */
    public int score(UUID player) {
        return attacker.equals(player) ? war.score : -war.score;
    }

    /** winner 쪽으로 점수를 기울인다. */
    public void tilt(UUID winner, int amount) {
        war.score = Math.max(-War.END, Math.min(War.END, war.score + (attacker.equals(winner) ? amount : -amount)));
    }

    /** 플레이어 본인의 싸움. 없으면 null. */
    public Battle battleOf(UUID player) {
        return attacker.equals(player) ? attackerBattle : defender.equals(player) ? defenderBattle : null;
    }

    /** 이긴 쪽. 아직 끝나지 않았으면 null. */
    public UUID winner() {
        return war.score >= War.END ? attacker : war.score <= -War.END ? defender : null;
    }
}
