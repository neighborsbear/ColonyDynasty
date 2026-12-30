package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.core.Deed;
import net.minecraft.ChatFormatting;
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
    /** 버튼 칸의 윗자리(창 위에서부터)와 버튼의 가장 좁은 폭. */
    private static final int BUTTON_TOP = 154;
    private static final int MIN_BUTTON = 60;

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
    /** 창의 실제 너비와 높이. 화면과 버튼 수에 맞춘다. */
    private int wide = WIDTH;
    private int tall = HEIGHT;
    /** 버튼 줄 간격, 줄 수, 보이는 줄 수, 첫 보이는 줄, 넘길 것이 있는지. */
    private int gap = 22;
    private int rows;
    private int shownRows;
    private int buttonRow;
    private boolean paging;
    /** 버튼 칸의 자리. 휠은 이 안에서만 줄을 넘긴다. */
    private int buttonLeft;
    private int buttonRight;
    private int buttonTop;
    private int buttonBottom;
    private int pointerX = -1;
    private int pointerY = -1;
    /** 호감도 기록을 보고 있는지. */
    private boolean logging;
    /** 호감도 막대와 그 옆 글이 있는 자리. */
    private int barX;
    private int barY;
    private int barRight;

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
            logging = false;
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
        wide = Math.min(WIDTH, width - 4);
        int count = view.getList("deeds", Tag.TAG_COMPOUND).size();
        int columns = columns(wide - 16);
        gap = 22;
        rows = (count + columns - 1) / columns;
        tall = Math.max(HEIGHT, BUTTON_TOP + rows * gap + 6);
        paging = false;
        if (tall > height - 4) {
            gap = 18;
            tall = Math.max(HEIGHT, BUTTON_TOP + rows * gap + 6);
        }
        if (tall > height - 4) {
            // 다 들어가지 않으면 높이를 채우고, 나머지는 버튼 칸 위에서 휠로 넘겨 본다
            paging = true;
            tall = height - 4;
            columns = columns(wide - 26);
            rows = (count + columns - 1) / columns;
        }
        left = (width - wide) / 2;
        top = Math.max(2, (height - tall) / 2);
        shownRows = paging ? Math.max(1, Math.min(rows, (tall - BUTTON_TOP - 6) / gap)) : rows;
        buttonRow = Math.max(0, Math.min(buttonRow, rows - shownRows));
        int usable = wide - 16 - (paging ? 10 : 0);
        int cell = (usable - (columns - 1) * 4) / columns;
        buttonLeft = left + 8;
        buttonRight = left + 8 + usable;
        buttonTop = top + BUTTON_TOP;
        buttonBottom = buttonTop + shownRows * gap;
        int first = buttonRow * columns;
        int last = Math.min(count, (buttonRow + shownRows) * columns);
        for (int i = first; i < last; i++) {
            CompoundTag deed = view.getList("deeds", Tag.TAG_COMPOUND).getCompound(i);
            Deed what = Deed.byKey(deed.getString("deed"));
            int slot = i - first;
            Button.Builder builder = Button.builder(Component.translatable("deed.colonydynasty." + deed.getString("deed")),
                            button -> act(what))
                    .bounds(left + 8 + slot % columns * (cell + 4), top + BUTTON_TOP + slot / columns * gap, cell, gap - 2);
            if (deed.contains("why")) {
                builder.tooltip(Tooltip.create(Net.read(deed.getString("why"))));
            }
            Button button = addRenderableWidget(builder.build());
            button.active = !deed.contains("why");
        }
    }

    /** 버튼 폭이 60보다 좁아지지 않는 열 수. room은 버튼이 차지할 너비다. */
    private static int columns(int room) {
        int columns = COLUMNS;
        while (columns > 1 && (room - (columns - 1) * 4) / columns < MIN_BUTTON) {
            columns--;
        }
        return columns;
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
        List<FormattedCharSequence> speech = said == null ? List.of() : font.split(said, wide - 24);
        int extra = Math.max(0, speech.size() - 2) * 10;
        Paper.panel(g, left, top, wide, tall);
        int right = left + 8 + PORTRAIT;
        Paper.inset(g, left + 8, top + 8, PORTRAIT, 118 - extra);
        if (person != null) {
            drawPerson(g, person, left + 9, top + 9, right - 1, top + 125 - extra, top + 118 - extra, 48, mouseX, mouseY);
        }
        int x = right + 8;
        int y = top + 10;
        int room = left + wide - 8 - SealBadge.width(SealBadge.of(view)) - x - 4;
        g.drawString(font, font.plainSubstrByWidth(title.getString(), room), x, y, Paper.INK, false);
        SealBadge.draw(g, font, SealBadge.of(view), left + wide - 8, top + 8, mouseX, mouseY);
        y += 13;
        opinion(g, x, y);
        y += 13;
        int limit = top + 126 - extra;
        boxLeft = x;
        boxTop = y;
        boxRight = left + wide - 8;
        boxBottom = limit;
        // 줄을 먼저 모아 두고, 휠로 넘긴 만큼 건너뛰어 그린다
        List<FormattedCharSequence> pieces = new ArrayList<>();
        for (Component line : logLines()) {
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
            g.drawString(font, "▼", left + wide - 14, limit - 9, Paper.SOFT_INK, false);
        }
        if (scroll > 0) {
            g.drawString(font, "▲", left + wide - 14, boxTop, Paper.SOFT_INK, false);
        }
        // 버튼 칸도 넘길 것이 있으면 위아래에 화살표를 그린다
        if (paging && buttonRow > 0) {
            g.drawString(font, "▲", left + wide - 14, buttonTop, Paper.SOFT_INK, false);
        }
        if (paging && buttonRow + shownRows < rows) {
            g.drawString(font, "▼", left + wide - 14, buttonBottom - 9, Paper.SOFT_INK, false);
        }
        int at = top + 131 - extra;
        for (int i = 0; i < speech.size(); i++) {
            g.drawString(font, speech.get(i), left + 12, at + i * 10, Paper.INK, false);
        }
    }

    /** 기록을 보는 중이면 기록을, 아니면 글을 줄마다 돌려준다. 기록의 맨 위 줄은 굵은 제목이다. */
    private List<Component> logLines() {
        if (!logging || !view.contains("log")) {
            return ClientViews.lines(view, "lines");
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.colonydynasty.opinion_log").withStyle(ChatFormatting.BOLD));
        lines.addAll(ClientViews.lines(view, "log"));
        return lines;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (view.contains("log") && mouseX >= barX && mouseX < barRight && mouseY >= barY && mouseY < barY + 8) {
            // 호감도 막대나 그 옆 글을 누르면 기록과 글이 바뀐다
            logging = !logging;
            scroll = 0;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void drawFront(GuiGraphics g, int mouseX, int mouseY) {
        if (view.contains("log") && mouseX >= barX && mouseX < barRight && mouseY >= barY && mouseY < barY + 8) {
            g.renderTooltip(font, Component.translatable(logging ? "gui.colonydynasty.opinion_log.back" : "gui.colonydynasty.opinion_log.tip"), mouseX, mouseY);
        }
    }

    private boolean boxScrolled(double amount) {
        if (pointerX >= boxLeft && pointerX < boxRight && pointerY >= boxTop && pointerY < boxBottom) {
            // 글 칸 위의 휠은 글을 한 줄씩 넘긴다
            scroll = Math.max(0, scroll - (int) Math.signum(amount));
            return true;
        }
        return super.scrolled(amount);
    }

    @Override
    public boolean scrolled(double amount) {
        if (paging && pointerX >= buttonLeft && pointerX < buttonRight && pointerY >= buttonTop && pointerY < buttonBottom) {
            buttonRow = Math.max(0, Math.min(buttonRow - (int) Math.signum(amount), rows - shownRows));
            rebuildWidgets();
            return true;
        }
        return boxScrolled(amount);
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
        Component text = Component.translatable("gui.colonydynasty.opinion", String.format("%+d", opinion));
        barX = x;
        barY = y;
        barRight = x + bar + 6 + font.width(text);
        g.drawString(font, text, x + bar + 6, y, Paper.INK, false);
    }
}
