package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.platform.BaseScreen;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** 목록 설정 하나를 줄마다 고치는 화면. 줄마다 한 항목이다. */
public final class SettingsListScreen extends BaseScreen {
    private static final int WIDTH = 300;

    private final Screen parent;
    private final SettingsDraft draft;
    private final String path;
    /** 열 때의 글. 취소하면 이것으로 되돌린다. */
    private final String before;
    private Button done;

    public SettingsListScreen(Screen parent, SettingsDraft draft, String path) {
        super(Component.translatable("config.colonydynasty." + path));
        this.parent = parent;
        this.draft = draft;
        this.path = path;
        this.before = draft.get(path);
    }

    @Override
    protected void init() {
        int left = (width - WIDTH) / 2;
        int top = 70;
        MultiLineEditBox box = new MultiLineEditBox(font, left, top, WIDTH, height - top - 40, Component.translatable("config.colonydynasty." + path), Component.empty());
        box.setValue(draft.get(path));
        box.setValueListener(text -> {
            draft.set(path, text);
            done.active = ModConfig.parse(path, text) != null;
        });
        addRenderableWidget(box);
        done = addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).bounds(width / 2 - 104, height - 28, 100, 20).build());
        done.active = ModConfig.parse(path, draft.get(path)) != null;
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> {
            draft.set(path, before);
            onClose();
        }).bounds(width / 2 + 4, height - 28, 100, 20).build());
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
        int left = (width - WIDTH) / 2;
        int y = 26;
        for (var line : font.split(Component.translatable("config.colonydynasty." + path + ".tip"), WIDTH)) {
            g.drawString(font, line, left, y, 0xAAAAAA);
            y += 10;
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
