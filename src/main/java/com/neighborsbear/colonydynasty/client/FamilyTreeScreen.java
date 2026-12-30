package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.core.TreeLayout;
import com.neighborsbear.colonydynasty.core.TreeLayout.Bond;
import com.neighborsbear.colonydynasty.core.TreeLayout.Kind;
import com.neighborsbear.colonydynasty.core.TreeLayout.Kin;
import com.neighborsbear.colonydynasty.core.TreeLayout.Line;
import com.neighborsbear.colonydynasty.platform.BaseScreen;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 가계도. 혈연, 혼인, 입양으로 이어진 사람을 모두 보여 준다. 끌어서 움직이고 휠로 확대한다. 사람을 누르면 그 사람이 중심이 된다. */
public final class FamilyTreeScreen extends BaseScreen {
    private static final int FACE = 24;
    /** 머리글 아래, 가계도가 그려지기 시작하는 높이. */
    private static final int TOP = 32;
    private static final int BOTTOM = 14;
    private static final double[] ZOOMS = {0.12, 0.2, 0.33, 0.5, 0.75, 1, 1.5};
    private static final int PLAIN = 5;
    /** 이보다 작으면 얼굴과 글을 그리지 않는다. */
    private static final double READABLE = 0.5;
    /** 부모와 자식을 잇는 선. 옆 집안과 색이 달라 따라가기 쉽다. */
    private static final int[] COLORS = {0xFFE6D6AC, 0xFF8FC7E8, 0xFFB5DB8A, 0xFFE8B27A, 0xFFC9A6E8, 0xFF7FD6C2, 0xFFEFA6B8};
    private static final int MARRIED = 0xFFD8564A;
    private static final int ADOPTED = 0xFFF2C438;
    private static final int DIVORCED = 0xFFB9A5A0;
    private static final int LOVER = 0xFFF08FC0;

    /** 화면에 보일 때 받아 오는 얼굴과 설명. */
    private record Face(Mob person, List<Component> lines) {
    }

    final Screen parent;
    private final CompoundTag view;
    private final UUID center;
    private final List<CompoundTag> people;
    private final TreeLayout tree;
    private final Map<UUID, Face> faces;
    private final Set<UUID> asked = new HashSet<>();
    private int zoom = PLAIN;
    /** 화면 가운데에 놓인 가계도의 자리. */
    private double atX;
    private double atY;
    private boolean dragged;
    /** 누른 뒤 끌고 간 거리. 손이 조금 떨린 것은 끈 것으로 보지 않는다. */
    private double pulled;
    /** 눌러서 정보를 띄운 사람의 차례. 없으면 -1. */
    private int shown = -1;
    private Component header = Component.empty();
    private Component status = Component.empty();

