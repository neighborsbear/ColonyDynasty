package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.core.Picking;
import com.neighborsbear.colonydynasty.core.Squad;
import com.neighborsbear.colonydynasty.core.Voyage;
import com.neighborsbear.colonydynasty.platform.BaseScreen;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Mob;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 사람 고르기 화면. 원정 팀, 분대, 전투에서 데려갈 사람을 고를 때 쓴다.
 * 위의 세 줄은 목록을 내려도 그대로 있다. 왼쪽 줄은 기억한 팀이나 분대이고, 누르면 그 사람들이 한꺼번에 골라진다.
 */
public final class RosterScreen extends BaseScreen {
    private static final int CELL_W = 100;
    private static final int CELL_H = 32;
    private static final int GAP = 3;
    private static final int FACE = 26;
    private static final int STEP = 16;
    private static final int LINE = 18;
    /** 이만큼 끌면 누른 것이 아니라 상자다. */
    private static final int SLACK = 3;
    private static final String[] ROLES = {"all", "melee", "archer", "healer", "civil"};
    private static final String[] SORTS = {"name", "ability", "chosen"};
    private static final int[] PALETTE = {0xFFB84A4A, 0xFFD9822B, 0xFFE0C23A, 0xFF7FB23A, 0xFF3A9B4E, 0xFF35A3A3, 0xFF3A7FC4, 0xFF4A56C9,
            0xFF7A4AC4, 0xFFB04AA8, 0xFF8A5A3A, 0xFF6B6B6B, 0xFFE8E8E8, 0xFF2B2B2B, 0xFFF08CA0, 0xFF9FD9C7};
    /** 받은 얼굴. 화면을 다시 열어도 다시 묻지 않게 이어 쓴다. */
    private final Map<UUID, Mob> faces;
    private final Set<UUID> asked = new HashSet<>();

    /** 목록의 한 사람. */
    private record Entry(UUID id, String name, String colony, String role, int might, int wit, int finesse, double trek, double sail, String status, long squad, String draft) {
        boolean ok() {
            return status.equals("ok");
        }
    }

    /** 왼쪽 줄 하나: 기억한 팀, 지난 구성, 분대. */
    private static final class Side {
        final long id;
        final String name;
        final int color;
        final List<UUID> people;
        final boolean team;
        boolean favorite;

        Side(long id, String name, int color, List<UUID> people, boolean team) {
            this.id = id;
            this.name = name;
            this.color = color;
            this.people = people;
            this.team = team;
        }
    }

    private final Screen parent;
    private final String purpose;
    private final String kind;
    private final UUID land;
    private final List<Entry> people = new ArrayList<>();
    private final Map<UUID, Entry> byId = new HashMap<>();
    private final Map<Long, Integer> squadColor = new HashMap<>();
    private final List<Side> sides = new ArrayList<>();
    private final Map<String, Button> trips = new HashMap<>();
    private Set<UUID> chosen = new LinkedHashSet<>();
    private long squad;
    private long party;
    private int color;
    private int role;
    private int sort;
    private int scroll;
    private int sideScroll;
    private int columns = 1;
    private int left;
    private int top;
    private int right;
    private int bottom;
    private int sideLeft;
    private int sideRight;
    private String query = "";
    private String name = "";
    private EditBox nameBox;
    private UUID anchor;
    private List<UUID> visible = new ArrayList<>();
    private List<Picking.Cell> cells = new ArrayList<>();
    /** 목록에서 누르고 있는지, 그리고 상자가 될 만큼 끌었는지. */
    private boolean pressed;
    private boolean boxing;
    private int startX;
    private int startY;
    private int endX;
    private int endY;
    private Picking.Mode mode = Picking.Mode.REPLACE;
    private Component note = Component.empty();

