package com.neighborsbear.colonydynasty.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormationTest {
    @Test
    void everyoneStandsApartAndInsideTheBlock() {
        for (int n = 1; n <= 40; n++) {
            double[][] spots = Formation.layout(n, 0, 1);
            assertEquals(n, spots.length);
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    double gap = Math.hypot(spots[i][0] - spots[j][0], spots[i][1] - spots[j][1]);
                    assertTrue(gap >= Formation.GAP - 1e-9, "too close at n=" + n + ": " + gap);
                }
            }
        }
    }

    @Test
    void frontRowFacesTheWayWeGo() {
        // 가는 방향이 +X면 앞줄(첫 번째 병사)은 가운데보다 X가 크다
        double[][] spots = Formation.layout(9, 1, 0);
        assertTrue(spots[0][0] > spots[8][0] + 2.9, "front " + spots[0][0] + " back " + spots[8][0]);
    }

    @Test
    void theCentreOfTheBlockIsTheSpot() {
        double[][] spots = Formation.layout(6, 0, 1);
        double x = 0;
        double z = 0;
        for (double[] s : spots) {
            x += s[0];
            z += s[1];
        }
        assertEquals(0, x / 6, 1e-9);
        assertEquals(0, z / 6, 1e-9);
    }

    @Test
    void singleSoldierStandsOnTheSpot() {
        double[][] spots = Formation.layout(1, 0, 1);
        assertEquals(0, spots[0][0], 1e-9);
        assertEquals(0, spots[0][1], 1e-9);
    }

    @Test
    void depthNeverGrowsBackwards() {
        double[][] spots = Formation.layout(17, 0, -1);
        for (int i = 1; i < spots.length; i++) {
            double before = -spots[i - 1][1];
            double now = -spots[i][1];
            assertTrue(now <= before + 1e-9, "row order broke at " + i);
        }
    }
}
