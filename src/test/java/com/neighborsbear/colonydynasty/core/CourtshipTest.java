package com.neighborsbear.colonydynasty.core;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CourtshipTest {
    private final DynastyState state = new DynastyState();

    private static Genome genome() {
        return new Genome(new int[]{40, 40, 40, 40}, new int[4]);
    }

    private Person wild(String name, boolean female, boolean adult) {
        Person person = state.addWild(UUID.randomUUID(), name, female, false, genome());
        person.colony = "c";
        person.adult = adult;
        return person;
    }

    @Test
    void datingIgnoresAgeAndGender() {
        Person adult = wild("a", false, true), child = wild("c", true, false), other = wild("b", false, true);
        assertTrue(Courtship.canDate(adult, child, false));
        assertTrue(Courtship.canDate(child, other, false));
        state.date(adult, child);
        assertEquals(Courtship.Stage.DATING, Courtship.stage(adult, child));
        assertTrue(adult.past.isEmpty() && child.past.isEmpty());
    }

    @Test
    void engagementNeedsAChild() {
        Person a = wild("a", false, true), b = wild("b", true, true), kid = wild("k", true, false);
        assertFalse(Courtship.canEngage(a, b, false));
        assertTrue(Courtship.canEngage(a, kid, false));
        assertTrue(Courtship.canEngage(kid, wild("k2", false, false), false));
    }

    @Test
    void marriageNeedsAdults() {
        Person a = wild("a", false, true), kid = wild("k", true, false), b = wild("b", true, true);
        assertFalse(Courtship.canMarry(a, kid, false));
        assertTrue(Courtship.canMarry(a, b, false));
    }

    @Test
    void directKinCannotDateOrEngage() {
        Person parent = wild("p", false, true), child = wild("k", true, false);
        assertFalse(Courtship.canDate(parent, child, true));
        assertFalse(Courtship.canEngage(parent, child, true));
    }

    @Test
    void breakingOffLeavesNoRecord() {
        Person a = wild("a", false, true), kid = wild("k", true, false);
        state.date(a, kid);
        state.engage(a, kid);
        assertEquals(Courtship.Stage.ENGAGED, Courtship.stage(a, kid));
        assertFalse(a.dating.contains(kid.id), "Engagement should replace dating");
        state.breakOff(a, kid);
        assertEquals(Courtship.Stage.NONE, Courtship.stage(a, kid));
        assertTrue(a.past.isEmpty() && kid.past.isEmpty() && a.spouses.isEmpty());
        state.date(a, kid);
        state.endDating(a, kid);
        assertEquals(Courtship.Stage.NONE, Courtship.stage(a, kid));
        assertTrue(a.past.isEmpty());
    }

    @Test
    void engagementToAnotherPersonIsExclusive() {
        Person a = wild("a", false, true), kid = wild("k", true, false), other = wild("o", true, false);
        state.engage(a, kid);
        assertFalse(Courtship.canEngage(a, other, false));
        assertFalse(Courtship.canEngage(other, a, false));
    }
}
