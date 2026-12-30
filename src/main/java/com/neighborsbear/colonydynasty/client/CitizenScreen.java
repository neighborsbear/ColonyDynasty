package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.core.Deed;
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

/** 시민과 이야기하는 화면. */
public final class CitizenScreen extends BaseScreen {
    private static final int WIDTH = 362;
    private static final int HEIGHT = 226;
    private static final int PORTRAIT = 92;
    private static final int COLUMNS = 5;

    private CompoundTag view;
    private Mob person;
    private Component said;
    private int left;
    private int top;
    /** 글 칸에서 넘긴 줄 수. */
    private int scroll;
    /** 글 칸이 있는 자리. 휠은 이 안에서만 글을 넘긴다. */
    private int boxLeft;
    private int boxTop;
    private int boxRight;
    private int boxBottom;
    private int pointerX = -1;
    private int pointerY = -1;

    CitizenScreen(CompoundTag view) {
        super(Component.literal(view.getString("name")));
        update(view);
    }

    boolean shows(CompoundTag other) {
        return view.getInt("colony") == other.getInt("colony") && view.getInt("citizen") == other.getInt("citizen");
    }

    void update(CompoundTag tag) {
        // 같은 사람이 새로 고쳐질 때는 넘긴 자리를 지키고, 다른 사람이면 맨 위로 간다
        if (view == null || !shows(tag)) {
            scroll = 0;
        }
        view = tag;
        said = tag.contains("said") ? Net.read(tag.getString("said")) : said;
        person = McaLooks.create(Minecraft.getInstance().level, tag.getCompound("look"), tag.getBoolean("child"));
        if (minecraft != null) {
            rebuildWidgets();
        }
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = Math.max(2, (height - HEIGHT) / 2);
        int width = (WIDTH - 16 - (COLUMNS - 1) * 4) / COLUMNS;
        int i = 0;
        for (Tag entry : view.getList("deeds", Tag.TAG_COMPOUND)) {
            CompoundTag deed = (CompoundTag) entry;
            Deed what = Deed.byKey(deed.getString("deed"));
            Button.Builder builder = Button.builder(Component.translatable("deed.colonydynasty." + deed.getString("deed")),
                            button -> act(what))
                    .bounds(left + 8 + i % COLUMNS * (width + 4), top + HEIGHT - 72 + i / COLUMNS * 22, width, 20);
            if (deed.contains("why")) {
                builder.tooltip(Tooltip.create(Net.read(deed.getString("why"))));
            }
            Button button = addRenderableWidget(builder.build());
            button.active = !deed.contains("why");
            i++;
        }
    }

    private void act(Deed deed) {
        Runnable send = () -> ClientViews.act(view.getInt("colony"), view.getInt("citizen"), deed);
        if (deed != Deed.BECOME) {
            send.run();
            return;
        }
        // 되돌릴 수 없는 일이라 한 번 더 묻는다
        minecraft.setScreen(new ConfirmScreen(yes -> {
            minecraft.setScreen(yes ? null : this);
            if (yes) {
                send.run();
            }
        }, Component.translatable("gui.colonydynasty.become", title), Component.translatable("gui.colonydynasty.become.tip")));
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        pointerX = mouseX;
        pointerY = mouseY;
        // 상대의 말은 두 줄까지 그대로 두고, 세 줄 이상이면 글 칸과 초상화 칸을 그만큼 줄인다
        List<FormattedCharSequence> speech = said == null ? List.of() : font.split(said, WIDTH - 24);
        int extra = Math.max(0, speech.size() - 2) * 10;
        Paper.panel(g, left, top, WIDTH, HEIGHT);
        int right = left + 8 + PORTRAIT;
        Paper.inset(g, left + 8, top + 8, PORTRAIT, 118 - extra);
        if (person != null) {
            drawPerson(g, person, left + 9, top + 9, right - 1, top + 125 - extra, top + 118 - extra, 48, mouseX, mouseY);
        }
        int x = right + 8;
        int y = top + 10;
        int room = left + WIDTH - 8 - SealBadge.width(SealBadge.of(view)) - x - 4;
        g.drawString(font, font.plainSubstrByWidth(title.getString(), room), x, y, Paper.INK, false);
        SealBadge.draw(g, font, SealBadge.of(view), left + WIDTH - 8, top + 8, mouseX, mouseY);
        y += 13;
        opinion(g, x, y);
        y += 13;
        int limit = top + 126 - extra;
        boxLeft = x;
        boxTop = y;
        boxRight = left + WIDTH - 8;
        boxBottom = limit;
        // 줄을 먼저 모아 두고, 휠로 넘긴 만큼 건너뛰어 그린다
        List<FormattedCharSequence> pieces = new ArrayList<>();
        for (Component line : ClientViews.lines(view, "lines")) {
            pieces.addAll(font.split(line, boxRight - x));
        }
        scroll = Math.max(0, Math.min(scroll, Math.max(0, pieces.size() - 1)));
        int shown = scroll;
        for (int i = scroll; i < pieces.size() && y + 9 <= limit; i++) {
            g.drawString(font, pieces.get(i), x, y, Paper.SOFT_INK, false);
            y += 10;
            shown = i + 1;
        }
        // 더 있으면 화살표로 알린다
        if (shown < pieces.size()) {
            g.drawString(font, "▼", left + WIDTH - 14, limit - 9, Paper.SOFT_INK, false);
        }
        if (scroll > 0) {
            g.drawString(font, "▲", left + WIDTH - 14, boxTop, Paper.SOFT_INK, false);
        }
        int at = top + 131 - extra;
        for (int i = 0; i < speech.size(); i++) {
            g.drawString(font, speech.get(i), left + 12, at + i * 10, Paper.INK, false);
        }
    }

    @Override
    public boolean scrolled(double amount) {
        if (pointerX >= boxLeft && pointerX < boxRight && pointerY >= boxTop && pointerY < boxBottom) {
            // 글 칸 위의 휠은 글을 한 줄씩 넘긴다
            scroll = Math.max(0, scroll - (int) Math.signum(amount));
            return true;
        }
        return super.scrolled(amount);
    }

    /** 시험이 볼 수 있게: 글 칸에서 넘긴 줄 수. */
    int scrolledLines() {
        return scroll;
    }

    /** 호감도 막대. 가운데가 0이고 오른쪽이 호감이다. */
    private void opinion(GuiGraphics g, int x, int y) {
        int opinion = view.getInt("opinion");
        int bar = 100;
        int middle = x + bar / 2;
        g.fill(x, y + 1, x + bar, y + 7, Paper.EDGE);
        int length = opinion * (bar / 2 - 1) / 100;
        g.fill(Math.min(middle, middle + length), y + 2, Math.max(middle, middle + length), y + 6, opinion >= 0 ? 0xFF5FA046 : 0xFFB8443A);
        g.fill(middle, y, middle + 1, y + 8, Paper.INK);
        g.drawString(font, Component.translatable("gui.colonydynasty.opinion", String.format("%+d", opinion)), x + bar + 6, y, Paper.INK, false);
    }
}