    public RosterScreen(CompoundTag tag, Screen last) {
        super(Component.translatable("screen.colonydynasty.roster_" + tag.getString("purpose")));
        purpose = tag.getString("purpose");
        RosterScreen before = last instanceof RosterScreen roster ? roster : null;
        faces = before == null ? new HashMap<>() : before.faces;
        // 같은 화면을 새로 받은 것이면 그 화면이 돌아갈 곳으로 돌아간다
        parent = before != null && before.purpose.equals(purpose) ? before.parent : last;
        kind = tag.getString("kind");
        land = tag.hasUUID("land") ? tag.getUUID("land") : null;
        squad = tag.getLong("squad");
        party = tag.getLong("party");
        for (Tag each : tag.getList("people", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) each;
            Entry entry = new Entry(t.getUUID("id"), t.getString("name"), t.getString("colony"), t.getString("role").toLowerCase(Locale.ROOT), t.getInt("might"),
                    t.getInt("wit"), t.getInt("finesse"), t.getDouble("trek"), t.getDouble("sail"), t.getString("status"), t.getLong("squad"), t.getString("draft"));
            people.add(entry);
            byId.put(entry.id(), entry);
            if (t.getBoolean("chosen") && can(entry)) {
                chosen.add(entry.id());
            }
        }
        for (Tag each : tag.getList("parties", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) each;
            Side side = new Side(t.getLong("id"), t.getString("name"), 0, uuids(t.getList("people", Tag.TAG_STRING)), true);
            side.favorite = t.getBoolean("favorite");
            sides.add(side);
        }
        if (is("battle") && !tag.getList("last", Tag.TAG_STRING).isEmpty()) {
            sides.add(new Side(0, Component.translatable("text.colonydynasty.roster_last").getString(), -1, uuids(tag.getList("last", Tag.TAG_STRING)), false));
        }
        for (Tag each : tag.getList("squads", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) each;
            long id = t.getLong("id");
            squadColor.put(id, t.getInt("color"));
            sides.add(new Side(id, t.getString("name"), t.getInt("color"), people.stream().filter(p -> p.squad() == id).map(Entry::id).toList(), false));
        }
        if (is("squad")) {
            edit(squad);
        } else if (party != 0) {
            sides.stream().filter(side -> side.team && side.id == party).findFirst().ifPresent(this::load);
        }
    }

    private static List<UUID> uuids(ListTag list) {
        List<UUID> ids = new ArrayList<>();
        list.forEach(entry -> ids.add(UUID.fromString(entry.getAsString())));
        return ids;
    }

    private boolean is(String other) {
        return purpose.equals(other);
    }

    /** 고를 수 있는 사람인지. 분대에는 다쳤거나 여행 중인 사람도 넣는다. */
    private boolean can(Entry entry) {
        return entry != null && (entry.ok() || is("squad") && !entry.status().equals("child"));
    }

    // ---- 서버의 답 ----

    void addFaces(CompoundTag tag) {
        for (Tag entry : tag.getList("faces", Tag.TAG_COMPOUND)) {
            CompoundTag face = (CompoundTag) entry;
            faces.put(face.getUUID("id"), McaLooks.create(Minecraft.getInstance().level, face.getCompound("look"), face.getBoolean("child")));
        }
    }

    void answer(Component text, boolean close) {
        note = text;
        if (close) {
            // 떠났거나 싸움이 시작되었으니 게임으로 돌아간다
            Minecraft.getInstance().setScreen(null);
        }
    }

    // ---- 왼쪽 줄 ----

    /** 기억한 팀을 고른다. 지금 갈 수 있는 사람만 골라지고, 빠진 사람과 까닭을 알려 준다. */
    private void load(Side side) {
        chosen = new LinkedHashSet<>();
        List<String> missing = new ArrayList<>();
        for (UUID id : side.people) {
            Entry entry = byId.get(id);
            if (can(entry)) {
                chosen.add(id);
            } else if (entry != null) {
                missing.add(entry.name() + "(" + Component.translatable("status.colonydynasty." + entry.status()).getString() + ")");
            }
        }
        long gone = side.people.stream().filter(id -> !byId.containsKey(id)).count();
        MutableComponent text = Component.empty();
        if (!missing.isEmpty()) {
            text.append(Component.translatable("text.colonydynasty.roster_missing", String.join(", ", missing)));
        }
        if (gone > 0) {
            text.append(missing.isEmpty() ? "" : " ").append(Component.translatable("text.colonydynasty.roster_gone", gone));
        }
        note = text;
        if (side.team) {
            party = side.id;
            rename(side.name);
        }
    }

