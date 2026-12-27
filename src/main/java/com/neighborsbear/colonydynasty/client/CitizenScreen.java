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

    CitizenScreen(CompoundTag view) {
        super(Component.literal(view.getString("name")));
        update(view);
    }

    boolean shows(CompoundTag other) {
        return view.getInt("colony") == other.getInt("colony") && view.getInt("citizen") == other.getInt("citizen");
    }

    void update(CompoundTag tag) {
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
        Paper.panel(g, left, top, WIDTH, HEIGHT);
        int right = left + 8 + PORTRAIT;
        Paper.inset(g, left + 8, top + 8, PORTRAIT, 118);
        if (person != null) {
            drawPerson(g, person, left + 9, top + 9, right - 1, top + 125, top + 118, 48, mouseX, mouseY);
        }
        int x = right + 8;
        int y = top + 10;
        g.drawString(font, title, x, y, Paper.INK, false);
        y += 13;
        opinion(g, x, y);
        y += 13;
        int limit = top + 126;
        for (Component line : ClientViews.lines(view, "lines")) {
            for (FormattedCharSequence part : font.split(line, left + WIDTH - 8 - x)) {
                if (y + 9 <= limit) {
                    g.drawString(font, part, x, y, Paper.SOFT_INK, false);
                    y += 10;
                }
            }
        }
        if (said != null) {
            List<FormattedCharSequence> speech = font.split(said, WIDTH - 24);
            for (int i = 0; i < Math.min(2, speech.size()); i++) {
                g.drawString(font, speech.get(i), left + 12, top + 131 + i * 10, Paper.INK, false);
            }
        }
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
