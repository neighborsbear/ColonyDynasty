package com.neighborsbear.colonydynasty.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SiteTest {
    @Test
    void aFlatFreeSpotNearTheBattleIsOk() {
        assertEquals(Site.Reason.OK, Site.check(new int[]{64, 64, 64, 64}, false, 10, 40));
    }

    @Test
    void aStepOfOneIsStillEven() {
        assertEquals(Site.Reason.OK, Site.check(new int[]{64, 65, 64, 65}, false, 10, 40));
    }

    @Test
    void aStepOfTwoIsUneven() {
        assertEquals(Site.Reason.UNEVEN, Site.check(new int[]{64, 66, 64, 64}, false, 10, 40));
    }

    @Test
    void aBlockedSpotIsBlocked() {
        assertEquals(Site.Reason.BLOCKED, Site.check(new int[]{64, 64}, true, 10, 40));
    }

    @Test
    void aSpotBeyondReachIsFar() {
        assertEquals(Site.Reason.FAR, Site.check(new int[]{64, 64}, false, 41, 40));
    }

    @Test
    void farBeatsBlockedAndBlockedBeatsUneven() {
        assertEquals(Site.Reason.FAR, Site.check(new int[]{64, 70}, true, 50, 40));
        assertEquals(Site.Reason.BLOCKED, Site.check(new int[]{64, 70}, true, 10, 40));
    }
}
