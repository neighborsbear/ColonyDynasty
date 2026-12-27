package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.platform.BaseScreen;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** 왕조나 귀족 가문을 여는 화면. 가문 이름과 플레이어의 방식을 고른다. */
public final class FoundingScreen extends BaseScreen {
    private static final int WIDTH = 300;
    private static final int HEIGHT = 214;

    private final boolean noble;
    private boolean female;
    private boolean mortal;
    private String name = "";
    private Button found;
    private int left;
    private int top;

    /** noble이면 시민 플레이어가 귀족 가문을 여는 것이다. */
    FoundingScreen(boolean female, boolean mortal, boolean noble) {
        super(Component.translatable("gui.colonydynasty.found.title" + (noble ? ".noble" : "")));
        this.noble = noble;
        this.female = female;
        this.mortal = mortal;
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = Math.max(2, (height - HEIGHT) / 2);
        EditBox box = new EditBox(font, left + 90, top + 28, 120, 18, Component.translatable("gui.colonydynasty.found.name"));
        box.setMaxLength(32);
        box.setValue(name);
        box.setResponder(value -> {
            name = value;
            found.active = !value.isBlank();
        });
        addRenderableWidget(box);
        addRenderableWidget(Button.builder(Component.translatable("gui.colonydynasty.found." + (female ? "female" : "male")), button -> {
            female = !female;
            rebuildWidgets();
        }).bounds(left + 216, top + 27, 74, 20).build());
        choice(false, left + 10);
        choice(true, left + 153);
        found = addRenderableWidget(Button.builder(Component.translatable("gui.colonydynasty.found.confirm" + (noble ? ".noble" : "")), button -> confirm())
                .bounds(left + 10, top + HEIGHT - 28, 137, 20).build());
        found.active = !name.isBlank();
        addRenderableWidget(Button.builder(Component.translatable("gui.colonydynasty.found.later"), button -> onClose())
                .bounds(left + 153, top + HEIGHT - 28, 137, 20).build());
        setInitialFocus(box);
    }

    private void choice(boolean value, int x) {
        Button button = addRenderableWidget(Button.builder(Component.translatable("gui.colonydynasty.mode." + (value ? "mortal" : "immortal")), pressed -> {
            mortal = value;
            rebuildWidgets();
        }).bounds(x, top + 56, 137, 20).build());
        button.active = mortal != value;
    }

    private void confirm() {
        CompoundTag tag = ClientViews.message("found");
        tag.putString("name", name);
        tag.putBoolean("female", female);
        tag.putBoolean("mortal", mortal);
        Net.toServer(tag);
        onClose();
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        Paper.panel(g, left, top, WIDTH, HEIGHT);
        g.drawString(font, title, left + (WIDTH - font.width(title)) / 2, top + 10, Paper.INK, false);
        g.drawString(font, Component.translatable("gui.colonydynasty.found.name"), left + 12, top + 33, Paper.INK, false);
        describe(g, "immortal", left + 10, !mortal);
        describe(g, "mortal", left + 153, mortal);
        g.drawString(font, Component.translatable("gui.colonydynasty.found.note"), left + 12, top + HEIGHT - 42, Paper.SOFT_INK, false);
    }

    private void describe(GuiGraphics g, String mode, int x, boolean chosen) {
        g.fill(x - 1, top + 79, x + 138, top + HEIGHT - 47, chosen ? 0xFFB28019 : Paper.EDGE);
        g.fill(x, top + 80, x + 137, top + HEIGHT - 48, chosen ? 0xFFF7EDD0 : 0xFFDDCDA4);
        int y = top + 84;
        for (FormattedCharSequence line : font.split(Component.translatable("gui.colonydynasty.mode." + mode + ".text"), 129)) {
            g.drawString(font, line, x + 4, y, chosen ? Paper.INK : Paper.SOFT_INK, false);
            y += 10;
        }
    }
}
