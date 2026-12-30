package com.neighborsbear.colonydynasty.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.neighborsbear.colonydynasty.core.Battle;
import com.neighborsbear.colonydynasty.core.Picking;
import com.neighborsbear.colonydynasty.core.View;
import com.neighborsbear.colonydynasty.platform.BaseScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 지휘 화면. 전장을 위에서 내려다보며 병사를 고르고 명령을 내린다. 바탕은 그리지 않고 세계가 그대로 보인다.
 * 서버가 열 틱마다 보내는 상태로 그린다. 화면이 닫히면 카메라는 몸으로 돌아간다.
 */
public final class CommandScreen extends BaseScreen {
    /** 지휘 화면을 여는 키. 기본은 G다. */
    public static final KeyMapping KEY = new KeyMapping("key.colonydynasty.command", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.colonydynasty");
    /** 한 번 더 누르면 싸움에서 물러나는 기다림(밀리초). */
    private static final long CONFIRM = 5000;
    /** 맞았을 때 가장자리가 붉게 보이는 시간(밀리초). */
    private static final long HURT = 700;
    /** 같은 것을 두 번 누른 것으로 볼 간격(밀리초). */
    private static final long DOUBLE = 400;
    /** 찍은 자리를 보여 주는 시간(밀리초). */
    private static final long MARK = 900;
    /** 누른 칸과 상자가 이만큼 떨어져야 끌기로 본다(픽셀). */
    private static final int DRAG = 4;
    /** 클릭 여유(픽셀). */
    private static final int SLOP = 6;
    /** 분대 줄의 칸 높이와 너비. */
    private static final int ROW = 11;
    private static final int ROW_WIDTH = 100;
    private static final int ROWS = 12;
    private static final int BUTTON = 60;
    private static final int GAP = 4;
    /** 분대 색 열여섯 가지(ARGB). */
    private static final int[] PALETTE = {
            0xFFE05A5A, 0xFF5A8FE0, 0xFF5AC46A, 0xFFE0C35A, 0xFFB565E0, 0xFF5AD2D2, 0xFFE08A3A, 0xFFE05AA8,
            0xFF8AC45A, 0xFF7070B0, 0xFFB07A4A, 0xFFD0D0D0, 0xFF3A7A5A, 0xFF9A5A8A, 0xFF5A7AA0, 0xFFC8A070};
    private static final int WHITE = 0xFFFFFFFF;
    private static final int SELF = 0xFF5FD06A;
    private static final int FOE = 0xFFC83030;
    private static final int BOSS = 0xFFFF5050;
    private static final int INK = 0xFFEEEEEE;
    private static final int SOFT = 0xFFB8B8B8;

    /** 서버가 보낸 병사 한 명. entity가 -1이면 몸이 없다. */
    private record Man(int entity, long squad, String name, String role, int percent, String state, String order) {
    }

    /** 서버가 보낸 적 한 명. */
    private record Foe(int entity, int percent, boolean boss, boolean down) {
    }

    /** 분대 한 줄. */
    private record Band(long id, String name, int color) {
    }

    private final Level level;
    private CommandCamera camera;
    private final List<Man> men = new ArrayList<>();
    private final List<Foe> foes = new ArrayList<>();
    private final List<Band> bands = new ArrayList<>();
    private String phase = "MUSTER";
    private int ticks;
    private String order = "attack";
    /** 고른 병사의 몸 번호. */
    private Set<Long> chosen = new HashSet<>();
    /** 찍은 자리. x, y, z와 찍은 때(밀리초). */
    private final List<double[]> marks = new ArrayList<>();
    private View view;
    private int mouseX = -1;
    private int mouseY = -1;
    private boolean pressed;
    private boolean dragging;
    private double pressX;
    private double pressY;
    private long lastClick = -1;
    private long lastClickBody = -1;
    private long retreatUntil = -1;
    private long lastDigit = -1;
    private int lastDigitKey = -1;
    private long tipUntil = -1;
    /** 몸이 마지막으로 본 체력과, 맞은 것을 보여 줄 때까지의 시각(밀리초). */
    private float lastHealth = -1;
    private long hurtUntil = -1;
    private Component tip = Component.empty();
    private int bottom;
    private int left;

    public CommandScreen(CompoundTag tag) {
        super(Component.translatable("gui.colonydynasty.command.title"));
        this.level = Minecraft.getInstance().level;
        update(tag);
    }

    /** 바탕을 그리지 않는다. 세계가 그대로 보인다. */
    @Override
    protected boolean clear() {
        return true;
    }

    /** 서버가 새 상태를 보냈다. */
    void update(CompoundTag tag) {
        order = tag.getString("order");
        phase = tag.getString("phase");
        ticks = tag.getInt("ticks");
        men.clear();
        ListTag troops = tag.getList("troops", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < troops.size(); i++) {
            CompoundTag row = troops.getCompound(i);
            men.add(new Man(row.getInt("entity"), row.getLong("squad"), row.getString("name"), row.getString("role"), row.getInt("percent"), row.getString("state"), row.getString("order")));
        }
        foes.clear();
        ListTag list = tag.getList("foes", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag row = list.getCompound(i);
            foes.add(new Foe(row.getInt("entity"), row.getInt("percent"), row.getBoolean("boss"), row.getBoolean("down")));
        }
        bands.clear();
        ListTag names = tag.getList("squads", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < names.size(); i++) {
            CompoundTag row = names.getCompound(i);
            bands.add(new Band(row.getLong("id"), row.getString("name"), row.getInt("color")));
        }
        bands.sort((a, b) -> Long.compare(a.id(), b.id()));
        // 몸이 사라진 병사는 고른 것에서 뺀다
        Set<Long> alive = new HashSet<>();
        for (Man man : men) {
            if (man.entity() >= 0) {
                alive.add((long) man.entity());
            }
        }
        chosen.retainAll(alive);
    }

    @Override
    protected void init() {
        super.init();
        if (camera == null && minecraft.player != null) {
            camera = new CommandCamera(minecraft, minecraft.player);
        }
        bottom = height - 22;
        left = (width - (4 * BUTTON + 3 * GAP)) / 2;
        int x = left;
        addRenderableWidget(button("attack", x, bottom, "gui.colonydynasty.command.attack.tip"));
        x += BUTTON + GAP;
        addRenderableWidget(button("defend", x, bottom, "gui.colonydynasty.command.defend.tip"));
        x += BUTTON + GAP;
        addRenderableWidget(button("escort", x, bottom, "gui.colonydynasty.command.escort.tip"));
        x += BUTTON + GAP;
        addRenderableWidget(button("retreat", x, bottom, "gui.colonydynasty.command.retreat.tip"));
    }

    private Button button(String key, int x, int y, String tipKey) {
        return Button.builder(Component.translatable("gui.colonydynasty.command." + key), clicked -> press(key))
                .bounds(x, y, BUTTON, 18).tooltip(Tooltip.create(Component.translatable(tipKey))).build();
    }

    /** 아래 줄의 단추. 고른 병사가 없으면 전체 명령이다. 후퇴는 전체일 때 두 번 눌러야 한다. */
    private void press(String key) {
        switch (key) {
            case "attack" -> send(Battle.Order.ATTACK, null, -1);
            case "defend" -> send(Battle.Order.DEFEND, null, -1);
            case "escort" -> send(Battle.Order.ESCORT, null, -1);
            case "retreat" -> {
                if (!chosen.isEmpty()) {
                    send(Battle.Order.RETREAT, null, -1);
                } else if (System.currentTimeMillis() < retreatUntil) {
                    retreatUntil = -1;
                    send(Battle.Order.RETREAT, null, -1);
                } else {
                    retreatUntil = System.currentTimeMillis() + CONFIRM;
                    say("gui.colonydynasty.command.retreat.confirm");
                }
            }
            default -> {
            }
        }
    }

    private void say(String key) {
        tip = Component.translatable(key);
        tipUntil = System.currentTimeMillis() + 2500;
    }

    @Override
    public void tick() {
        Player self = minecraft.player;
        if (self == null || minecraft.level != level) {
            onClose();
            return;
        }
        // 맞으면 가장자리가 붉어진다
        if (lastHealth >= 0 && self.getHealth() < lastHealth) {
            hurtUntil = System.currentTimeMillis() + HURT;
        }
        lastHealth = self.getHealth();
        if (camera != null) {
            camera.tick(mouseX, mouseY, width, height);
        }
    }

    @Override
    protected void drawBack(GuiGraphics graphics, int mouseXIn, int mouseYIn) {
        mouseX = mouseXIn;
        mouseY = mouseYIn;
        if (camera == null) {
            return;
        }
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        view = new View(Mth.lerp(partial, camera.marker().xo, camera.marker().getX()), Mth.lerp(partial, camera.marker().yo, camera.marker().getY()),
                Mth.lerp(partial, camera.marker().zo, camera.marker().getZ()), Mth.lerp(partial, camera.marker().yRotO, camera.marker().getYRot()), CommandCamera.PITCH, minecraft.options.fov().get(), width, height);
        long now = System.currentTimeMillis();
        marks.removeIf(mark -> now - (long) mark[3] > MARK);
        for (Foe foe : foes) {
            Entity body = body(foe.entity());
            if (body != null) {
                ring(graphics, body, partial, foe.boss() ? BOSS : FOE, foe.boss() ? 0.8 : 0.55, foe.boss() ? 2 : 1);
                bar(graphics, body, partial, foe.percent());
            }
        }
        for (Man man : men) {
            Entity body = body(man.entity());
            if (body == null) {
                continue;
            }
            if (chosen.contains((long) man.entity())) {
                ring(graphics, body, partial, man.squad() == 0 ? WHITE : color(man.squad()), 0.6, 2);
            }
            bar(graphics, body, partial, man.percent());
        }
        Player self = minecraft.player;
        if (self != null) {
            ring(graphics, self, partial, SELF, 0.7, 2);
            bar(graphics, self, partial, (int) (self.getHealth() / self.getMaxHealth() * 100));
        }
        for (double[] mark : marks) {
            double[] p = view.project(mark[0], mark[1], mark[2]);
            if (p != null) {
                int x = (int) p[0];
                int y = (int) p[1];
                graphics.fill(x - 4, y, x + 5, y + 1, WHITE);
                graphics.fill(x, y - 4, x + 1, y + 5, WHITE);
            }
        }
        if (dragging) {
            int x0 = (int) Math.min(pressX, mouseX);
            int y0 = (int) Math.min(pressY, mouseY);
            int x1 = (int) Math.max(pressX, mouseX);
            int y1 = (int) Math.max(pressY, mouseY);
            graphics.fill(x0, y0, x1, y0 + 1, WHITE);
            graphics.fill(x0, y1, x1, y1 + 1, WHITE);
            graphics.fill(x0, y0, x0 + 1, y1, WHITE);
            graphics.fill(x1, y0, x1 + 1, y1, WHITE);
        }
    }

    @Override
    protected void drawFront(GuiGraphics graphics, int mouseXIn, int mouseYIn) {
        Font f = font;
        long hurt = hurtUntil - System.currentTimeMillis();
        if (hurt > 0) {
            int alpha = (int) (Math.min(1.0, hurt / (double) HURT) * 110);
            int red = (alpha << 24) | 0xB00000;
            int edge = 10;
            graphics.fill(0, 0, width, edge, red);
            graphics.fill(0, height - edge, width, height, red);
            graphics.fill(0, 0, edge, height, red);
            graphics.fill(width - edge, 0, width, height, red);
        }
        // 왼쪽 위: 고른 수와 분대 줄
        graphics.drawString(f, Component.translatable("gui.colonydynasty.command.selected", chosen.size()).getString(), 4, 4, INK, true);
        for (int i = 0; i < bands.size() && i < ROWS; i++) {
            Band band = bands.get(i);
            int y = 16 + i * ROW;
            int standing = 0;
            int total = 0;
            for (Man man : men) {
                if (man.squad() == band.id()) {
                    total++;
                    if (!man.state().equals("DEAD") && !man.state().equals("HURT")) {
                        standing++;
                    }
                }
            }
            graphics.fill(4, y, 4 + ROW_WIDTH, y + ROW - 1, 0x66000000);
            graphics.fill(5, y + 1, 9, y + ROW - 2, color(band.color()));
            graphics.drawString(f, (i + 1) + " " + f.plainSubstrByWidth(band.name(), 48), 12, y + 1, INK, true);
            String count = standing + "/" + total;
            graphics.drawString(f, count, 4 + ROW_WIDTH - 3 - f.width(count), y + 1, SOFT, true);
        }
        // 오른쪽 위: 몸의 체력과 준비 시간
        String status = phase.equals("MUSTER") ? Component.translatable("gui.colonydynasty.command.muster", ticks / 20).getString()
                : Component.translatable("gui.colonydynasty.command.fight").getString();
        graphics.drawString(f, status, width - 4 - f.width(status), 4, INK, true);
        if (minecraft.player != null) {
            String health = Component.translatable("gui.colonydynasty.command.health", Math.round(minecraft.player.getHealth())).getString();
            graphics.drawString(f, health, width - 4 - f.width(health), 14, INK, true);
        }
        // 단추 바로 위 한 줄: 알림이 있으면 알림, 없으면 조작 설명. 그 위는 채팅 자리다
        boolean telling = System.currentTimeMillis() < tipUntil;
        String line = f.plainSubstrByWidth((telling ? tip : Component.translatable("gui.colonydynasty.command.hint")).getString(), width - 8);
        graphics.fill(0, bottom - 13, width, bottom - 2, 0x66000000);
        graphics.drawString(f, line, (width - f.width(line)) / 2, bottom - 11, telling ? INK : SOFT, true);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int row = button == 0 ? band(mx, my) : -1;
        if (row >= 0) {
            selectBand(bands.get(row).id(), Screen.hasShiftDown(), Screen.hasControlDown());
            return true;
        }
        if (inPanel(mx, my)) {
            // 단추와 글 위의 클릭은 세계로 새지 않는다
            super.mouseClicked(mx, my, button);
            return true;
        }
        if (button == 0) {
            pressed = true;
            dragging = false;
            pressX = mx;
            pressY = my;
            return true;
        }
        if (button == 1) {
            order(mx, my);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (pressed && button == 0) {
            if (!dragging && Math.hypot(mx - pressX, my - pressY) > DRAG) {
                dragging = true;
            }
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (pressed && button == 0) {
            pressed = false;
            Picking.Mode mode = mode();
            if (dragging) {
                dragging = false;
                Set<Long> hit = Picking.inBox(cells(), (int) pressX, (int) pressY, (int) mx, (int) my);
                chosen = new HashSet<>(Picking.apply(chosen, hit, mode));
            } else {
                click(mx, my, mode);
            }
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    /** 한 번 누른 자리: 병사 하나를 고르거나, 두 번 누르면 보이는 같은 병종 모두를 고른다. 빈 곳을 누르면 고른 것을 푼다. */
    private void click(double mx, double my, Picking.Mode mode) {
        Man man = manAt(mx, my);
        if (man == null) {
            if (mode == Picking.Mode.REPLACE) {
                chosen = new HashSet<>();
            }
            return;
        }
        long id = man.entity();
        long now = System.currentTimeMillis();
        Set<Long> hit = new HashSet<>();
        if (id == lastClickBody && now - lastClick < DOUBLE) {
            for (Picking.Cell cell : cells()) {
                Man other = manById(cell.id());
                if (other != null && other.role().equals(man.role())) {
                    hit.add(cell.id());
                }
            }
        } else {
            hit.add(id);
        }
        lastClick = now;
        lastClickBody = id;
        chosen = new HashSet<>(Picking.apply(chosen, hit, mode));
    }

    /** 오른쪽 누름: 땅이면 이동, 적이면 공격, 우리 몸이면 호위. 고른 병사가 없으면 땅에서만 아무것도 하지 않는다. */
    private void order(double mx, double my) {
        Foe foe = foeAt(mx, my);
        if (foe != null) {
            send(Battle.Order.ATTACK, null, foe.entity());
            return;
        }
        Player self = minecraft.player;
        if (self != null && hit(self, mx, my)) {
            send(Battle.Order.ESCORT, null, -1);
            return;
        }
        if (chosen.isEmpty()) {
            say("gui.colonydynasty.command.move_needs");
            return;
        }
        int[] spot = ground(mx, my);
        if (spot != null) {
            marks.add(new double[]{spot[0] + 0.5, spot[1], spot[2] + 0.5, System.currentTimeMillis()});
            send(Battle.Order.MOVE, spot, -1);
        }
    }

    /** 화면 좌표가 가리키는 땅의 블록 위 자리. 닿는 땅이 없으면 null이다. */
    private int[] ground(double mx, double my) {
        if (view == null || minecraft.level == null || minecraft.player == null) {
            return null;
        }
        double[] dir = view.ray(mx, my);
        Vec3 from = camera.marker().position();
        Vec3 to = from.add(dir[0] * 256, dir[1] * 256, dir[2] * 256);
        BlockHitResult hit = minecraft.level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, minecraft.player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        return new int[]{hit.getBlockPos().getX(), hit.getBlockPos().getY() + 1, hit.getBlockPos().getZ()};
    }

    /** 고른 병사들에게 명령을 보낸다. 분대 전체를 골랐으면 분대 명령으로 보낸다. */
    private void send(Battle.Order which, int[] spot, int foe) {
        if (which == Battle.Order.MOVE && chosen.isEmpty()) {
            return;
        }
        List<Integer> ids = new ArrayList<>();
        long squad = 0;
        for (Long id : chosen) {
            ids.add((int) (long) id);
        }
        Long only = onlySquad();
        if (only != null) {
            squad = only;
            ids.clear();
        }
        int[] list = ids.stream().mapToInt(Integer::intValue).toArray();
        ClientViews.commandOrder(which.key(), list, squad, spot, foe);
    }

    /** 고른 병사가 모두 한 분대이고, 그 분대의 몸 있는 병사를 모두 골랐으면 그 분대 번호. 아니면 null. */
    private Long onlySquad() {
        Long squad = null;
        for (Long id : chosen) {
            Man man = manById(id);
            if (man == null || man.squad() == 0) {
                return null;
            }
            if (squad != null && squad != man.squad()) {
                return null;
            }
            squad = man.squad();
        }
        if (squad == null) {
            return null;
        }
        for (Man man : men) {
            if (man.squad() == squad && man.entity() >= 0 && !chosen.contains((long) man.entity())) {
                return null;
            }
        }
        return squad;
    }

    private void selectBand(long id, boolean add, boolean remove) {
        Set<Long> hit = new HashSet<>();
        for (Man man : men) {
            if (man.squad() == id && man.entity() >= 0) {
                hit.add((long) man.entity());
            }
        }
        Picking.Mode mode = remove ? Picking.Mode.REMOVE : add ? Picking.Mode.ADD : Picking.Mode.REPLACE;
        chosen = new HashSet<>(Picking.apply(chosen, hit, mode));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (KEY.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_SPACE && camera != null) {
            camera.toBody();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_A && Screen.hasControlDown()) {
            chosen = new HashSet<>();
            for (Man man : men) {
                if (man.entity() >= 0) {
                    chosen.add((long) man.entity());
                }
            }
            return true;
        }
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_9) {
            int index = keyCode - GLFW.GLFW_KEY_1;
            if (index < bands.size()) {
                long now = System.currentTimeMillis();
                // 같은 숫자를 빠르게 두 번 누르면 카메라가 그 분대로 간다
                if (keyCode == lastDigitKey && now - lastDigit < DOUBLE && camera != null) {
                    centerOn(bands.get(index).id());
                } else {
                    selectBand(bands.get(index).id(), Screen.hasShiftDown(), false);
                }
                lastDigit = now;
                lastDigitKey = keyCode;
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void centerOn(long id) {
        double x = 0;
        double z = 0;
        int count = 0;
        for (Man man : men) {
            Entity body = body(man.entity());
            if (man.squad() == id && body != null) {
                x += body.getX();
                z += body.getZ();
                count++;
            }
        }
        if (count > 0) {
            camera.focusOn(x / count, z / count);
        }
    }

    @Override
    public boolean scrolled(double amount) {
        if (camera != null) {
            camera.zoom(amount);
        }
        return true;
    }

    /** 화면을 닫는다. 카메라는 몸으로 돌아가고, 서버에 닫았다고 알린다. */
    @Override
    public void removed() {
        if (camera != null) {
            camera.release();
        }
        ClientViews.askCommandClose();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- 그림과 찾기 ----

    /** 위쪽 분대 줄과 글, 아래 단추 줄 위의 클릭은 세계로 새지 않는다. */
    private boolean inPanel(double mx, double my) {
        return my < 16 + ROWS * ROW && mx < 4 + ROW_WIDTH || my < 16 || my >= bottom - 13;
    }

    private int band(double mx, double my) {
        for (int i = 0; i < bands.size() && i < ROWS; i++) {
            int y = 16 + i * ROW;
            if (mx >= 4 && mx < 4 + ROW_WIDTH && my >= y && my < y + ROW - 1) {
                return i;
            }
        }
        return -1;
    }

    private Picking.Mode mode() {
        return Screen.hasShiftDown() ? Picking.Mode.ADD : Screen.hasControlDown() ? Picking.Mode.REMOVE : Picking.Mode.REPLACE;
    }

    /** 화면에 보이는 병사 칸. */
    private List<Picking.Cell> cells() {
        List<Picking.Cell> cells = new ArrayList<>();
        for (Man man : men) {
            Entity body = body(man.entity());
            if (body == null) {
                continue;
            }
            int[] r = rect(body, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
            if (r != null) {
                cells.add(new Picking.Cell(man.entity(), r[0], r[1], r[2] - r[0], r[3] - r[1]));
            }
        }
        return cells;
    }

    private Man manAt(double mx, double my) {
        Man best = null;
        double near = Double.MAX_VALUE;
        for (Man man : men) {
            double far = off(man.entity(), mx, my);
            if (far < near) {
                near = far;
                best = man;
            }
        }
        return best;
    }

    private Foe foeAt(double mx, double my) {
        Foe best = null;
        double near = Double.MAX_VALUE;
        for (Foe foe : foes) {
            double far = off(foe.entity(), mx, my);
            if (far < near) {
                near = far;
                best = foe;
            }
        }
        return best;
    }

    private Man manById(long id) {
        for (Man man : men) {
            if (man.entity() == id) {
                return man;
            }
        }
        return null;
    }

    private boolean hit(Entity body, double mx, double my) {
        int[] r = rect(body, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
        return r != null && mx >= r[0] - SLOP && mx < r[2] + SLOP && my >= r[1] - SLOP && my < r[3] + SLOP;
    }

    /** 누른 곳에서 몸 가운데까지의 거리. 몸을 누르지 않았으면 가장 큰 값이다. */
    private double off(int id, double mx, double my) {
        Entity body = body(id);
        if (body == null || !hit(body, mx, my)) {
            return Double.MAX_VALUE;
        }
        int[] r = rect(body, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
        return Math.hypot((r[0] + r[2]) / 2.0 - mx, (r[1] + r[3]) / 2.0 - my);
    }

    private Entity body(int id) {
        ClientLevel world = minecraft.level;
        return id < 0 || world == null ? null : world.getEntity(id);
    }

    private int color(long squad) {
        for (Band band : bands) {
            if (band.id() == squad) {
                return color(band.color());
            }
        }
        return WHITE;
    }

    private static int color(int index) {
        return PALETTE[Math.floorMod(index, PALETTE.length)];
    }

    /** 몸통 상자를 화면에 비춘 네모 {x0, y0, x1, y1}. 하나라도 카메라 뒤면 null이다. */
    private int[] rect(Entity body, float partial) {
        if (view == null) {
            return null;
        }
        double x = Mth.lerp(partial, body.xo, body.getX());
        double y = Mth.lerp(partial, body.yo, body.getY());
        double z = Mth.lerp(partial, body.zo, body.getZ());
        double w = body.getBbWidth() / 2;
        double h = body.getBbHeight();
        double x0 = Double.MAX_VALUE;
        double y0 = Double.MAX_VALUE;
        double x1 = -Double.MAX_VALUE;
        double y1 = -Double.MAX_VALUE;
        for (double dx : new double[]{-w, w}) {
            for (double dy : new double[]{0, h}) {
                for (double dz : new double[]{-w, w}) {
                    double[] p = view.project(x + dx, y + dy, z + dz);
                    if (p == null) {
                        return null;
                    }
                    x0 = Math.min(x0, p[0]);
                    y0 = Math.min(y0, p[1]);
                    x1 = Math.max(x1, p[0]);
                    y1 = Math.max(y1, p[1]);
                }
            }
        }
        return new int[]{(int) Math.floor(x0), (int) Math.floor(y0), (int) Math.ceil(x1), (int) Math.ceil(y1)};
    }

    /** 발밑의 고리. 반지름은 칸이고 점을 찍어 그린다. */
    private void ring(GuiGraphics graphics, Entity body, float partial, int color, double radius, int size) {
        double x = Mth.lerp(partial, body.xo, body.getX());
        double y = Mth.lerp(partial, body.yo, body.getY()) + 0.05;
        double z = Mth.lerp(partial, body.zo, body.getZ());
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI * 2 / 24;
            double[] p = view.project(x + Math.cos(a) * radius, y, z + Math.sin(a) * radius);
            if (p != null) {
                int px = (int) p[0];
                int py = (int) p[1];
                graphics.fill(px, py, px + size, py + size, color);
            }
        }
    }

    /** 다친 몸의 체력 막대. 다치지 않았거나 몸이 없으면 그리지 않는다. */
    private void bar(GuiGraphics graphics, Entity body, float partial, int percent) {
        if (percent < 0 || percent >= 100) {
            return;
        }
        int[] r = rect(body, partial);
        if (r == null) {
            return;
        }
        int x = (r[0] + r[2]) / 2;
        int y = r[1] - 4;
        graphics.fill(x - 8, y, x + 8, y + 2, 0xAA000000);
        graphics.fill(x - 8, y, x - 8 + 16 * Math.max(0, percent) / 100, y + 2, percent > 40 ? 0xFF5FD06A : 0xFFE05A5A);
    }
}
