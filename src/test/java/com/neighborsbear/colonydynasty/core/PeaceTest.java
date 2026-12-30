package com.neighborsbear.colonydynasty.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PeaceTest {
    private static Peace.Terms none(int truce) {
        return new Peace.Terms(0, List.of(), false, 0, List.of(), false, 0, 0, false, false, truce);
    }

    @Test
    void equalPowerAndNoScoreAcceptsPeaceWithoutConditions() {
        assertTrue(Peace.balance(none(10), 0, 100, 100) >= 0);
        assertTrue(Peace.balance(none(20), 0, 100, 100) >= 0);
        assertTrue(Peace.balance(none(40), 0, 100, 100) < 0);
        assertEquals(0.0, Peace.lead(0, 100, 100));
    }

    @Test
    void demandsLowerTheBalanceAndGiftsRaiseIt() {
        double plain = Peace.balance(none(10), 0, 100, 100);
        Peace.Terms more = new Peace.Terms(10, List.of(1), false, 0, List.of(), false, 0, 0, false, false, 10);
        assertTrue(Peace.balance(more, 0, 100, 100) < plain);
        Peace.Terms gift = new Peace.Terms(0, List.of(), false, 10, List.of(), false, 0, 0, false, false, 10);
        assertTrue(Peace.balance(gift, 0, 100, 100) > plain);
        // 금을 많이 달라고 할수록 받아들이기 어렵다
        for (int gold = 0; gold < 50; gold++) {
            Peace.Terms a = new Peace.Terms(gold, List.of(), false, 0, List.of(), false, 0, 0, false, false, 10);
            Peace.Terms b = new Peace.Terms(gold + 1, List.of(), false, 0, List.of(), false, 0, 0, false, false, 10);
            assertTrue(Peace.balance(b, 0, 100, 100) < Peace.balance(a, 0, 100, 100));
        }
    }

    @Test
    void strongerSideAndHigherScoreAcceptMore() {
        Peace.Terms demand = new Peace.Terms(20, List.of(0, 1), true, 0, List.of(), false, 0, 0, false, false, 10);
        assertTrue(Peace.balance(demand, 0, 100, 100) < 0);
        assertTrue(Peace.balance(demand, 60, 100, 100) > Peace.balance(demand, 0, 100, 100));
        assertEquals(100 + Peace.LEAD, Peace.lead(100, 1000, 1), 1e-9);
        assertEquals(-100 - Peace.LEAD, Peace.lead(-100, 1, 1000), 1e-9);
    }

    @Test
    void shortGoldIsEnoughToMakeTheBalanceNonNegative() {
        Peace.Terms demand = new Peace.Terms(12, List.of(), false, 0, List.of(), false, 0, 0, false, false, 10);
        double balance = Peace.balance(demand, 0, 100, 100);
        assertTrue(balance < 0);
        int more = Peace.shortGold(balance);
        Peace.Terms paid = new Peace.Terms(12, List.of(), false, more, List.of(), false, 0, 0, false, false, 10);
        assertTrue(Peace.balance(paid, 0, 100, 100) >= 0);
        assertEquals(0, Peace.shortGold(0.5));
    }

    @Test
    void valuesFollowTheAgreedNumbers() {
        assertEquals(18 + 8 * 3, Peace.land(3), 1e-9);
        assertEquals(-5, Peace.truce(40), 1e-9);
        assertEquals(5, Peace.truce(10), 1e-9);
        assertEquals(3 + 45 / 15, Peace.tribute(45));
        assertEquals(3, Peace.tribute(0));
        assertEquals(256, Peace.ransomCap(100000));
        assertEquals(128, Peace.plunderGold(100000));
        assertEquals(6, Peace.plunderGold(0));
    }
}
