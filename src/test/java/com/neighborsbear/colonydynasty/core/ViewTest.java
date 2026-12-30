package com.neighborsbear.colonydynasty.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ViewTest {
    private static final View VIEW = new View(0, 40, 0, 0, 60, 70, 320, 240);

    @Test
    void aPointAlongTheRayProjectsBackToThePixel() {
        double[] ray = VIEW.ray(100, 60);
        double[] back = VIEW.project(ray[0] * 30, 40 + ray[1] * 30, ray[2] * 30);
        assertEquals(100, back[0], 1e-6);
        assertEquals(60, back[1], 1e-6);
    }

    @Test
    void theCenterLooksForwardAndDown() {
        double[] center = VIEW.ray(160, 120);
        assertEquals(0, center[0], 1e-9);
        assertTrue(center[1] < -0.8, "looking down: " + center[1]);
        assertTrue(center[2] > 0.4, "looking toward +Z: " + center[2]);
    }

    @Test
    void rightIsRightAndLeftIsLeft() {
        // yaw 0일 때 오른손은 -X 쪽이다. 같은 자리에서 -X 쪽 점은 화면 오른쪽에 보인다
        double[] right = VIEW.project(-5, 0, 20);
        double[] left = VIEW.project(5, 0, 20);
        assertTrue(right[0] > 160, "right side: " + right[0]);
        assertTrue(left[0] < 160, "left side: " + left[0]);
        // 세로로는 높은 점이 위에 보인다
        double[] high = VIEW.project(0, 20, 60);
        double[] low = VIEW.project(0, 0, 60);
        assertTrue(high[1] < low[1]);
    }

    @Test
    void pointsBehindTheCameraAreNotShown() {
        assertNull(VIEW.project(0, 40, -10));
        assertNull(VIEW.project(0, 40, 0));
    }

    @Test
    void rayNearTheEdgeIsNotAtTheCenter() {
        double[] edge = VIEW.ray(0, 0);
        double[] middle = VIEW.ray(160, 120);
        double dot = edge[0] * middle[0] + edge[1] * middle[1] + edge[2] * middle[2];
        assertTrue(dot < 0.999);
        assertEquals(1, Math.sqrt(edge[0] * edge[0] + edge[1] * edge[1] + edge[2] * edge[2]), 1e-9);
    }
}
