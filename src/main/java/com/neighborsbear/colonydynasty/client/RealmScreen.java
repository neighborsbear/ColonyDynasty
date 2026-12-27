package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.core.RealmDeed;
import com.neighborsbear.colonydynasty.platform.BaseScreen;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Mob;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 왕국 화면. 왼쪽에서 플레이어를 고르면 오른쪽에 그 사람과 할 수 있는 일이 나온다. */
public final class RealmScreen extends BaseScreen {
    private static final int WIDTH = 392;
    private static final int HEIGHT = 222;
    private static final int LIST = 132;
    private static final int ROW = 24;
    private static final int ROWS = 7;
    private static final int LIST_TOP = 40;
    private static final int PORTRAIT = 60;

    private record Entry(UUID id, String name, Component station, boolean online, boolean petition, Mob body, List<Component> lines, List<CompoundTag> deeds) {
    }

    private CompoundTag view;
    private final List<Entry> entries = new ArrayList<>();
    private UUID selected;
    private Component said;
    private int scroll;
    private int left;
    private int top;

    RealmScreen(CompoundTag view) {
        super(Component.translatable("gui.colonydynasty.realm"));
        update(view);
    }

    void update(CompoundTag tag) {
        view = tag;
        said = tag.contains("said") ? Net.read(tag.getString("said")) : null;
        entries.clear();
        for (Tag entry : tag.getList("players", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            entries.add(new Entry(saved.getUUID("id"), saved.getString("name"), Net.read(saved.getString("station")), saved.getBoolean("online"), saved.getBoolean("petition"),
                    saved.contains("look") ? McaLooks.create(Minecraft.getInstance().level, saved.getCompound("look"), false) : null,
                    ClientViews.lines(saved, "lines"), saved.getList("deeds", Tag.TAG_COMPOUND).stream().map(t -> (CompoundTag) t).toList()));
        }
        if (tag.hasUUID("selected") && (selected == null || current() == null)) {
            selected = tag.getUUID("selected");
        }
        if (current() == null) {
            selected = entries.isEmpty() ? null : entries.get(0).id;
        }
        scroll = Math.max(0, Math.min(scroll, entries.size() - ROWS));
        if (minecraft != null) {
            rebuildWidgets();
        }
    }

    private Entry current() {
        return entries.stream().filter(e -> e.id.equals(selected)).findFirst().orElse(null);
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = Math.max(2, (height - HEIGHT) / 2);
        Entry entry = current();
        if (entry == null) {
            return;
        }
        int wide = (WIDTH - LIST - 32) / 2;
        int rows = (entry.deeds.size() + 1) / 2;
        for (int i = 0; i < entry.deeds.size(); i++) {
            CompoundTag saved = entry.deeds.get(i);
            RealmDeed deed = RealmDeed.byKey(saved.getString("deed"));
            Button button = addRenderableWidget(Button.builder(Component.translatable("realm.colonydynasty." + deed.key()), pressed -> act(entry, deed))
                    .bounds(left + LIST + 20 + i % 2 * (wide + 4), top + HEIGHT - 6 - (rows - i / 2) * 22, wide, 20)
                    .tooltip(Tooltip.create(saved.contains("why") ? Net.read(saved.getString("why")) : Component.translatable("realm.colonydynasty." + deed.key() + ".tip"))).build());
            button.active = !saved.contains("why");
        }
    }

    private void act(Entry entry, RealmDeed deed) {
        CompoundTag tag = ClientViews.message("realm_deed");
        tag.putString("colony", view.getString("colony"));
        tag.putUUID("target", entry.id);
        tag.putString("deed", deed.key());
        if (!deed.grave()) {
            Net.toServer(tag);
            return;
        }
        // 되돌리기 어려운 일이라 한 번 더 묻는다
        minecraft.setScreen(new ConfirmScreen(yes -> {
            minecraft.setScreen(this);
            if (yes) {
                Net.toServer(tag);
            }
        }, Component.translatable("gui.colonydynasty.realm.confirm", Component.translatable("realm.colonydynasty." + deed.key()), entry.name),
                Component.translatable("realm.colonydynasty." + deed.key() + ".tip")));
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        Paper.panel(g, left, top, WIDTH, HEIGHT);
        List<Component> header = ClientViews.lines(view, "header");
        for (int i = 0; i < Math.min(2, header.size()); i++) {
            g.drawString(font, font.split(header.get(i), WIDTH - 20).get(0), left + 10, top + 8 + i * 12, i == 0 ? Paper.INK : Paper.SOFT_INK, false);
        }
        for (int i = 0; i < Math.min(ROWS, entries.size()); i++) {
            row(g, entries.get(i + scroll), left + 8, top + LIST_TOP + i * ROW, hovered(mouseX, mouseY) == i + scroll);
        }
        if (entries.size() > ROWS) {
            g.drawString(font, (scroll + ROWS) + "/" + entries.size(), left + 10, top + HEIGHT - 12, Paper.SOFT_INK, false);
        }
        Entry entry = current();
        if (entry == null) {
            return;
        }
        int x = left + LIST + 20;
        int bottom = top + HEIGHT - 8 - (entry.deeds.size() + 1) / 2 * 22;
        Paper.inset(g, x, top + LIST_TOP, PORTRAIT, 74);
        if (entry.body != null) {
            drawPerson(g, entry.body, x + 1, top + LIST_TOP + 1, x + PORTRAIT - 1, top + LIST_TOP + 73, top + LIST_TOP + 70, 31, mouseX, mouseY);
        }
        int y = top + LIST_TOP;
        for (Component line : entry.lines) {
            y = text(g, line, x + PORTRAIT + 6, y, bottom, y == top + LIST_TOP ? Paper.INK : Paper.SOFT_INK);
        }
        if (said != null) {
            text(g, said, x, Math.max(y + 2, top + LIST_TOP + 78), bottom, Paper.INK);
        }
    }

    private int text(GuiGraphics g, Component text, int x, int y, int bottom, int color) {
        for (FormattedCharSequence line : font.split(text, left + WIDTH - 10 - x)) {
            if (y + 9 <= bottom) {
                g.drawString(font, line, x, y, color, false);
                y += 10;
            }
        }
        return y;
    }

    private void row(GuiGraphics g, Entry entry, int x, int y, boolean hovered) {
        boolean chosen = entry.id.equals(selected);
        g.fill(x, y, x + LIST, y + ROW - 2, chosen ? 0xFFB28019 : hovered ? Paper.INK : Paper.EDGE);
        g.fill(x + 1, y + 1, x + LIST - 1, y + ROW - 3, chosen ? 0xFFF7EDD0 : 0xFFDDCDA4);
        g.fill(x + 4, y + 4, x + 8, y + 8, entry.online ? 0xFF5FA046 : 0xFF9A958A);
        g.drawString(font, font.plainSubstrByWidth(entry.name, LIST - 24), x + 11, y + 2, Paper.INK, false);
        g.drawString(font, font.split(entry.station, LIST - 14).get(0), x + 11, y + 12, Paper.SOFT_INK, false);
        if (entry.petition) {
            g.drawString(font, "!", x + LIST - 8, y + 7, 0xFFB8443A, false);
        }
    }

    /** 마우스가 놓인 사람의 번호. 없으면 -1. */
    private int hovered(double mouseX, double mouseY) {
        int row = (int) Math.floor((mouseY - top - LIST_TOP) / ROW);
        return mouseX >= left + 8 && mouseX < left + 8 + LIST && row >= 0 && row < ROWS && row + scroll < entries.size() ? row + scroll : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int row = hovered(mouseX, mouseY);
        if (row >= 0) {
            selected = entries.get(row).id;
            said = null;
            rebuildWidgets();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean scrolled(double amount) {
        scroll = Math.max(0, Math.min(Math.max(0, entries.size() - ROWS), scroll - (int) Math.signum(amount)));
        return true;
    }
}
