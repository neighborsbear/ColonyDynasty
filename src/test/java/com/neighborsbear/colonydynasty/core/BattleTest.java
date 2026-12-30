package com.neighborsbear.colonydynasty.core;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BattleTest {
    private static Battle field(int start) {
        return new Battle(Battle.Kind.FIELD, "minecraft:overworld", 0, 64, 0, start);
    }

    @Test
    void foesGrowWithArmyByKindAndMinimumIsThree() {
        // 들판 70%, 공성 전부, 약탈 40%, 방어 50%, 최소 3명. 제한 0은 없음
        assertEquals(3, Battle.foes(Battle.Kind.FIELD, 0, 0));
        assertEquals(25, Battle.foes(Battle.Kind.FIELD, 36, 0));
        assertEquals(700, Battle.foes(Battle.Kind.FIELD, 1000, 0));
        assertEquals(36, Battle.foes(Battle.Kind.SIEGE, 36, 0));
        assertEquals(1000, Battle.foes(Battle.Kind.SIEGE, 1000, 0));
        assertEquals(14, Battle.foes(Battle.Kind.PLUNDER, 36, 0));
        assertEquals(3, Battle.foes(Battle.Kind.PLUNDER, 0, 0));
        assertEquals(3, Battle.foes(Battle.Kind.DEFEND, 0, 0));
        assertEquals(500, Battle.foes(Battle.Kind.DEFEND, 1000, 0));
    }

    @Test
    void foesCapAndHugeArmiesDoNotOverflow() {
        assertEquals(24, Battle.foes(Battle.Kind.FIELD, 1000, 24));
        assertEquals(10, Battle.foes(Battle.Kind.FIELD, 36, 10));
        assertEquals(3, Battle.foes(Battle.Kind.FIELD, -5, 0));
        assertTrue(Battle.foes(Battle.Kind.SIEGE, 1e300, 0) > 0);
        assertEquals(1_000_000, Battle.foes(Battle.Kind.SIEGE, 1e300, 0));
    }

    @Test
    void foesFallingRaiseMoraleAndTheBattleIsWon() {
        Battle battle = field(4);
        battle.reserve = 0;
        battle.out = 4;
        Random random = new Random(7);
        for (int i = 0; i < 3; i++) {
            battle.foeDown(false, random);
        }
        assertEquals(1, battle.out);
        assertFalse(battle.won());
        battle.foeDown(false, random);
        assertTrue(battle.won());
    }

    @Test
    void lowMoraleBreaksTheEnemy() {
        Battle battle = field(10);
        battle.reserve = 6;
        battle.out = 4;
        battle.morale = 25;
        assertFalse(battle.won());
        battle.morale = 19;
        assertTrue(battle.broken());
        assertTrue(battle.won());
    }

    @Test
    void leaderFallingWinsAFieldBattleUnlessHeirTakesOver() {
        Battle battle = field(4);
        battle.reserve = 2;
        battle.out = 1;
        // 후계자가 있으면 이어진다
        Random heir = new Random() {
            @Override
            public int nextInt(int bound) {
                return 0;
            }
        };
        assertTrue(battle.foeDown(true, heir));
        assertTrue(battle.heirUsed);
        assertEquals(Battle.Leader.UP, battle.leader);
        assertFalse(battle.won());
        // 후계자를 이미 썼으면 우두머리가 죽은 것이다
        battle.out = 1;
        assertFalse(battle.foeDown(true, heir));
        assertEquals(Battle.Leader.GONE, battle.leader);
        assertTrue(battle.won());
    }

    @Test
    void defendHasNoLeaderToWinWith() {
        Battle battle = new Battle(Battle.Kind.DEFEND, "minecraft:overworld", 0, 64, 0, 3);
        battle.reserve = 2;
        battle.out = 1;
        assertFalse(battle.hasLeader());
        assertFalse(battle.won());
    }

    @Test
    void lostWhenRetreatingOrWhenPlayerFallsWithNoOneStanding() {
        Battle battle = field(4);
        assertFalse(battle.lost(true));
        // 플레이어가 쓰러졌는데 서 있는 병사가 없다
        assertTrue(battle.lost(false));
        battle.order = Battle.Order.RETREAT;
        assertTrue(battle.lost(true));
        battle.order = Battle.Order.ATTACK;
        battle.troops.add(new Battle.Troop("c", 1, null, "a", 5, 5));
        assertFalse(battle.lost(false));
        battle.troops.get(0).state = Battle.State.HURT;
        assertTrue(battle.lost(false));
    }

    @Test
    void scoreFollowsKindAndRetreatHalvesTheLoss() {
        assertEquals(35, Battle.score(Battle.Kind.FIELD, true, false));
        assertEquals(-35, Battle.score(Battle.Kind.FIELD, false, false));
        assertEquals(War.END, Battle.score(Battle.Kind.SIEGE, true, false));
        assertEquals(-45, Battle.score(Battle.Kind.SIEGE, false, false));
        assertEquals(15, Battle.score(Battle.Kind.PLUNDER, true, false));
        assertEquals(20, Battle.score(Battle.Kind.DEFEND, true, false));
        assertEquals(-17, Battle.score(Battle.Kind.FIELD, false, true));
    }

    @Test
    void survivalGrowsWithAbilityAndStaysInRange() {
        double low = Battle.survival(0, 0, false, false);
        double mid = Battle.survival(20, 20, false, false);
        double high = Battle.survival(100, 100, true, false);
        assertTrue(low >= 0.35 && low <= 0.9);
        assertTrue(mid >= low);
        assertEquals(0.9, high, 1e-9);
        assertTrue(Battle.survival(10, 10, true, false) > Battle.survival(10, 10, false, false));
    }

    @Test
    void aMedicRaisesSurvivalUpToNinetyFivePercent() {
        assertEquals(Battle.survival(10, 10, false, false) + 0.15, Battle.survival(10, 10, false, true), 1e-9);
        assertEquals(0.95, Battle.survival(100, 100, true, true), 1e-9);
    }

    @Test
    void resumeBringsTheFieldBackToTheStart() {
        Battle battle = field(10);
        battle.reserve = 4;
        battle.out = 6;
        battle.troops.add(new Battle.Troop("c", 1, null, "a", 5, 5));
        battle.troops.add(new Battle.Troop("c", 2, null, "b", 5, 5));
        battle.troops.get(0).state = Battle.State.OUT;
        battle.troops.get(1).state = Battle.State.HURT;
        battle.resume();
        assertEquals(0, battle.out);
        assertEquals(10, battle.reserve);
        assertEquals(Battle.State.READY, battle.troops.get(0).state);
        assertEquals(Battle.State.HURT, battle.troops.get(1).state);
    }

    /** 항복 확률은 사기와 입장에 따라 0.02에서 0.9 사이이고, 사기가 높을수록 낮다. */
    @Test
    void yieldIsMonotonicAndInRange() {
        // 사기만 바꿔 본다. 사기가 낮을수록 잘 항복한다
        double high = Battle.yield(100, 0.5, 50);
        double low = Battle.yield(0, 0.5, 50);
        org.junit.jupiter.api.Assertions.assertTrue(high >= 0.02 && high <= 0.9, "high out of range " + high);
        org.junit.jupiter.api.Assertions.assertTrue(low >= 0.02 && low <= 0.9, "low out of range " + low);
        org.junit.jupiter.api.Assertions.assertTrue(low > high, "low morale should yield more");
    }

    /** 탈출 확률은 0.15에서 0.75 사이이고, 힘과 지혜와 재치가 높을수록 커진다. */
    @Test
    void escapeIsMonotonicAndInRange() {
        double weak = Battle.escape(0, 0, 0);
        double strong = Battle.escape(100, 100, 100);
        org.junit.jupiter.api.Assertions.assertTrue(weak >= 0.15 && weak <= 0.75, "weak out of range " + weak);
        org.junit.jupiter.api.Assertions.assertTrue(strong >= 0.15 && strong <= 0.75, "strong out of range " + strong);
        org.junit.jupiter.api.Assertions.assertTrue(strong > weak, "stronger should escape more");
    }

    /** 구조 확률은 0에서 0.6 사이다. */
    @Test
    void rescueIsInRange() {
        double none = Battle.rescue(0, 0, 0);
        double many = Battle.rescue(20, 100, 100);
        org.junit.jupiter.api.Assertions.assertTrue(none >= 0 && none <= 0.6, "none out of range " + none);
        org.junit.jupiter.api.Assertions.assertTrue(many >= 0 && many <= 0.6, "many out of range " + many);
    }
}