    /** 분대 화면에서 고칠 분대를 고른다. 0이면 새 분대다. */
    private void edit(long id) {
        squad = id;
        Side side = sides.stream().filter(s -> s.id == id && id != 0).findFirst().orElse(null);
        chosen = new LinkedHashSet<>(side == null ? List.of() : side.people);
        color = side == null ? sides.size() % Squad.COLORS : side.color;
        rename(side == null ? "" : side.name);
        note = Component.empty();
    }

    private void rename(String text) {
        name = text;
        if (nameBox != null) {
            nameBox.setValue(text);
        }
    }

    private boolean clickSide(double mouseX, double mouseY) {
        if (sideRight <= sideLeft || mouseX < sideLeft || mouseX >= sideRight || mouseY < top || mouseY >= bottom) {
            return false;
        }
        int index = (int) (mouseY - top + sideScroll) / LINE;
        if (index >= sides.size()) {
            return true;
        }
        Side side = sides.get(index);
        if (side.team) {
            if (mouseX >= sideRight - 11) {
                sides.remove(side);
                party(side, "party_del");
                if (party == side.id) {
                    party = 0;
                }
            } else if (mouseX < sideLeft + 12) {
                side.favorite = !side.favorite;
                party(side, "party_fav");
            } else {
                load(side);
            }
        } else if (is("squad")) {
            edit(side.id);
        } else if (side.id == 0) {
            load(side);
        } else {
            // 전투에 데려갈 분대: 누르면 분대가 통째로 들어가고, 모두 들어 있으면 빠진다
            Set<UUID> members = new LinkedHashSet<>(side.people.stream().filter(id -> can(byId.get(id))).toList());
            chosen = Picking.apply(chosen, members, chosen.containsAll(members) ? Picking.Mode.REMOVE : Picking.Mode.ADD);
        }
        changed();
        return true;
    }

