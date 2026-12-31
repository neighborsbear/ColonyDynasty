package com.neighborsbear.colonydynasty.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LobTest {
    private static final double G = 0.04;

    @Test
    void theSpeedFromTheAngleLandsOnTheTarget() {
        double v = Lob.speed(30, 2, 45, G);
        // 던진 뒤 30칸 떨어진 높이 2인 곳에 닿아야 한다
        double a = Math.toRadians(45);
        double t = 30 / (v * Math.cos(a));
        double y = v * Math.sin(a) * t - G * t * t / 2;
        assertEquals(2, y, 1e-9);
    }

    @Test
    void theAngleFromTheSpeedLandsOnTheTarget() {
        double v = 2.0;
        double a = Lob.angle(40, 0, v, G);
        assertTrue(a > 0 && a < 45, "lower angle: " + a);
        double r = Math.toRadians(a);
        double t = 40 / (v * Math.cos(r));
        double y = v * Math.sin(r) * t - G * t * t / 2;
        assertEquals(0, y, 1e-9);
    }

    @Test
    void aTargetFarBeyondTheSpeedIsNotReachable() {
        assertTrue(Double.isNaN(Lob.angle(1000, 0, 0.1, G)));
    }

    @Test
    void aTargetBelowTheLaunchAtSteepAngleIsNotReachable() {
        // 낮은 곳으로 던질 때 각도가 너무 작으면 닿지 않는다
        assertTrue(Double.isNaN(Lob.speed(10, 5, 10, G)));
    }

    @Test
    void theFlightTimeGrowsWithDistance() {
        double v = Lob.speed(20, 0, 45, G);
        assertTrue(Lob.ticks(40, v, 45) > Lob.ticks(20, v, 45));
    }
}
