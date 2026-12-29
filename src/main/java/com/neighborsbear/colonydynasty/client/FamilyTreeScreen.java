package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.core.DynastyState;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/** 가계도. 가운데 사람을 중심으로 위로 두 대, 아래로 두 대를 보여 준다. 사람을 누르면 그 사람이 중심이 된다.
 * 휠을 올리면 더 먼 선조를 한 세대씩 받아 와 기록의 끝까지 보여 준다. */
public final class FamilyTreeScreen extends BaseScreen {
    private static final int NODE_WIDTH = 78;
    private static final int NODE_HEIGHT = 30;
    private static final int GAP = 6;
    private static final int FACE = 24;
    /** 머리글 아래, 가계도가 그려지기 시작하는 높이. */
    private static final int TOP = 32;
    private static final int WHEEL = 24;

    private record Node(UUID id, List<UUID> parents, String name, boolean female, boolean alive, boolean player, boolean ruler, int generation, Mob person, List<Component> lines, int x, int y) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + NODE_WIDTH && mouseY >= y && mouseY < y + NODE_HEIGHT;
        }

        int middle() {
            return x + NODE_WIDTH / 2;
        }
    }

    final Screen parent;
    private final CompoundTag view;
    private final UUID center;
    private final List<Node> nodes = new ArrayList<>();
    private final List<int[]> lines = new ArrayList<>();
    private final List<Object[]> more = new ArrayList<>();
    /** 조부모보다 위의 세대. 가까운 세대부터 들어 있다. */
    private final List<CompoundTag> ancestors = new ArrayList<>();
    private final Map<UUID, Mob> persons = new HashMap<>();
    private boolean above;
    private boolean waiting;
    private int scroll;
    /** 가장 위 세대의 높이. */
    private int highest;
    private int space;
    private Component header = Component.empty();
    private Component status = Component.empty();

    FamilyTreeScreen(CompoundTag view, Screen parent) {
        super(Component.translatable("gui.colonydynasty.tree"));
        this.view = view;
        this.parent = parent;
        this.center = view.getUUID("center");
        this.above = view.getBoolean("above");
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.translatable("gui.colonydynasty.realm"), button -> ClientViews.askBoard("realm"))
                .bounds(width - 50, 2, 48, 15).build());
        nodes.clear();
        lines.clear();
        more.clear();
        List<Component> texts = ClientViews.lines(view, "header");
        header = texts.isEmpty() ? title : texts.get(0);
        // 위신, 통치자, 후계자, 계승법을 한 줄로 잇는다
        var joined = Component.empty();
        for (int i = 1; i < texts.size(); i++) {
            joined.append(i == 1 ? "" : "  ·  ").append(texts.get(i));
        }
        status = joined;

        space = Math.max(NODE_HEIGHT + 8, Math.min(NODE_HEIGHT + 22, (height - 46) / 5));
        int y = 34 + Math.max(0, (height - 40 - space * 5) / 2);
        List<Node> grandparents = row("grandparents", y);
        List<Node> parents = row("parents", y + space);
        List<Node> family = familyRow(y + space * 2);
        List<Node> children = row("children", y + space * 3);
        List<Node> grandchildren = row("grandchildren", y + space * 4);
        link(grandparents, parents, true);
        link(parents, family.stream().filter(n -> !isPartner(n)).toList(), false);
        linkFamily(family.stream().filter(n -> n.id.equals(center) || isPartner(n)).toList(), children);
        link(children, grandchildren, true);

        highest = y;
        List<Node> lower = grandparents;
        String house = people("self").get(0).getString("house");
        for (CompoundTag ancestor : ancestors) {
            highest -= space;
            List<CompoundTag> all = people(ancestor, "row");
            List<CompoundTag> shown = DynastyState.pick(all, capacity(), p -> !house.isEmpty() && house.equals(p.getString("house")));
            List<Node> row = place(shown, highest);
            more(ancestor.getInt("rowMore") + all.size() - shown.size(), row, highest);
            link(row, lower, true);
            lower = row;
        }
        scrollBy(0);
    }

    void addAncestors(CompoundTag tag) {
        if (tag.getUUID("center").equals(center) && tag.getInt("level") == ancestors.size() + 3) {
            waiting = false;
            above = tag.getBoolean("above");
            ancestors.add(tag);
            rebuildWidgets();
        }
    }

    private void scrollBy(int amount) {
        scroll = Math.max(0, Math.min(Math.max(0, TOP + 10 - highest), scroll + amount));
        // 끊기지 않게 화면 위로 한 세대를 미리 받아 둔다
        if (above && !waiting && highest + scroll > -space) {
            waiting = true;
            ClientViews.askAncestors(center, ancestors.size() + 3);
        }
    }

    @Override
    public boolean scrolled(double amount) {
        scrollBy((int) Math.round(amount * WHEEL));
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        scrollBy((int) Math.round(dragY));
        return true;
    }

    private boolean isPartner(Node node) {
        return view.getList("partners", Tag.TAG_COMPOUND).stream().anyMatch(t -> ((CompoundTag) t).getUUID("id").equals(node.id));
    }

    /** 한 줄에 들어가는 최대 인원. */
    private int capacity() {
        return Math.max(3, (width - 40) / (NODE_WIDTH + GAP));
    }

    private List<Node> row(String key, int y) {
        List<CompoundTag> people = people(key);
        int shown = Math.min(people.size(), capacity());
        List<Node> row = place(people.subList(0, shown), y);
        more(view.getInt(key + "More") + people.size() - shown, row, y);
        return row;
    }

    /** 가운데 줄: 형제, 본인, 배우자. */
    private List<Node> familyRow(int y) {
        List<CompoundTag> siblings = people("siblings");
        List<CompoundTag> partners = people("partners");
        int room = Math.max(0, capacity() - 1 - Math.min(partners.size(), 2));
        int shown = Math.min(siblings.size(), room);
        List<CompoundTag> all = new ArrayList<>(siblings.subList(0, shown));
        all.addAll(people("self"));
        all.addAll(partners.subList(0, Math.min(partners.size(), Math.max(0, capacity() - all.size()))));
        List<Node> row = place(all, y);
        for (int i = shown; i + 1 < row.size(); i++) {
            lines.add(new int[]{row.get(i).x + NODE_WIDTH, y + NODE_HEIGHT / 2, row.get(i + 1).x, y + NODE_HEIGHT / 2, 0xFFB8443A});
        }
        more(view.getInt("siblingsMore") + siblings.size() - shown, row, y);
        return row;
    }

    private void more(int count, List<Node> row, int y) {
        if (count > 0 && !row.isEmpty()) {
            Node last = row.get(row.size() - 1);
            more.add(new Object[]{Component.literal("+" + count), last.x + NODE_WIDTH + 4, y + NODE_HEIGHT / 2 - 4});
        }
    }

    private List<CompoundTag> people(String key) {
        return people(view, key);
    }

    private static List<CompoundTag> people(CompoundTag from, String key) {
        return from.getList(key, Tag.TAG_COMPOUND).stream().map(t -> (CompoundTag) t).toList();
    }

    private List<Node> place(List<CompoundTag> people, int y) {
        List<Node> row = new ArrayList<>();
        int x = (width - people.size() * (NODE_WIDTH + GAP) + GAP) / 2;
        for (CompoundTag tag : people) {
            Mob person = persons.computeIfAbsent(tag.getUUID("id"), id -> McaLooks.create(Minecraft.getInstance().level, tag.getCompound("look"), tag.getBoolean("child")));
            List<UUID> parents = Stream.of("parentA", "parentB").filter(tag::hasUUID).map(tag::getUUID).toList();
            row.add(new Node(tag.getUUID("id"), parents, tag.getString("name"), tag.getBoolean("female"),
                    tag.getBoolean("alive"), tag.getBoolean("player"), tag.getBoolean("ruler"), tag.getInt("generation"), person,
                    ClientViews.lines(tag, "lines"), x, y));
            x += NODE_WIDTH + GAP;
        }
        nodes.addAll(row);
        return row;
    }

    /** 부모 줄과 자식 줄을 잇는다. byParent면 자기 부모 각각에게, 아니면 부모들의 가운데에 잇는다. */
    private void link(List<Node> upper, List<Node> lower, boolean byParent) {
        if (upper.isEmpty()) {
            return;
        }
        int middle = (upper.get(0).middle() + upper.get(upper.size() - 1).middle()) / 2;
        // 부부마다 선의 높이를 달리해서 옆 부부의 선과 합쳐져 보이지 않게 한다
        List<List<UUID>> couples = lower.stream().map(Node::parents).distinct().toList();
        for (Node child : lower) {
            List<Integer> parents = !byParent ? List.of(middle) : upper.stream().filter(p -> child.parents.contains(p.id)).map(Node::middle).toList();
            int top = upper.get(0).y + NODE_HEIGHT;
            int bend = (top + child.y) / 2 + (byParent && couples.size() > 1 ? couples.indexOf(child.parents) % 2 * 6 - 3 : 0);
            for (int from : parents) {
                lines.add(new int[]{from, byParent ? top : top - NODE_HEIGHT / 2, from, bend, 0xFFE6D6AC});
                lines.add(new int[]{from, bend, child.middle(), bend, 0xFFE6D6AC});
                lines.add(new int[]{child.middle(), bend, child.middle(), child.y, 0xFFE6D6AC});
            }
        }
    }

    /** 가운데 줄의 배우자들과 자식을 잇는다. 자식은 자기 부모(배우자 각각)에게서 선이 나간다. 부모를 모르면 가운데에서 낸다. */
    private void linkFamily(List<Node> upper, List<Node> lower) {
        if (upper.isEmpty()) {
            return;
        }
        int middle = (upper.get(0).middle() + upper.get(upper.size() - 1).middle()) / 2;
        int top = upper.get(0).y + NODE_HEIGHT;
        List<List<UUID>> couples = lower.stream().map(Node::parents).distinct().toList();
        for (Node child : lower) {
            List<Integer> parents = upper.stream().filter(p -> child.parents.contains(p.id)).map(Node::middle).toList();
            if (parents.isEmpty()) {
                parents = List.of(middle);
            }
            int bend = (top + child.y) / 2 + (couples.size() > 1 ? couples.indexOf(child.parents) % 2 * 6 - 3 : 0);
            for (int from : parents) {
                lines.add(new int[]{from, top - NODE_HEIGHT / 2, from, bend, 0xFFE6D6AC});
                lines.add(new int[]{from, bend, child.middle(), bend, 0xFFE6D6AC});
                lines.add(new int[]{child.middle(), bend, child.middle(), child.y, 0xFFE6D6AC});
            }
        }
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        g.drawCenteredString(font, header, width / 2, 8, 0xFFFFFF);
        g.drawCenteredString(font, status, width / 2, 20, 0xD8D8D8);
        if (above || highest < TOP) {
            g.drawCenteredString(font, Component.translatable(above || highest + scroll < TOP ? "gui.colonydynasty.tree.up" : "gui.colonydynasty.tree.top"), width / 2, height - 12, 0xB8B8B8);
        }
        g.enableScissor(0, TOP, width, height - 14);
        for (int[] line : lines) {
            g.fill(Math.min(line[0], line[2]), Math.min(line[1], line[3]) + scroll, Math.max(line[0], line[2]) + 1, Math.max(line[1], line[3]) + scroll + 1, line[4]);
        }
        for (Node node : nodes) {
            int y = node.y + scroll;
            if (y + NODE_HEIGHT > TOP && y < height) {
                draw(g, node, y, hovers(node, mouseX, mouseY));
            }
        }
        for (Object[] note : more) {
            g.drawString(font, (Component) note[0], (int) note[1], (int) note[2] + scroll, 0xFFFFFF);
        }
        g.disableScissor();
    }

    private boolean hovers(Node node, double mouseX, double mouseY) {
        return mouseY >= TOP && mouseY < height - 14 && node.contains(mouseX, mouseY - scroll);
    }

    private void draw(GuiGraphics g, Node node, int y, boolean hovered) {
        int border = node.id.equals(center) ? 0xFFF2C438 : hovered ? 0xFFFFFFFF : node.female ? 0xFFB06A9A : 0xFF5C86B4;
        g.fill(node.x - 1, y - 1, node.x + NODE_WIDTH + 1, y + NODE_HEIGHT + 1, border);
        g.fill(node.x, y, node.x + NODE_WIDTH, y + NODE_HEIGHT, node.alive ? 0xFFEBDDB9 : 0xFF9A958A);
        g.fill(node.x + 1, y + 1, node.x + 1 + FACE, y + NODE_HEIGHT - 1, node.alive ? 0xFF7F918B : 0xFF55534E);
        if (node.person != null) {
            // 얼굴과 어깨만 보이게 발을 상자 아래에 둔다
            int scale = 26;
            int foot = y + 7 + (int) (node.person.getEyeHeight() * scale) + 6;
            drawPerson(g, node.person, node.x + 1, y + 1, node.x + 1 + FACE, y + NODE_HEIGHT - 1, foot, scale, node.x + 1 + FACE / 2, y + 13);
        }
        int x = node.x + FACE + 4;
        int room = NODE_WIDTH - FACE - 6;
        String[] words = node.name.split(" ", 2);
        g.drawString(font, font.plainSubstrByWidth(words[0], room), x, y + 3, Paper.INK, false);
        if (words.length > 1) {
            g.drawString(font, font.plainSubstrByWidth(words[1], room), x, y + 12, Paper.SOFT_INK, false);
        }
        Component mark = node.ruler ? Component.translatable("gui.colonydynasty.ruler") : node.player ? Component.translatable("gui.colonydynasty.you")
                : !node.alive ? Component.translatable("gui.colonydynasty.dead") : node.generation > 0 ? Component.translatable("gui.colonydynasty.generation", node.generation) : Component.empty();
        g.drawString(font, mark, x, y + 21, node.ruler ? 0xFF9A6A00 : Paper.SOFT_INK, false);
    }

    @Override
    protected void drawFront(GuiGraphics g, int mouseX, int mouseY) {
        for (Node node : nodes) {
            if (hovers(node, mouseX, mouseY)) {
                g.renderComponentTooltip(font, node.lines, mouseX, mouseY);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (Node node : nodes) {
            if (hovers(node, mouseX, mouseY) && !node.id.equals(center)) {
                ClientViews.askTree(node.id);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent instanceof CitizenScreen ? parent : null);
    }
}