    private static void party(Side side, String act) {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "roster_party");
        tag.putLong("party", side.id);
        tag.putString("act", act);
        Net.toServer(tag);
    }

    // ---- 배치 ----

    @Override
    protected void init() {
        int x = 14;
        int inner = width - 28;
        trips.clear();
        nameBox = null;
        // 첫 줄: 제목과 고른 수, 닫기. 둘째 줄: 보내기나 시작이나 분대 고치기. 셋째 줄: 거르기
        List<Button> first = new ArrayList<>();
        if (is("voyage")) {
            for (String act : List.of("trek_1", "trek_2", "trek_3", "sail_1", "sail_2", "sail_3")) {
                Button button = Button.builder(Component.translatable("act.colonydynasty." + act), b -> send("send", act)).size(60, 18).build();
                trips.put(act, button);
                first.add(button);
            }
        } else if (is("battle")) {
            first.add(button("roster_start", b -> start()));
            first.add(button("roster_half", b -> half()));
            first.add(button("roster_save", b -> Net.toServer(result())));
            first.add(button("roster_squads", b -> open("squad")));
        } else {
            first.add(button("roster_save", b -> Net.toServer(result())));
            first.add(button("roster_new_squad", b -> {
                edit(0);
                changed();
            }));
            first.add(button("roster_color", b -> color = (color + 1) % Squad.COLORS));
            first.add(button("roster_delete", b -> {
                if (squad != 0) {
                    send("delete", null);
                }
            }));
        }
        row(first, x, 26, inner);
        addRenderableWidget(Button.builder(Component.translatable("button.colonydynasty.roster_close"), b -> onClose()).bounds(x + inner - 44, 9, 44, 15).build());
        if (!is("battle")) {
            nameBox = new EditBox(font, x + inner - 44 - 104, 10, 100, 13, Component.translatable("hint.colonydynasty.roster_name"));
            nameBox.setMaxLength(Squad.NAME_MAX);
            nameBox.setHint(Component.translatable("hint.colonydynasty.roster_name"));
            nameBox.setValue(name);
            nameBox.setResponder(text -> name = text);
            addRenderableWidget(nameBox);
        }
        int part = inner / 6;
        EditBox search = new EditBox(font, x + 1, 47, part * 2 - 4, 14, Component.translatable("hint.colonydynasty.roster_search"));
        search.setHint(Component.translatable("hint.colonydynasty.roster_search"));
        search.setValue(query);
        search.setResponder(text -> {
            query = text;
            refresh();
        });
        addRenderableWidget(search);
        List<Button> second = new ArrayList<>();
        second.add(Button.builder(label("role", ROLES[role]), b -> {
            role = (role + 1) % ROLES.length;
            b.setMessage(label("role", ROLES[role]));
            refresh();
        }).size(60, 18).build());
        second.add(Button.builder(label("sort", SORTS[sort]), b -> {
            sort = (sort + 1) % SORTS.length;
            b.setMessage(label("sort", SORTS[sort]));
            refresh();
        }).size(60, 18).build());
        second.add(button("roster_all", b -> all()));
        second.add(button("roster_none", b -> {
            chosen = new LinkedHashSet<>();
            changed();
        }));
        if (is("voyage")) {
            second.add(button("roster_keep", b -> send("keep", null)));
        }
        row(second, x + part * 2, 46, inner - part * 2);
        top = 76;
        bottom = height - 14;
        sideLeft = x;
        sideRight = sides.isEmpty() ? x : x + Math.min(110, inner / 3);
        left = sides.isEmpty() ? x : sideRight + 4;
        right = x + inner;
        columns = Math.max(1, (right - left + GAP) / (CELL_W + GAP));
        refresh();
        changed();
    }

    private static Component label(String what, String key) {
        return Component.translatable("button.colonydynasty.roster_" + what, Component.translatable(what + ".colonydynasty." + key));
    }

    private static Button button(String key, Button.OnPress press) {
        return Button.builder(Component.translatable("button.colonydynasty." + key), press).size(60, 18).build();
    }

    /** 버튼들을 한 줄에 같은 너비로 놓는다. */
    private void row(List<Button> buttons, int x, int y, int w) {
        int each = (w - (buttons.size() - 1) * 2) / buttons.size();
        for (int i = 0; i < buttons.size(); i++) {
            Button button = buttons.get(i);
            button.setX(x + i * (each + 2));
            button.setY(y);
            button.setWidth(each);
            addRenderableWidget(button);
        }
    }

    // ---- 고르기 ----

    /** 거르기와 차례를 바꾼 뒤 보이는 사람과 칸의 자리를 다시 셈한다. */
    private void refresh() {
        String text = query.trim().toLowerCase(Locale.ROOT);
        Comparator<Entry> order = switch (SORTS[sort]) {
            case "ability" -> Comparator.comparingDouble((Entry entry) -> -strength(entry));
            case "chosen" -> Comparator.comparing((Entry entry) -> !chosen.contains(entry.id()));
            default -> Comparator.comparing((Entry entry) -> !can(entry));
        };
        visible = people.stream().filter(entry -> role == 0 || entry.role().equals(ROLES[role]))
                .filter(entry -> text.isEmpty() || entry.name().toLowerCase(Locale.ROOT).contains(text) || entry.colony().toLowerCase(Locale.ROOT).contains(text))
                .sorted(order.thenComparing(Entry::name)).map(Entry::id).toList();
        cells = new ArrayList<>();
        for (int i = 0; i < visible.size(); i++) {
            cells.add(new Picking.Cell(i, (i % columns) * (CELL_W + GAP), (i / columns) * (CELL_H + GAP), CELL_W, CELL_H));
        }
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
    }

    private double strength(Entry entry) {
        return is("voyage") ? entry.trek() + entry.sail() : entry.might();
    }

    private int maxScroll() {
        int rows = (visible.size() + columns - 1) / columns;
        return Math.max(0, rows * (CELL_H + GAP) - GAP - (bottom - top));
    }

    /** 고른 사람이 바뀌었다. 원정 버튼의 확률과 비용을 다시 쓴다. */
    private void changed() {
        int n = chosen.size();
        trips.forEach((act, button) -> {
            button.active = n > 0;
            Voyage.Kind trip = act.startsWith("sail") ? Voyage.Kind.SAIL : Voyage.Kind.TREK;
            int reach = act.charAt(act.length() - 1) - '0';
            double skill = chosen.stream().map(byId::get).mapToDouble(entry -> trip == Voyage.Kind.SAIL ? entry.sail() : entry.trek()).average().orElse(50);
            button.setTooltip(Tooltip.create(n == 0 ? Component.translatable("text.colonydynasty.roster_no_team")
                    : Component.translatable("text.colonydynasty.roster_odds", percent(Voyage.success(skill, n)), percent(Voyage.any(Voyage.hurt(reach, skill, n), n)),
                    percent(Voyage.any(Voyage.lost(reach, skill, n), n)), Voyage.days(reach), Voyage.gold(trip, reach, n))));
        });
    }

    private static String percent(double value) {
        return Math.round(value * 100) + "%";
    }

    /** 칸 번호를 사람으로 바꾼다. 고를 수 없는 사람은 빠진다. */
    private Set<UUID> people(Set<Long> indexes) {
        Set<UUID> out = new LinkedHashSet<>();
        for (int i = 0; i < visible.size(); i++) {
            if (indexes.contains((long) i) && can(byId.get(visible.get(i)))) {
                out.add(visible.get(i));
            }
        }
        return out;
    }

    private void all() {
        chosen = Picking.apply(chosen, new LinkedHashSet<>(visible.stream().filter(id -> can(byId.get(id))).toList()), Picking.Mode.ADD);
        changed();
    }

    /** 센 사람부터 절반(올림)만 데려간다. */
    private void half() {
        List<UUID> strong = people.stream().filter(this::can).sorted(Comparator.comparingInt((Entry entry) -> -entry.might())).map(Entry::id).toList();
        chosen = new LinkedHashSet<>(strong.subList(0, (strong.size() + 1) / 2));
        changed();
    }

    /** 지금 끌고 있는 상자까지 넣은 결과. */
    private Set<UUID> preview() {
        return boxing ? Picking.apply(chosen, people(Picking.inBox(cells, startX, startY, endX, endY)), mode) : chosen;
    }

    // ---- 보내기 ----

    private CompoundTag result() {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "roster_pick");
        tag.putString("purpose", purpose);
        tag.putLong("squad", squad);
        tag.putLong("party", party);
        tag.putInt("color", color);
        String text = name.trim();
        tag.putString("name", text.isEmpty() && is("squad") ? Component.translatable("text.colonydynasty.squad").getString() : text);
        ListTag picks = new ListTag();
        chosen.forEach(id -> picks.add(StringTag.valueOf(id.toString())));
        tag.put("people", picks);
        return tag;
    }

    private void send(String what, String act) {
        CompoundTag tag = result();
        if (act == null) {
            tag.putBoolean(what, true);
        } else {
            tag.putString(what, act);
        }
        Net.toServer(tag);
    }

    private void start() {
        if (land != null) {
            CompoundTag tag = result();
            tag.putUUID("land", land);
            tag.putString("kind", kind);
            Net.toServer(tag);
        }
    }

    private void open(String other) {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "roster_open");
        tag.putString("purpose", other);
        if (other.equals(purpose)) {
            tag.putString("kind", kind);
            if (land != null) {
                tag.putUUID("land", land);
            }
        }
        Net.toServer(tag);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
        if (parent instanceof RosterScreen roster) {
            // 분대가 바뀌었을 수 있으니 다시 받는다
            roster.open(roster.purpose);
        }
    }

    // ---- 그리기 ----

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        Paper.panel(g, 8, 6, width - 16, height - 12);
        int room = (nameBox == null ? width - 14 - 48 : nameBox.getX() - 4) - 14;
        Component head = getTitle().copy().append("  ").append(Component.translatable("text.colonydynasty.roster_count", chosen.size(), people.size()));
        g.drawString(font, font.plainSubstrByWidth(head.getString(), room), 14, 13, Paper.INK, false);
        if (is("squad")) {
            g.fill(nameBox.getX() - 12, 11, nameBox.getX() - 3, 22, Paper.EDGE);
            g.fill(nameBox.getX() - 11, 12, nameBox.getX() - 4, 21, paint(color));
        }
        g.drawString(font, font.plainSubstrByWidth(note.getString().isEmpty() ? Component.translatable("text.colonydynasty.roster_help").getString() : note.getString(), width - 28), 14, 66, Paper.SOFT_INK, false);
        if (sideRight > sideLeft) {
            drawSides(g, mouseX, mouseY);
        }
        if (boxing) {
            // 가장자리까지 끌면 목록이 따라 움직인다
            if (mouseY >= bottom) {
                scroll = Math.min(maxScroll(), scroll + 4);
            } else if (mouseY < top) {
                scroll = Math.max(0, scroll - 4);
            }
            endX = mouseX - left;
            endY = Picking.inContent(mouseY - top, scroll);
        }
        Paper.inset(g, left - 1, top - 1, right - left + 2, bottom - top + 2);
        g.enableScissor(left, top, right, bottom);
        Set<UUID> marked = preview();
        List<UUID> wanted = new ArrayList<>();
        for (int i = 0; i < visible.size(); i++) {
            int y = top + cells.get(i).y() - scroll;
            if (y + CELL_H <= top || y >= bottom) {
                continue;
            }
            UUID id = visible.get(i);
            if (!faces.containsKey(id) && wanted.size() < 40 && asked.add(id)) {
                wanted.add(id);
            }
            drawCell(g, byId.get(id), left + cells.get(i).x(), y, marked.contains(id));
        }
        if (boxing) {
            int x0 = left + Math.min(startX, endX);
            int y0 = top + Math.min(startY, endY) - scroll;
            int x1 = left + Math.max(startX, endX) + 1;
            int y1 = top + Math.max(startY, endY) - scroll + 1;
            g.fill(x0, y0, x1, y1, mode == Picking.Mode.REMOVE ? 0x50C04040 : 0x5040A060);
            g.renderOutline(x0, y0, x1 - x0, y1 - y0, mode == Picking.Mode.REMOVE ? 0xFFC04040 : 0xFF40A060);
        }
        if (visible.isEmpty()) {
            g.drawString(font, Component.translatable("text.colonydynasty.roster_empty"), left + 4, top + 4, 0xFFFFFFFF, false);
        }
        g.disableScissor();
        if (maxScroll() > 0) {
            int tall = bottom - top;
            int bar = Math.max(10, tall * tall / (tall + maxScroll()));
            int y = top + (tall - bar) * scroll / maxScroll();
            g.fill(right - 2, y, right, y + bar, Paper.INK);
        }
        if (!wanted.isEmpty()) {
            ClientViews.askFaces(wanted);
        }
    }

    private static int paint(int index) {
        return PALETTE[Math.floorMod(index, PALETTE.length)];
    }

    private void drawSides(GuiGraphics g, int mouseX, int mouseY) {
        Paper.inset(g, sideLeft - 1, top - 1, sideRight - sideLeft + 2, bottom - top + 2);
        g.enableScissor(sideLeft, top, sideRight, bottom);
        for (int i = 0; i < sides.size(); i++) {
            Side side = sides.get(i);
            int y = top + i * LINE - sideScroll;
            boolean on = side.team ? side.id == party : is("squad") ? side.id == squad
                    : side.id != 0 && !side.people.isEmpty() && side.people.stream().filter(id -> can(byId.get(id))).allMatch(chosen::contains);
            boolean over = mouseX >= sideLeft && mouseX < sideRight && mouseY >= Math.max(top, y) && mouseY < Math.min(bottom, y + LINE);
            g.fill(sideLeft, y, sideRight, y + LINE - 1, on ? 0xFFC5E3B4 : over ? 0xFFFFF8E4 : 0xFFEBDDB9);
            if (side.team) {
                g.drawString(font, side.favorite ? "★" : "☆", sideLeft + 2, y + 5, side.favorite ? 0xFFC08A10 : Paper.SOFT_INK, false);
                g.drawString(font, "x", sideRight - 8, y + 4, 0xFF9A3030, false);
            } else if (side.color >= 0) {
                g.fill(sideLeft + 2, y + 4, sideLeft + 10, y + 12, paint(side.color));
            }
            String count = " " + side.people.size();
            int end = sideRight - (side.team ? 11 : 3) - font.width(count);
            g.drawString(font, font.plainSubstrByWidth(side.name, end - sideLeft - 13), sideLeft + 13, y + 5, Paper.INK, false);
            g.drawString(font, count, end, y + 5, Paper.SOFT_INK, false);
        }
        g.disableScissor();
    }

    private void drawCell(GuiGraphics g, Entry entry, int x, int y, boolean picked) {
        boolean can = can(entry);
        g.fill(x, y, x + CELL_W, y + CELL_H, picked ? 0xFF2F8A3A : Paper.EDGE);
        g.fill(x + 1, y + 1, x + CELL_W - 1, y + CELL_H - 1, picked ? 0xFFC5E3B4 : can ? 0xFFF4EAD0 : 0xFFB9B2A2);
        g.fill(x + 2, y + 2, x + 2 + FACE, y + CELL_H - 2, can ? 0xFF7F918B : 0xFF55534E);
        Mob face = faces.get(entry.id());
        if (face != null) {
            // 얼굴과 어깨만 보이게 발을 상자 아래에 둔다
            int size = 26;
            drawPerson(g, face, x + 2, Math.max(top, y + 2), x + 2 + FACE, Math.min(bottom, y + CELL_H - 2), y + 15 + (int) (face.getEyeHeight() * size), size, x + 2 + FACE / 2, y + 15);
        }
        if (squadColor.containsKey(entry.squad())) {
            g.fill(x + CELL_W - 5, y + 2, x + CELL_W - 2, y + CELL_H - 2, paint(squadColor.get(entry.squad())));
        }
        int ink = can ? Paper.INK : Paper.SOFT_INK;
        int room = CELL_W - FACE - 12;
        g.drawString(font, font.plainSubstrByWidth(entry.name(), room), x + FACE + 5, y + 3, ink, false);
        // 제도로 부를 사람은 징집이나 지원을 병종 앞에 적는다
        String role = Component.translatable("role.colonydynasty." + entry.role()).getString();
        if (!entry.draft().isEmpty()) {
            role = Component.translatable("draft.colonydynasty." + entry.draft().toLowerCase(Locale.ROOT)).getString() + " " + role;
        }
        g.drawString(font, font.plainSubstrByWidth(role, room), x + FACE + 5, y + 12, Paper.SOFT_INK, false);
        String line = Component.translatable(entry.ok() ? "text.colonydynasty.roster_strength" : "status.colonydynasty." + entry.status(), Math.round(is("voyage") ? strength(entry) / 2 : strength(entry))).getString();
        g.drawString(font, font.plainSubstrByWidth(line, room), x + FACE + 5, y + 21, entry.ok() ? Paper.SOFT_INK : 0xFF8A2A2A, false);
    }

    @Override
    protected void drawFront(GuiGraphics g, int mouseX, int mouseY) {
        int index = boxing ? -1 : cellAt(mouseX, mouseY);
        if (index >= 0) {
            Entry entry = byId.get(visible.get(index));
            g.renderComponentTooltip(font, List.of(Component.literal(entry.name()), Component.literal(entry.colony()).withStyle(ChatFormatting.GRAY),
                    Component.translatable("text.colonydynasty.roster_ability", entry.might(), entry.wit(), entry.finesse()),
                    Component.translatable("status.colonydynasty." + entry.status()).withStyle(entry.ok() ? ChatFormatting.GREEN : ChatFormatting.RED)), mouseX, mouseY);
        }
    }

    // ---- 마우스와 키 ----

    private int cellAt(double mouseX, double mouseY) {
        if (mouseX < left || mouseX >= right || mouseY < top || mouseY >= bottom) {
            return -1;
        }
        int x = (int) mouseX - left;
        int y = Picking.inContent((int) mouseY - top, scroll);
        return Picking.inBox(cells, x, y, x, y).stream().findFirst().map(Long::intValue).orElse(-1);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != 0) {
            return false;
        }
        setFocused(null);
        if (clickSide(mouseX, mouseY)) {
            return true;
        }
        if (mouseX < left || mouseX >= right || mouseY < top || mouseY >= bottom) {
            return false;
        }
        pressed = true;
        mode = hasShiftDown() ? Picking.Mode.ADD : hasControlDown() ? Picking.Mode.REMOVE : Picking.Mode.REPLACE;
        startX = (int) mouseX - left;
        startY = Picking.inContent((int) mouseY - top, scroll);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (!pressed || button != 0) {
            return super.mouseDragged(mouseX, mouseY, button, dx, dy);
        }
        endX = (int) mouseX - left;
        endY = Picking.inContent((int) mouseY - top, scroll);
        boxing |= Math.abs(endX - startX) > SLACK || Math.abs(endY - startY) > SLACK;
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!pressed || button != 0) {
            return super.mouseReleased(mouseX, mouseY, button);
        }
        if (boxing) {
            endX = (int) mouseX - left;
            endY = Picking.inContent((int) mouseY - top, scroll);
            chosen = preview();
        } else {
            click(cellAt(mouseX, mouseY));
        }
        pressed = false;
        boxing = false;
        changed();
        return true;
    }

    /** 끌지 않고 눌렀다 뗐다. Shift면 마지막으로 누른 사람부터 여기까지 더하고, Ctrl이면 뺀다. */
    private void click(int index) {
        if (index < 0 || !can(byId.get(visible.get(index)))) {
            return;
        }
        UUID id = visible.get(index);
        if (mode == Picking.Mode.ADD && visible.contains(anchor)) {
            List<Long> order = cells.stream().map(Picking.Cell::id).toList();
            chosen = Picking.apply(chosen, people(Picking.range(order, visible.indexOf(anchor), index)), Picking.Mode.ADD);
        } else {
            chosen = mode == Picking.Mode.REMOVE ? Picking.apply(chosen, Set.of(id), mode) : Picking.toggle(chosen, id);
        }
        anchor = id;
    }

    @Override
    public boolean scrolled(double amount) {
        Minecraft mc = Minecraft.getInstance();
        double x = mc.mouseHandler.xpos() * width / mc.getWindow().getScreenWidth();
        if (sideRight > sideLeft && x < sideRight) {
            sideScroll = Math.max(0, Math.min(sides.size() * LINE - (bottom - top), sideScroll - (int) (amount * LINE)));
        } else {
            scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) (amount * STEP)));
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (super.keyPressed(key, scan, modifiers)) {
            return true;
        }
        if (key == GLFW.GLFW_KEY_A && hasControlDown()) {
            all();
            return true;
        }
        return false;
    }
}