    FamilyTreeScreen(CompoundTag view, Screen before) {
        super(Component.translatable("gui.colonydynasty.tree"));
        FamilyTreeScreen last = before instanceof FamilyTreeScreen tree ? tree : null;
        this.view = view;
        parent = last == null ? before : last.parent;
        faces = last == null ? new HashMap<>() : last.faces;
        zoom = last == null ? PLAIN : last.zoom;
        center = view.getUUID("center");
        people = view.getList("people", Tag.TAG_COMPOUND).stream().map(t -> (CompoundTag) t).toList();
        tree = new TreeLayout(people.stream().map(p -> new Kin(p.getIntArray("parents"), p.getIntArray("guardians"), p.getIntArray("partners"),
                p.getIntArray("exes"), p.getIntArray("lovers"))).toList());
        for (int i = 0; i < people.size(); i++) {
            if (people.get(i).getUUID("id").equals(center)) {
                atX = tree.x[i] + TreeLayout.WIDTH / 2.0;
                atY = tree.y[i] + TreeLayout.HEIGHT / 2.0;
            }
        }
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.translatable("gui.colonydynasty.realm"), button -> ClientViews.askBoard("realm"))
                .bounds(width - 50, 2, 48, 15).build());
        List<Component> texts = ClientViews.lines(view, "header");
        header = texts.isEmpty() ? title : texts.get(0);
        // 위신, 통치자, 후계자, 계승법을 한 줄로 잇는다
        var joined = Component.empty();
        for (int i = 1; i < texts.size(); i++) {
            joined.append(i == 1 ? "" : "  ·  ").append(texts.get(i));
        }
        status = joined;
    }

    void addFaces(CompoundTag tag) {
        for (Tag entry : tag.getList("faces", Tag.TAG_COMPOUND)) {
            CompoundTag face = (CompoundTag) entry;
            faces.put(face.getUUID("id"), new Face(McaLooks.create(Minecraft.getInstance().level, face.getCompound("look"), face.getBoolean("child")), ClientViews.lines(face, "lines")));
        }
    }

    // ---- 자리 ----

    private double scale() {
        return ZOOMS[zoom];
    }

    private int screenX(double x) {
        return (int) Math.floor((x - atX) * scale() + width / 2.0);
    }

    private int screenY(double y) {
        return (int) Math.floor((y - atY) * scale() + (TOP + height - BOTTOM) / 2.0);
    }

    /** 마우스 밑에 있는 사람의 차례. 없으면 -1. */
    private int hovered(double mouseX, double mouseY) {
        if (mouseY < TOP || mouseY >= height - BOTTOM) {
            return -1;
        }
        double x = (mouseX - width / 2.0) / scale() + atX;
        double y = (mouseY - (TOP + height - BOTTOM) / 2.0) / scale() + atY;
        for (int i = 0; i < people.size(); i++) {
            if (x >= tree.x[i] && x < tree.x[i] + TreeLayout.WIDTH && y >= tree.y[i] && y < tree.y[i] + TreeLayout.HEIGHT) {
                return i;
            }
        }
        return -1;
    }

    // ---- 그리기 ----

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        g.drawCenteredString(font, header, width / 2, 8, 0xFFFFFF);
        g.drawCenteredString(font, status, width / 2, 20, 0xD8D8D8);
        int more = view.getInt("more");
        g.drawCenteredString(font, more > 0 ? Component.translatable("gui.colonydynasty.tree.more", more) : Component.translatable("gui.colonydynasty.tree.how"), width / 2, height - 11, 0xB8B8B8);
        int over = hovered(mouseX, mouseY);
        g.enableScissor(0, TOP, width, height - BOTTOM);
        // 마우스를 올린 사람의 집안이 맨 위에 진하게 보인다
        for (Line line : tree.lines) {
            if (over < 0 || !tree.bonds.get(line.bond()).has(over)) {
                line(g, line, over >= 0);
            }
        }
        for (Line line : tree.lines) {
            if (over >= 0 && tree.bonds.get(line.bond()).has(over)) {
                line(g, line, false);
            }
        }
        List<UUID> wanted = new ArrayList<>();
        for (int i = 0; i < people.size(); i++) {
            int left = screenX(tree.x[i]);
            int top = screenY(tree.y[i]);
            int right = screenX(tree.x[i] + TreeLayout.WIDTH);
            int bottom = screenY(tree.y[i] + TreeLayout.HEIGHT);
            if (right > 0 && left < width && bottom > TOP && top < height - BOTTOM) {
                UUID id = people.get(i).getUUID("id");
                if ((scale() >= READABLE || i == over) && !faces.containsKey(id) && wanted.size() < 40 && asked.add(id)) {
                    wanted.add(id);
                }
                draw(g, people.get(i), left, top, right, bottom, i == over);
            }
        }
        g.disableScissor();
        legend(g);
        if (!wanted.isEmpty()) {
            ClientViews.askFaces(wanted);
        }
    }

    private void line(GuiGraphics g, Line line, boolean faint) {
        Bond bond = tree.bonds.get(line.bond());
        Kind kind = bond.kind();
        int color = switch (kind) {
            case MARRIED -> MARRIED;
            case ADOPTED -> ADOPTED;
            case DIVORCED -> DIVORCED;
            case LOVER -> LOVER;
            default -> COLORS[line.bond() % COLORS.length];
        };
        color = faint ? color & 0x00FFFFFF | 0x50000000 : color;
        int left = screenX(Math.min(line.x1(), line.x2()));
        int right = screenX(Math.max(line.x1(), line.x2())) + 1;
        int top = screenY(Math.min(line.y1(), line.y2()));
        int bottom = screenY(Math.max(line.y1(), line.y2())) + 1;
        if (right < 0 || left > width || bottom < TOP || top > height) {
            return;
        }
        boolean level = line.y1() == line.y2();
        boolean readable = scale() >= READABLE;
        int thick = kind == Kind.MARRIED ? (readable ? 3 : 2) : 1;
        // 입양은 긴 파선, 이혼은 점선, 나머지는 실선이다
        int on = kind == Kind.ADOPTED ? 7 : kind == Kind.DIVORCED ? 2 : 0;
        int period = kind == Kind.ADOPTED ? 10 : kind == Kind.DIVORCED ? 5 : 0;
        int from = Math.max(level ? left : top, 0);
        int to = Math.min(level ? right : bottom, level ? width : height);
        stroke(g, level, from, to, level ? top : left, thick, on, period, color);
        // 자식 상자에 닿는 선 끝에는 아래로 향한 화살표를 그린다. 작게 보일 때는 그리지 않는다
        if (line.tip() && readable) {
            int cx = screenX(line.x1());
            int ty = screenY(line.y2());
            arrow(g, cx, ty, color);
        }
    }

    /** 끝이 bottom에 닿는, 아래로 향한 화살표. */
    private static void arrow(GuiGraphics g, int middle, int bottom, int color) {
        g.fill(middle - 2, bottom - 3, middle + 3, bottom - 2, color);
        g.fill(middle - 1, bottom - 2, middle + 2, bottom - 1, color);
        g.fill(middle, bottom - 1, middle + 1, bottom, color);
    }

    /** 선을 그린다. on칸 그리고 period칸마다 다시 그린다. period가 0이면 실선이다. */
    private static void stroke(GuiGraphics g, boolean level, int from, int to, int at, int thick, int on, int period, int color) {
        if (period == 0) {
            paint(g, level, from, to, at, thick, color);
            return;
        }
        for (int p = from - Math.floorMod(from, period); p < to; p += period) {
            int start = Math.max(p, from);
            int end = Math.min(p + on, to);
            if (start < end) {
                paint(g, level, start, end, at, thick, color);
            }
        }
    }

    private static void paint(GuiGraphics g, boolean level, int start, int end, int middle, int thick, int color) {
        int at = middle - thick / 2;
        if (level) {
            g.fill(start, at, end, at + thick, color);
        } else {
            g.fill(at, start, at + thick, end, color);
        }
    }

    /** 이 가계도에 실제로 있는 선 종류만, 왼쪽 아래에 견본과 글로 적는다. */
    private void legend(GuiGraphics g) {
        List<Kind> kinds = new ArrayList<>();
        for (Kind kind : List.of(Kind.MARRIED, Kind.DIVORCED, Kind.LOVER, Kind.BLOOD, Kind.ADOPTED)) {
            if (tree.bonds.stream().anyMatch(b -> b.kind() == kind)) {
                kinds.add(kind);
            }
        }
        for (int i = 0; i < kinds.size(); i++) {
            Kind kind = kinds.get(i);
            int y = height - 24 - (kinds.size() - 1 - i) * 11;
            int thick = kind == Kind.MARRIED ? 3 : 1;
            int on = kind == Kind.ADOPTED ? 7 : kind == Kind.DIVORCED ? 2 : 0;
            int period = kind == Kind.ADOPTED ? 10 : kind == Kind.DIVORCED ? 5 : 0;
            int color = switch (kind) {
                case MARRIED -> MARRIED;
                case ADOPTED -> ADOPTED;
                case DIVORCED -> DIVORCED;
                case LOVER -> LOVER;
                default -> COLORS[0];
            };
            if (kind == Kind.BLOOD || kind == Kind.ADOPTED) {
                // 자식 선은 가계도에서처럼 옆으로 가다 아래로 꺾여 화살표로 끝난다
                stroke(g, true, 8, 21, y, thick, on, period, color);
                stroke(g, false, y, y + 9, 21, thick, 0, 0, color);
                arrow(g, 21, y + 9, color);
            } else {
                stroke(g, true, 8, 24, y + 4, thick, on, period, color);
            }
            String key = switch (kind) {
                case MARRIED -> "married";
                case DIVORCED -> "divorced";
                case LOVER -> "lover";
                case ADOPTED -> "adopted";
                default -> "child";
            };
            g.drawString(font, Component.translatable("gui.colonydynasty.tree." + key), 28, y, 0xFFE0E0E0, false);
        }
    }

    private void draw(GuiGraphics g, CompoundTag person, int left, int top, int right, int bottom, boolean hovered) {
        boolean alive = person.getBoolean("alive");
        boolean middle = person.getUUID("id").equals(center);
        int border = middle ? 0xFFF2C438 : hovered ? 0xFFFFFFFF : person.getBoolean("female") ? 0xFFB06A9A : 0xFF5C86B4;
        int edge = middle ? 2 : 1;
        g.fill(left - edge, top - edge, right + edge, bottom + edge, border);
        g.fill(left, top, right, bottom, scale() < READABLE ? border : alive ? 0xFFEBDDB9 : 0xFF9A958A);
        if (scale() < READABLE) {
            return;
        }
        double scale = scale();
        int face = (int) (FACE * scale);
        g.fill(left + 1, top + 1, left + 1 + face, bottom - 1, alive ? 0xFF7F918B : 0xFF55534E);
        Face known = faces.get(person.getUUID("id"));
        if (known != null && known.person != null) {
            // 얼굴과 어깨만 보이게 발을 상자 아래에 둔다
            int size = (int) (26 * scale);
            int foot = top + (int) (13 * scale) + (int) (known.person.getEyeHeight() * size);
            drawPerson(g, known.person, left + 1, Math.max(TOP, top + 1), left + 1 + face, Math.min(height - BOTTOM, bottom - 1), foot, size, left + 1 + face / 2, top + (int) (13 * scale));
        }
        boolean ruler = person.getBoolean("ruler");
        Component mark = ruler ? Component.translatable("gui.colonydynasty.ruler") : person.getBoolean("player") ? Component.translatable("gui.colonydynasty.you")
                : !alive ? Component.translatable("gui.colonydynasty.dead") : person.getInt("generation") > 0 ? Component.translatable("gui.colonydynasty.generation", person.getInt("generation")) : Component.empty();
        int room = TreeLayout.WIDTH - FACE - 6;
        String[] words = person.getString("name").split(" ", 2);
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale((float) scale, (float) scale, 1);
        g.drawString(font, font.plainSubstrByWidth(words[0], room), FACE + 4, 3, Paper.INK, false);
        if (words.length > 1) {
            g.drawString(font, font.plainSubstrByWidth(words[1], room), FACE + 4, 12, Paper.SOFT_INK, false);
        }
        g.drawString(font, mark, FACE + 4, 21, ruler ? 0xFF9A6A00 : Paper.SOFT_INK, false);
        g.pose().popPose();
    }

    @Override
    protected void drawFront(GuiGraphics g, int mouseX, int mouseY) {
        SealBadge.draw(g, font, SealBadge.of(view), width - 8, 20, mouseX, mouseY);
        int over = hovered(mouseX, mouseY);
        if (over != shown) {
            shown = -1; // 마우스가 벗어나면 정보도 사라진다
        }
        if (shown >= 0) {
            Face face = faces.get(people.get(over).getUUID("id"));
            g.renderComponentTooltip(font, face == null ? List.of(Component.literal(people.get(over).getString("name"))) : face.lines, mouseX, mouseY);
        }
    }

    // ---- 조작 ----

    @Override
    public boolean scrolled(double amount) {
        Minecraft mc = Minecraft.getInstance();
        double mouseX = mc.mouseHandler.xpos() * width / mc.getWindow().getScreenWidth() - width / 2.0;
        double mouseY = mc.mouseHandler.ypos() * height / mc.getWindow().getScreenHeight() - (TOP + height - BOTTOM) / 2.0;
        double before = scale();
        zoom = Math.max(0, Math.min(ZOOMS.length - 1, zoom + (int) Math.signum(amount)));
        // 마우스 밑의 자리가 그대로 있게 한다
        atX += mouseX / before - mouseX / scale();
        atY += mouseY / before - mouseY / scale();
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        atX -= dragX / scale();
        atY -= dragY / scale();
        pulled += Math.abs(dragX) + Math.abs(dragY);
        dragged = pulled > 3;
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        dragged = false;
        pulled = 0;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        int over = dragged ? -1 : hovered(mouseX, mouseY);
        if (over >= 0 && button == 0) {
            shown = shown == over ? -1 : over;
            return true;
        }
        if (over >= 0 && button == 1 && !people.get(over).getUUID("id").equals(center)) {
            ClientViews.askTree(people.get(over).getUUID("id"));
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent instanceof CitizenScreen ? parent : null);
    }
}
