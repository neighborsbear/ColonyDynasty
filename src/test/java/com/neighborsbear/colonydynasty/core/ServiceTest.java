package com.neighborsbear.colonydynasty.core;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServiceTest {
    @Test
    void volunteerChanceRisesWithHappinessAndJumpsAtSeven() {
        assertEquals(0.1, Service.volunteerChance(0), 1e-9);
        assertEquals(0.35, Service.volunteerChance(5), 1e-9);
        assertEquals(0.445, Service.volunteerChance(6.9), 1e-9);
        // 7 이상이면 0.1을 더한다
        assertEquals(0.55, Service.volunteerChance(7), 1e-9);
        assertEquals(0.7, Service.volunteerChance(10), 1e-9);
        assertEquals(0.7, Service.volunteerChance(99), 1e-9);
    }

    @Test
    void sameDayGivesTheSameAnswer() {
        UUID person = UUID.randomUUID();
        for (long day = 0; day < 50; day++) {
            boolean first = Service.volunteers(person, day, 6);
            assertEquals(first, Service.volunteers(person, day, 6), "The answer changed within a day");
        }
    }

    @Test
    void rollsStayBetweenZeroAndOne() {
        UUID person = UUID.randomUUID();
        for (long day = 0; day < 1000; day++) {
            double draw = Service.draw(person, day);
            assertTrue(draw >= 0 && draw < 1, "Out of range: " + draw);
        }
    }

    @Test
    void aboutOneInTenAdultsStepForwardAtTheLowestHappiness() {
        int yes = 0;
        for (int i = 0; i < 2000; i++) {
            if (Service.volunteers(UUID.randomUUID(), 3, 0)) {
                yes++;
            }
        }
        // 확률은 0.1이므로 2000명 가운데 대략 200명 안팎이어야 한다
        assertTrue(yes > 120 && yes < 280, "Chance off: " + yes);
    }

    @Test
    void scalesFollowTheOriginAndTheHappiness() {
        assertEquals(1.0, Service.healthScale(Battle.Origin.GUARD, 0, true), 1e-9);
        assertEquals(1.0, Service.damageScale(Battle.Origin.GUARD, 0, false), 1e-9);
        // 징집병은 피해만 0.7배다. 체력은 그대로다
        assertEquals(0.7, Service.damageScale(Battle.Origin.LEVY, 10, true), 1e-9);
        assertEquals(1.0, Service.healthScale(Battle.Origin.LEVY, 10, true), 1e-9);
        // 지원병은 행복 5에서 1.0, 10에서 1.15, 돈을 못 받으면 0.85다
        assertEquals(1.0, Service.volunteerScale(5, true), 1e-9);
        assertEquals(1.15, Service.volunteerScale(10, true), 1e-9);
        assertEquals(0.85, Service.volunteerScale(10, false), 1e-9);
        assertEquals(0.85, Service.damageScale(Battle.Origin.VOLUNTEER, 10, false), 1e-9);
    }

    @Test
    void volunteersPayOneGoldForEveryFourRoundedUp() {
        assertEquals(0, Service.levyGold(0));
        assertEquals(1, Service.levyGold(1));
        assertEquals(1, Service.levyGold(4));
        assertEquals(2, Service.levyGold(5));
        // 금이 모자라면 넷마다 하나씩 있는 만큼만 받는다
        assertEquals(4, Service.paidVolunteers(1, 9));
        assertEquals(5, Service.paidVolunteers(9, 5));
        assertEquals(0, Service.paidVolunteers(0, 5));
    }

    @Test
    void taxesScaleTheDueAndRound() {
        assertEquals(6, Service.tax(10, Levy.LOW));
        assertEquals(10, Service.tax(10, Levy.NORMAL));
        assertEquals(15, Service.tax(10, Levy.HIGH));
        assertEquals(0, Service.tax(0, Levy.HIGH));
    }

    @Test
    void draftedPeopleFeelTheWholeMobilization() {
        assertEquals(-1, Service.draftMood(true, false, false), 1e-9);
        assertEquals(-1.5, Service.draftMood(true, true, true), 1e-9);
        assertEquals(-0.3, Service.draftMood(false, false, true), 1e-9);
        assertEquals(0, Service.draftMood(false, false, false), 1e-9);
    }

    @Test
    void lightTaxAddsHalfALoyaltyPointAHeavyOneTakesOneAway() {
        int light = 0;
        for (long day = 0; day < 10; day++) {
            light += Levy.LOW.loyalty(day);
        }
        assertEquals(5, light);
        assertEquals(0, Levy.NORMAL.loyalty(3));
        assertEquals(-1, Levy.HIGH.loyalty(3));
    }

    @Test
    void policyWaitsThreeDaysAfterAChange() {
        Policy policy = Policy.DEFAULT.withConscription(Conscription.UNIVERSAL, 10);
        assertFalse(Policy.ready(policy.conscriptDay(), 12));
        assertEquals(1, Policy.left(policy.conscriptDay(), 12));
        assertTrue(Policy.ready(policy.conscriptDay(), 13));
        assertEquals(0, Policy.left(policy.conscriptDay(), 13));
        assertTrue(Policy.ready(Policy.DEFAULT.conscriptDay(), 0));
        assertEquals(Conscription.UNIVERSAL, policy.conscription());
        assertEquals(Levy.NORMAL, policy.tax());
        assertEquals(Conscription.LEVY, Conscription.byKey("nothing"));
        assertEquals(Levy.HIGH, Levy.byKey("high"));
    }
}
