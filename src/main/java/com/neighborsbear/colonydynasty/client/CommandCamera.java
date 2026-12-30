package com.neighborsbear.colonydynasty.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import org.lwjgl.glfw.GLFW;

/**
 * 지휘 화면의 카메라. 클라이언트에만 있는 표식 엔티티를 카메라로 쓴다. 플레이어의 자리와 방향은 바꾸지 않는다.
 * 바라보는 점(focus)과 높이, 방향을 정하면 카메라는 그 뒤쪽 위에 선다.
 */
final class CommandCamera {
    /** 높이의 가장 낮은 값과 가장 높은 값. */
    static final double MIN_HEIGHT = 12;
    static final double MAX_HEIGHT = 48;
    /** 몸에서 바라보는 점까지 갈 수 있는 거리. */
    static final double RANGE = 96;
    /** 카메라가 아래를 보는 각도(도). */
    static final float PITCH = 60;
    /** 화면 가장자리로 옮기는 두께(픽셀). */
    private static final int EDGE = 4;

    private final Minecraft mc;
    private final Level level;
    private final Player body;
    private final Marker marker;
    private final CameraType before;
    private double focusX;
    private double focusZ;
    private double height = 24;
    private float yaw;

    CommandCamera(Minecraft mc, Player body) {
        this.mc = mc;
        this.level = mc.level;
        this.body = body;
        this.focusX = body.getX();
        this.focusZ = body.getZ();
        this.yaw = body.getYRot();
        this.marker = new Marker(EntityType.MARKER, level);
        place(1);
        marker.xo = marker.getX();
        marker.yo = marker.getY();
        marker.zo = marker.getZ();
        marker.yRotO = marker.getYRot();
        marker.xRotO = marker.getXRot();
        // 3인칭이면 카메라가 뒤로 밀려나므로 보는 동안만 1인칭으로 둔다
        this.before = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setCameraEntity(marker);
    }

    /** 카메라로 쓰는 표식. 화면을 그릴 때 자리를 읽는다. */
    Marker marker() {
        return marker;
    }

    double height() {
        return height;
    }

    float yaw() {
        return yaw;
    }

    /** 화면의 바라보는 점을 (x, z)로 옮긴다. 몸에서 멀면 몸에서 RANGE칸까지만 간다. */
    void focusOn(double x, double z) {
        double dx = x - body.getX();
        double dz = z - body.getZ();
        double far = Math.hypot(dx, dz);
        if (far > RANGE) {
            x = body.getX() + dx / far * RANGE;
            z = body.getZ() + dz / far * RANGE;
        }
        focusX = x;
        focusZ = z;
    }

    /** 몸으로 돌아간다. 바라보는 점과 높이를 처음 상태로 한다. */
    void toBody() {
        focusX = body.getX();
        focusZ = body.getZ();
    }

    /** 휠: 양수면 가까이 간다(높이를 낮춘다). */
    void zoom(double amount) {
        height = Math.max(MIN_HEIGHT, Math.min(MAX_HEIGHT, height - amount * 2));
    }

    /** 매 클라이언트 틱: 키와 가장자리로 옮기고, 카메라 자리를 부드럽게 따라간다. */
    void tick(double mouseX, double mouseY, int width, int height) {
        long window = mc.getWindow().getWindow();
        double forward = 0;
        double strafe = 0;
        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_W)) {
            forward += 1;
        }
        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_S)) {
            forward -= 1;
        }
        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_D)) {
            strafe += 1;
        }
        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_A)) {
            strafe -= 1;
        }
        // 다른 창을 보는 동안에는 가장자리로 옮기지 않는다
        if (mc.isWindowActive() && mouseX >= 0 && mouseY >= 0) {
            if (mouseX <= EDGE) {
                strafe -= 1;
            } else if (mouseX >= width - 1 - EDGE) {
                strafe += 1;
            }
            if (mouseY <= EDGE) {
                forward += 1;
            } else if (mouseY >= height - 1 - EDGE) {
                forward -= 1;
            }
        }
        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_Q)) {
            yaw -= 2;
        }
        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_E)) {
            yaw += 2;
        }
        if (forward != 0 || strafe != 0) {
            double speed = 0.6 * height / 32;
            double r = Math.toRadians(yaw);
            // 앞은 (-sin, cos), 오른쪽은 (-cos, -sin)이다
            double moveX = -Math.sin(r) * forward * speed - Math.cos(r) * strafe * speed;
            double moveZ = Math.cos(r) * forward * speed - Math.sin(r) * strafe * speed;
            focusOn(focusX + moveX, focusZ + moveZ);
        }
        place(0.5);
    }

    /** 바라보는 점과 높이로 카메라 자리를 정한다. 전 자리를 xo, yo, zo, yRotO, xRotO에 적고 amount만큼 옮긴다. */
    private void place(double amount) {
        double back = height / Math.tan(Math.toRadians(PITCH));
        double r = Math.toRadians(yaw);
        double targetX = focusX + Math.sin(r) * back;
        double targetZ = focusZ - Math.cos(r) * back;
        // 뒤쪽이 언덕이면 땅에 파묻히지 않게 그 위로 올린다
        double targetY = Math.max(ground(focusX, focusZ) + height, ground(targetX, targetZ) + 4);
        marker.xo = marker.getX();
        marker.yo = marker.getY();
        marker.zo = marker.getZ();
        marker.yRotO = marker.getYRot();
        marker.xRotO = marker.getXRot();
        marker.setPos(marker.getX() + (targetX - marker.getX()) * amount, marker.getY() + (targetY - marker.getY()) * amount, marker.getZ() + (targetZ - marker.getZ()) * amount);
        marker.setYRot(yaw);
        marker.setXRot(PITCH);
    }

    /** 그 자리 땅의 높이. 아직 받지 못한 곳이면 몸의 높이로 본다. */
    private double ground(double x, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        return level.hasChunk(bx >> 4, bz >> 4) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz) : body.getY();
    }

    /** 카메라를 몸으로 되돌린다. 화면이 닫힐 때 부른다. 레벨이 바뀌었어도 플레이어가 있으면 그 몸을 본다. */
    void release() {
        mc.options.setCameraType(before);
        Player player = mc.player;
        if (player != null) {
            mc.setCameraEntity(player);
        }
    }
}
