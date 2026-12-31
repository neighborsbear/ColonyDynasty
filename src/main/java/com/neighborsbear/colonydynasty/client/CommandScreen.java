package com.neighborsbear.colonydynasty.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.neighborsbear.colonydynasty.core.Battle;
import com.neighborsbear.colonydynasty.core.Engine;
import com.neighborsbear.colonydynasty.core.Picking;
import com.neighborsbear.colonydynasty.core.Site;
import com.neighborsbear.colonydynasty.core.View;
import com.neighborsbear.colonydynasty.platform.BaseScreen;
import com.neighborsbear.colonydynasty.world.Sieges;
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
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
    /** 배치가 안 될 때의 빨강, 예약 상자의 옅은 선. */
    private static final int BAD = 0xFFE05A5A;
    private static final int FAINT = 0x88FFFFFF;
    /** 아래 줄의 단추 순서. 위는 병사 명령, 아래는 공성 무기 줄이다. */
    private static final String[] MAIN = {"attack", "defend", "escort", "retreat", "siege"};
    private static final String[] WEAPON = {"ram", "catapult", "tower", "ladder", "back"};

    /** 서버가 보낸 병사 한 명. entity가 -1이면 몸이 없다. */
    private record Man(int entity, long squad, String name, String role, int percent, String state, String order) {
    }

    /** 서버가 보낸 적 한 명. */
    private record Foe(int entity, int percent, boolean boss, boolean down) {
    }

    /** 분대 한 줄. */
    private record Band(long id, String name, int color) {
    }

    /** 서버가 보낸 공성 무기 한 대. entity가 -1이면 몸이 없다. */
    private record Machine(int id, Engine kind, String state, int percent, int[] spot, int facing, boolean foe, int entity, int pushers) {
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
    /** 공성 무기 목록, 가진 통나무와 끈과 철괴, 전투 중심. */
    private final List<Machine> machines = new ArrayList<>();
    private int[] stock = {0, 0, 0};
    private int battleX;
    private int battleZ;
    /** 고른 공성 무기의 번호. 병사를 고르면 null이다. */
    private Integer chosenEngine;
    /** 공성 줄을 펼쳤는지, 배치 중인 무기와 방향. */
    private boolean siegeRow;
    private Engine placing;
    private int placeFacing;
    /** 배치 판정: 마지막으로 본 자리와 종류, 판정한 클라이언트 틱, 결과와 까닭. */
    private int[] placeChecked;
    private Engine placeChecksKind;
    private int placeTick = -100;
    private Site.Reason placeReason = Site.Reason.OK;
    private boolean placeAfford = true;
    private Component placeWhy = Component.empty();
    private int clientTicks;
    /** 단추와 단추마다 마지막으로 건 설명 글. 같은 글이면 다시 걸지 않는다. */
    private final Map<String, Button> buttons = new HashMap<>();
    private final Map<String, String> tips = new HashMap<>();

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
        // 공성 무기와 가진 재료, 전투 중심
        machines.clear();
        ListTag machineRows = tag.getList("engines", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < machineRows.size(); i++) {
            CompoundTag row = machineRows.getCompound(i);
            Engine kind = Engine.byKey(row.getString("kind"));
            String state = row.getString("state");
            // 부서진 것과 끝난 것은 보이지 않는다
            if (kind == null || state.equals("DONE") || state.equals("LOST")) {
                continue;
            }
            machines.add(new Machine(row.getInt("id"), kind, state, row.getInt("percent"), row.getIntArray("spot"), row.getInt("facing"),
                    row.getBoolean("foe"), row.getInt("entity"), row.getInt("pushers")));
        }
        stock = tag.getIntArray("stock");
        if (stock.length < 3) {
            stock = new int[]{0, 0, 0};
        }
        battleX = tag.getInt("x");
        battleZ = tag.getInt("z");
        // 사라진 무기는 고른 것에서 뺀다
        if (chosenEngine != null && selectedMachine() == null) {
            chosenEngine = null;
        }
        refresh();
    }

    @Override
    protected void init() {
        super.init();
        if (camera == null && minecraft.player != null) {
            camera = new CommandCamera(minecraft, minecraft.player);
        }
        bottom = height - 22;
        // 단추 다섯이 겹치지 않도록 너비를 화면에 맞춘다
        int bw = Math.min(BUTTON, (width - 8 - 4 * GAP) / 5);
        left = (width - (5 * bw + 4 * GAP)) / 2;
        buttons.clear();
        tips.clear();
        int x = left;
        for (String key : MAIN) {
            button(key, x, bottom, bw, "gui.colonydynasty.command." + key + ".tip");
            x += bw + GAP;
        }
        x = left;
        for (String key : WEAPON) {
            button(key, x, bottom, bw, key.equals("back") ? "gui.colonydynasty.command.back.tip" : null);
            x += bw + GAP;
        }
        refresh();
    }

    /** 단추 하나를 만들어 둔다. 무기 단추의 설명은 refresh가 채운다. */
    private void button(String key, int x, int y, int bw, String tipKey) {
        Button.Builder builder = Button.builder(Component.translatable("gui.colonydynasty.command." + key), clicked -> press(key)).bounds(x, y, bw, 18);
        if (tipKey != null) {
            builder.tooltip(Tooltip.create(Component.translatable(tipKey)));
        }
        Button b = builder.build();
        buttons.put(key, b);
        addRenderableWidget(b);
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
            case "siege" -> {
                siegeRow = true;
                refresh();
            }
            case "back" -> {
                siegeRow = false;
                placing = null;
                refresh();
            }
            case "ram", "catapult", "tower", "ladder" -> startPlacing(Engine.byKey(key));
            default -> {
            }
        }
    }

    private void say(String key) {
        say(Component.translatable(key));
    }

    private void say(Component text) {
        tip = text;
        tipUntil = System.currentTimeMillis() + 2500;
    }

    @Override
    public void tick() {
        clientTicks++;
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
        drawMachines(graphics, partial);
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
        drawPlacing(graphics);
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
        // 알림 > 고른 무기의 조작 > 배치 중이면 배치 조작 > 평소 조작 설명 순서
        boolean telling = System.currentTimeMillis() < tipUntil;
        Machine picked = selectedMachine();
        String text = telling ? tip.getString() : picked != null ? machineLine(picked)
                : Component.translatable(placing != null ? "gui.colonydynasty.command.place_hint" : "gui.colonydynasty.command.hint").getString();
        String line = f.plainSubstrByWidth(text, width - 8);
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
        // 배치 중: 왼쪽은 예약, 오른쪽은 배치만 그만둔다. 화면은 닫지 않는다
        if (placing != null) {
            if (button == 0) {
                place(mx, my);
                return true;
            }
            if (button == 1) {
                placing = null;
                return true;
            }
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
                if (!hit.isEmpty()) {
                    chosenEngine = null;
                }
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
            // 병사가 없으면 우리 공성 무기를 고른다. 병사는 풀린다
            Machine machine = machineAt(mx, my);
            if (machine != null) {
                chosenEngine = machine.id();
                chosen = new HashSet<>();
                return;
            }
            if (mode == Picking.Mode.REPLACE) {
                chosen = new HashSet<>();
                chosenEngine = null;
            }
            return;
        }
        // 병사가 겹쳐 있으면 병사가 먼저다. 병사를 고르면 공성 무기는 풀린다
        chosenEngine = null;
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
        if (selectedMachine() != null) {
            orderMachine(mx, my);
            return;
        }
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
        chosenEngine = null;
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
        // 배치 중: ESC는 배치만 그만두고, R은 45도 돌린다
        if (placing != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                placing = null;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_R) {
                turn(1);
                return true;
            }
        }
        // 고른 공성 무기를 거둔다
        if (keyCode == GLFW.GLFW_KEY_DELETE && chosenEngine != null) {
            ClientViews.engineCancel(chosenEngine);
            chosenEngine = null;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_SPACE && camera != null) {
            camera.toBody();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_A && Screen.hasControlDown()) {
            chosen = new HashSet<>();
            chosenEngine = null;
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
        // 배치 중 Shift와 휠은 돌리기만 하고 카메라는 움직이지 않는다
        if (placing != null && Screen.hasShiftDown()) {
            turn(amount > 0 ? 1 : -1);
            return true;
        }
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

    // ---- 공성 무기 ----

    /** 모자란 재료 수: 통나무, 끈, 철괴 순. 크리에이티브는 모자람이 없다. */
    private int[] shortage(Engine kind) {
        int[] lack = new int[3];
        Player self = Minecraft.getInstance().player;
        if (self == null || self.isCreative()) {
            return lack;
        }
        lack[0] = Math.max(0, kind.logs - stock[0]);
        lack[1] = Math.max(0, kind.string - stock[1]);
        lack[2] = Math.max(0, kind.iron - stock[2]);
        return lack;
    }

    private boolean affordable(Engine kind) {
        for (int n : shortage(kind)) {
            if (n > 0) {
                return false;
            }
        }
        return true;
    }

    /** 재료 수를 글로 적는다. 0인 것은 뺀다. */
    private static String parts(int logs, int string, int iron) {
        List<String> out = new ArrayList<>();
        if (logs > 0) {
            out.add(Component.translatable("gui.colonydynasty.command.engine.part.logs", logs).getString());
        }
        if (string > 0) {
            out.add(Component.translatable("gui.colonydynasty.command.engine.part.string", string).getString());
        }
        if (iron > 0) {
            out.add(Component.translatable("gui.colonydynasty.command.engine.part.iron", iron).getString());
        }
        return String.join(", ", out);
    }

    /** 단추 줄을 맞춘다: 공성 줄을 펼칠지, 무기 단추의 켜짐과 설명. 단추는 새로 만들지 않고, 설명은 바뀔 때만 다시 건다. */
    private void refresh() {
        if (buttons.isEmpty()) {
            return;
        }
        for (String key : MAIN) {
            buttons.get(key).visible = !siegeRow;
        }
        for (String key : WEAPON) {
            buttons.get(key).visible = siegeRow;
        }
        for (Engine kind : Engine.values()) {
            Button b = buttons.get(kind.key());
            int[] lack = shortage(kind);
            b.active = affordable(kind);
            String text = Component.translatable("gui.colonydynasty.command.engine.tip",
                    Component.translatable("gui.colonydynasty.command.engine.cost", parts(kind.logs, kind.string, kind.iron)).getString(),
                    kind.pushers,
                    Component.translatable("gui.colonydynasty.command." + kind.key() + ".what").getString()).getString();
            if (!b.active) {
                text += "\n" + Component.translatable("gui.colonydynasty.command.engine.short", parts(lack[0], lack[1], lack[2])).getString();
            }
            setTip(b, kind.key(), text);
        }
    }

    private void setTip(Button b, String key, String text) {
        if (!text.equals(tips.get(key))) {
            tips.put(key, text);
            b.setTooltip(Tooltip.create(Component.literal(text)));
        }
    }

    /** 배치를 시작한다. 처음 방향은 카메라가 보는 쪽에 가장 가까운 것이다. */
    private void startPlacing(Engine kind) {
        if (kind == null || !affordable(kind)) {
            return;
        }
        placing = kind;
        placeFacing = facingToward();
        placeChecked = null;
    }

    /** 카메라가 보는 쪽에 가장 가까운 여덟 방향. 0은 +Z이고 앞은 (-sin(45f), cos(45f))다. */
    private int facingToward() {
        if (camera == null) {
            return 0;
        }
        return Math.floorMod((int) Math.round(camera.marker().getYRot() / 45.0), 8);
    }

    private void turn(int step) {
        if (placing != null) {
            placeFacing = Math.floorMod(placeFacing + step, 8);
        }
    }

    /** 배치 판정. 자리나 종류가 바뀌었거나, 강제이거나, 10틱이 지났을 때만 다시 한다. */
    private void judge(int[] spot, boolean force) {
        if (level == null || placing == null || spot == null) {
            return;
        }
        boolean changed = placeChecked == null || !Arrays.equals(spot, placeChecked) || placeChecksKind != placing;
        if (!force && !changed && clientTicks - placeTick < 10) {
            return;
        }
        placeChecked = spot.clone();
        placeChecksKind = placing;
        placeTick = clientTicks;
        placeReason = Sieges.check(level, battleX, battleZ, placing, spot[0], spot[1], spot[2]);
        placeAfford = affordable(placing);
        if (placeReason != Site.Reason.OK) {
            placeWhy = Sieges.why(placeReason);
        } else if (!placeAfford) {
            placeWhy = Component.translatable("message.colonydynasty.engine_cost");
        } else {
            placeWhy = Component.translatable("gui.colonydynasty.command.place_ok");
        }
    }

    /** 배치 중 왼쪽 누름: 설 수 있으면 예약한다. Shift를 누르고 있으면 배치를 이어간다. */
    private void place(double mx, double my) {
        int[] spot = ground(mx, my);
        if (spot == null) {
            say("gui.colonydynasty.command.place_none");
            return;
        }
        judge(spot, true);
        if (placeReason != Site.Reason.OK || !placeAfford) {
            say(placeWhy);
            return;
        }
        ClientViews.enginePlace(placing, spot, placeFacing);
        if (!Screen.hasShiftDown()) {
            placing = null;
        }
    }

    /** 고른 공성 무기. 사라졌으면 null이다. */
    private Machine selectedMachine() {
        if (chosenEngine == null) {
            return null;
        }
        for (Machine m : machines) {
            if (m.id() == chosenEngine) {
                return m;
            }
        }
        return null;
    }

    /** 우리 공성 무기의 몸이나 보이는 예약 상자 위에 있는 무기. 병사는 따로 본다. */
    private Machine machineAt(double mx, double my) {
        for (Machine m : machines) {
            if (m.foe()) {
                continue;
            }
            Entity body = body(m.entity());
            if (body != null && hit(body, mx, my)) {
                return m;
            }
            if (boxShown(m, body) && boxHit(m, mx, my)) {
                return m;
            }
        }
        return null;
    }

    /** 예약 상자를 그리는가: 아직 기다리는 중이거나 몸이 아직 자리에 닿지 않았으면 그린다. 적의 무기는 그리지 않는다. */
    private boolean boxShown(Machine m, Entity body) {
        if (m.foe()) {
            return false;
        }
        if (m.state().equals("WAITING") || body == null) {
            return true;
        }
        return Math.hypot(body.getX() - (m.spot()[0] + 0.5), body.getZ() - (m.spot()[2] + 0.5)) > 0.5;
    }

    /** 예약 상자의 화면 네모 안에 점이 있는가. 꼭짓점이 카메라 뒤에 있으면 없다고 본다. */
    private boolean boxHit(Machine m, double mx, double my) {
        if (view == null) {
            return false;
        }
        double[][] c = corners(m.spot()[0] + 0.5, m.spot()[1], m.spot()[2] + 0.5, m.kind().width, m.kind().height);
        double x0 = Double.MAX_VALUE;
        double y0 = Double.MAX_VALUE;
        double x1 = -Double.MAX_VALUE;
        double y1 = -Double.MAX_VALUE;
        for (double[] p : c) {
            if (p == null) {
                return false;
            }
            x0 = Math.min(x0, p[0]);
            y0 = Math.min(y0, p[1]);
            x1 = Math.max(x1, p[0]);
            y1 = Math.max(y1, p[1]);
        }
        return mx >= x0 - SLOP && mx < x1 + SLOP && my >= y0 - SLOP && my < y1 + SLOP;
    }

    /** 고른 공성 무기에 오른쪽 누름. 투석기는 적이나 땅을 목표로 하고, Shift를 누르면 옮긴다. 다른 무기는 땅으로 옮긴다. */
    private void orderMachine(double mx, double my) {
        Machine m = selectedMachine();
        if (m == null) {
            return;
        }
        if (m.kind() == Engine.CATAPULT) {
            Foe foe = foeAt(mx, my);
            if (foe != null) {
                ClientViews.engineAim(m.id(), null, foe.entity());
                return;
            }
        }
        if (m.kind() == Engine.CATAPULT && !Screen.hasShiftDown()) {
            int[] spot = ground(mx, my);
            if (spot != null) {
                marks.add(new double[]{spot[0] + 0.5, spot[1], spot[2] + 0.5, System.currentTimeMillis()});
                ClientViews.engineAim(m.id(), spot, -1);
            }
            return;
        }
        int[] spot = ground(mx, my);
        if (spot != null) {
            marks.add(new double[]{spot[0] + 0.5, spot[1], spot[2] + 0.5, System.currentTimeMillis()});
            ClientViews.engineMove(m.id(), spot, m.facing());
        }
    }

    /** 고른 공성 무기의 한 줄: 이름, 상태, 내구도, 미는 수, 할 수 있는 조작. */
    private String machineLine(Machine m) {
        String name = Component.translatable("gui.colonydynasty.command." + m.kind().key()).getString();
        String status = Component.translatable(m.state().equals("WAITING") ? "gui.colonydynasty.command.engine.waiting" : "gui.colonydynasty.command.engine.out").getString();
        String aim = m.kind() == Engine.CATAPULT ? "gui.colonydynasty.command.engine.op.aim" : "gui.colonydynasty.command.engine.op.move";
        String ops = Component.translatable("gui.colonydynasty.command.engine.op.cancel").getString() + ", " + Component.translatable(aim).getString();
        return Component.translatable("gui.colonydynasty.command.engine.info", name, status, m.percent(), m.pushers(), m.kind().pushers, ops).getString();
    }

    /** 공성 무기 그림. 나와 있으면 고리와 내구도 막대(적은 붉게), 예약된 자리는 옅은 상자. 고른 것은 흰색이다. */
    private void drawMachines(GuiGraphics graphics, float partial) {
        for (Machine m : machines) {
            Entity body = body(m.entity());
            boolean picked = chosenEngine != null && chosenEngine == m.id();
            if (boxShown(m, body)) {
                int color = picked ? WHITE : FAINT;
                box(graphics, m.spot()[0] + 0.5, m.spot()[1], m.spot()[2] + 0.5, m.kind().width, m.kind().height, color, 1);
                frontLine(graphics, m.spot()[0] + 0.5, m.spot()[1], m.spot()[2] + 0.5, m.kind().width, m.facing(), color, 1);
            }
            if (body != null) {
                ring(graphics, body, partial, picked ? WHITE : m.foe() ? FOE : SELF, Math.max(0.6, m.kind().width / 2 + 0.3), picked ? 2 : 1);
                bar(graphics, body, partial, m.percent());
            }
        }
    }

    /** 배치 중: 마우스가 가리키는 땅에 상자와 앞 표시를 그린다. 설 수 있으면 초록, 없으면 빨강과 까닭 한 줄. */
    private void drawPlacing(GuiGraphics graphics) {
        if (placing == null || view == null || inPanel(mouseX, mouseY)) {
            return;
        }
        int[] spot = ground(mouseX, mouseY);
        if (spot == null) {
            graphics.drawString(font, Component.translatable("gui.colonydynasty.command.place_none").getString(), mouseX + 12, mouseY + 8, SOFT, true);
            return;
        }
        judge(spot, false);
        boolean ok = placeReason == Site.Reason.OK && placeAfford;
        int color = ok ? SELF : BAD;
        box(graphics, spot[0] + 0.5, spot[1], spot[2] + 0.5, placing.width, placing.height, color, 2);
        frontLine(graphics, spot[0] + 0.5, spot[1], spot[2] + 0.5, placing.width, placeFacing, color, 2);
        graphics.drawString(font, placeWhy.getString(), mouseX + 12, mouseY + 8, color, true);
    }

    /** 상자의 여덟 꼭짓점을 화면에 비춘다. 밑면은 y, 높이는 h, 가로세로는 w다. 카메라 뒤는 null이다. */
    private double[][] corners(double x, double y, double z, double w, double h) {
        double half = w / 2;
        double[][] out = new double[8][];
        for (int i = 0; i < 8; i++) {
            out[i] = view.project(x + ((i & 1) == 0 ? -half : half), y + ((i & 4) == 0 ? 0 : h), z + ((i & 2) == 0 ? -half : half));
        }
        return out;
    }

    /** 상자의 모서리 열두 개를 선으로 그린다. 모서리는 꼭짓점 둘이 한 축만 다를 때다. */
    private void box(GuiGraphics graphics, double x, double y, double z, double w, double h, int color, int size) {
        if (view == null) {
            return;
        }
        double[][] c = corners(x, y, z, w, h);
        for (int i = 0; i < 8; i++) {
            for (int j = i + 1; j < 8; j++) {
                if (Integer.bitCount(i ^ j) == 1) {
                    line(graphics, c[i], c[j], color, size);
                }
            }
        }
    }

    /** 앞을 가리키는 선: 중심에서 앞 가장자리를 조금 넘어간다. 방향은 0이 +Z다. */
    private void frontLine(GuiGraphics graphics, double x, double y, double z, double w, int facing, int color, int size) {
        if (view == null) {
            return;
        }
        double a = Math.toRadians(45.0 * facing);
        double reach = w / 2 + 0.6;
        line(graphics, view.project(x, y + 0.05, z), view.project(x - Math.sin(a) * reach, y + 0.05, z + Math.cos(a) * reach), color, size);
    }

    /** 두 화면 점을 잇는 선. 한 점이라도 카메라 뒤면 그리지 않는다. 비스듬해도 끊기지 않도록 한 칸씩 찍는다. */
    private void line(GuiGraphics graphics, double[] a, double[] b, int color, int size) {
        if (a == null || b == null) {
            return;
        }
        double dx = b[0] - a[0];
        double dy = b[1] - a[1];
        int steps = (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)));
        // 카메라 가까이에서 튀는 점은 그리지 않는다
        if (steps > 4000) {
            return;
        }
        int n = Math.max(1, steps);
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            int px = (int) Math.round(a[0] + dx * t);
            int py = (int) Math.round(a[1] + dy * t);
            graphics.fill(px, py, px + size, py + size, color);
        }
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
