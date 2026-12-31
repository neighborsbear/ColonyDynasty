package com.neighborsbear.colonydynasty.core;

/**
 * 포물선으로 던진 것이 목표에 닿는 속도와 각도를 구하는 순수 식. 단위는 칸과 틱이고, g는 틱마다 떨어지는 힘이다.
 * 던진 곳에서 수평으로 d칸, 높이 차 h(목표가 위면 양수)에 닿으려면 v^2 = g d^2 / (2 cos^2(a) (d tan(a) - h)).
 * 닿을 수 없으면 NaN이다.
 */
public final class Lob {
    private Lob() {
    }

    /** 각도 a(도)로 던져 d칸, 높이 차 h에 닿는 속도. 닿을 수 없으면 NaN. */
    public static double speed(double d, double h, double angleDegrees, double g) {
        double a = Math.toRadians(angleDegrees);
        double cos = Math.cos(a);
        double rise = d * Math.tan(a) - h;
        if (d <= 0 || g <= 0 || cos <= 1e-9 || rise <= 1e-9) {
            return Double.NaN;
        }
        return Math.sqrt(g * d * d / (2 * cos * cos * rise));
    }

    /** 속도 v로 던져 d칸, 높이 차 h에 닿는 낮은 쪽 각도(도). 닿을 수 없으면 NaN. */
    public static double angle(double d, double h, double v, double g) {
        if (d <= 0 || v <= 0 || g <= 0) {
            return Double.NaN;
        }
        double k = g * d * d / (2 * v * v);
        // k u^2 - d u + (k + h) = 0 에서 u = tan(a)를 구한다
        double disc = d * d - 4 * k * (k + h);
        if (disc < 0) {
            return Double.NaN;
        }
        // 낮은 쪽 해를 쓴다
        double u = (d - Math.sqrt(disc)) / (2 * k);
        return Math.toDegrees(Math.atan(u));
    }

    /** 속도와 각도로 던졌을 때 수평으로 d칸 간 뒤 떨어지는 시간(틱). 떨어지지 않으면 NaN. */
    public static double ticks(double d, double v, double angleDegrees) {
        double cos = Math.cos(Math.toRadians(angleDegrees));
        if (v <= 0 || cos <= 1e-9) {
            return Double.NaN;
        }
        return d / (v * cos);
    }
}
