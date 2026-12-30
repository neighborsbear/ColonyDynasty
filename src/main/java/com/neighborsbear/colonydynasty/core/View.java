package com.neighborsbear.colonydynasty.core;

/**
 * 카메라 하나로 세계 점을 화면 좌표로 바꾸고, 화면 좌표를 세계의 방향으로 바꾼다. 마인크래프트와 상관없는 순수한 계산이다.
 * 방향은 마인크래프트와 같다: yaw 0은 +Z를 보고, pitch는 양수일수록 아래를 본다. 세로 시야각은 fovDegrees다.
 */
public final class View {
    private final double cx;
    private final double cy;
    private final double cz;
    private final double[] forward = new double[3];
    private final double[] right = new double[3];
    private final double[] up = new double[3];
    private final double focal;
    private final double width;
    private final double height;

    public View(double x, double y, double z, double yaw, double pitch, double fovDegrees, double width, double height) {
        this.cx = x;
        this.cy = y;
        this.cz = z;
        this.width = width;
        this.height = height;
        double yr = Math.toRadians(yaw);
        double pr = Math.toRadians(Math.max(-89, Math.min(89, pitch)));
        forward[0] = -Math.sin(yr) * Math.cos(pr);
        forward[1] = -Math.sin(pr);
        forward[2] = Math.cos(yr) * Math.cos(pr);
        // 오른쪽은 수평 방향이고, 위는 오른쪽과 앞의 바깥 곱이다
        right[0] = -Math.cos(yr);
        right[1] = 0;
        right[2] = -Math.sin(yr);
        up[0] = right[1] * forward[2] - right[2] * forward[1];
        up[1] = right[2] * forward[0] - right[0] * forward[2];
        up[2] = right[0] * forward[1] - right[1] * forward[0];
        double half = Math.toRadians(Math.max(1, Math.min(170, fovDegrees))) / 2;
        this.focal = (height / 2) / Math.tan(half);
    }

    /** 세계 점의 화면 좌표 {x, y}. 카메라 뒤에 있으면 null이다. */
    public double[] project(double x, double y, double z) {
        double dx = x - cx;
        double dy = y - cy;
        double dz = z - cz;
        double depth = dx * forward[0] + dy * forward[1] + dz * forward[2];
        if (depth <= 1e-6) {
            return null;
        }
        double across = dx * right[0] + dy * right[1] + dz * right[2];
        double rise = dx * up[0] + dy * up[1] + dz * up[2];
        return new double[]{width / 2 + focal * across / depth, height / 2 - focal * rise / depth};
    }

    /** 화면 좌표가 가리키는 방향의 단위 벡터 {x, y, z}. */
    public double[] ray(double sx, double sy) {
        double a = (sx - width / 2) / focal;
        double b = -(sy - height / 2) / focal;
        double[] dir = new double[3];
        for (int i = 0; i < 3; i++) {
            dir[i] = forward[i] + a * right[i] + b * up[i];
        }
        double length = Math.sqrt(dir[0] * dir[0] + dir[1] * dir[1] + dir[2] * dir[2]);
        for (int i = 0; i < 3; i++) {
            dir[i] /= length;
        }
        return dir;
    }
}
