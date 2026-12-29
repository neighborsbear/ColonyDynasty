package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.platform.BaseScreen;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** 시작 왕국 설정. 설정 화면에서 열고, 저장하면 설정 화면으로 돌아간다. */
public final class StartSettingsScreen extends BaseScreen {
    private static final int WIDTH = 260;
    private static final int MAX_BORDER = 59_999_968;

    private final Screen parent;
    private boolean kingdom = ModConfig.startKingdom();
    private Scale scale = ModConfig.startScale();
    private int border = ModConfig.startBorder();
    private boolean protection = ModConfig.startProtection();
    private int row;
    private final List<Label> labels = new ArrayList<>();

    private record Label(Component text, int y) {
    }

    public StartSettingsScreen(Screen parent) {
        super(Component.translatable("gui.colonydynasty.settings.start_title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        labels.clear();
        row = Math.max(44, height / 2 - 100);
        option("start.kingdom", yes(kingdom), () -> kingdom = !kingdom);
        option("start.scale", Component.translatable("scale.colonydynasty." + scale.key()), () -> scale = scale.next() == scale ? Scale.HAMLET : scale.next());
        number("start.border", border, MAX_BORDER, value -> border = value);
        option("start.protection", yes(protection), () -> protection = !protection);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> {
            ModConfig.saveStart(kingdom, scale, border, protection);
            onClose();
        }).bounds(width / 2 - 130, row + 8, 128, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose()).bounds(width / 2 + 2, row + 8, 128, 20).build());
    }

    private void option(String key, Component value, Runnable change) {
        addRenderableWidget(Button.builder(Component.translatable("gui.colonydynasty.settings." + key, value), button -> {
            change.run();
            rebuildWidgets();
        }).bounds((width - WIDTH) / 2, row, WIDTH, 20).tooltip(Tooltip.create(Component.translatable("gui.colonydynasty.settings." + key + ".tip"))).build());
        row += 22;
    }

    /** 경계 너비를 직접 적는 칸. 최대 자릿수는 설정의 최댓값에 맞춘다. */
    private void number(String key, int value, int max, java.util.function.IntConsumer change) {
        Component name = Component.translatable("gui.colonydynasty.settings." + key);
        labels.add(new Label(name, row + 6));
        EditBox box = new EditBox(font, (width + WIDTH) / 2 - 91, row + 1, 90, 18, name);
        box.setMaxLength(String.valueOf(max).length());
        box.setFilter(text -> text.chars().allMatch(c -> c >= '0' && c <= '9'));
        box.setValue(String.valueOf(value));
        box.setResponder(text -> change.accept(text.isEmpty() ? 0 : Math.min(max, Integer.parseInt(text))));
        box.setTooltip(Tooltip.create(Component.translatable("gui.colonydynasty.settings." + key + ".tip")));
        addRenderableWidget(box);
        row += 22;
    }

    private static Component yes(boolean value) {
        return value ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
        // 이 값은 새 월드를 만들 때만 쓰인다. 서버는 서버의 설정 파일을 고쳐야 한다
        g.drawCenteredString(font, Component.translatable("gui.colonydynasty.settings.start_note"), width / 2, 26, 0xFFD27F);
        labels.forEach(label -> g.drawString(font, label.text, (width - WIDTH) / 2 + 4, label.y, 0xFFFFFF));
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
