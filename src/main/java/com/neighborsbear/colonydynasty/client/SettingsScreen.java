package com.neighborsbear.colonydynasty.client;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.neighborsbear.colonydynasty.platform.BaseScreen;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** 모드 목록과 설정 버튼에서 여는 설정 화면. 이 컴퓨터의 설정이나 월드 안의 서버 설정을 고친다. */
public final class SettingsScreen extends BaseScreen {
    private static final int BUTTON = 100;
    private static final int GAP = 4;
    private static final int COLUMNS = 3;
    private static final int TOP = 40;
    private static final int BOTTOM = 206;

    private final Screen parent;
    /** 고치는 값. 월드 안에서는 서버가 답할 때까지 비어 있다. */
    private SettingsDraft draft;
    /** 서버가 설정을 바꾸지 못하게 했다. */
    private boolean denied;
    /** 내 방식. 역할이 없으면 null이다. */
    private Boolean mine = ClientViews.mortal;
    private final boolean inWorld;

    public SettingsScreen(Screen parent) {
        super(Component.translatable("gui.colonydynasty.settings"));
        this.parent = parent;
        this.inWorld = Minecraft.getInstance().level != null;
        if (!inWorld) {
            draft = SettingsDraft.local();
        }
    }

    /** 서버가 보낸 설정을 받는다. */
    public void receive(CompoundTag tag) {
        if (tag.getBoolean("allowed")) {
            draft = SettingsDraft.server(tag.getCompound("values"));
        } else {
            denied = true;
        }
        rebuildWidgets();
    }

    @Override
    protected void init() {
        if (!inWorld) {
            mine = null;
        }
        if (inWorld && draft == null && !denied) {
            Net.toServer(ClientViews.message("settings"));
        }
        int sections = 0;
        for (String section : draft == null ? List.<String>of() : sections()) {
            int column = sections % COLUMNS;
            int row = sections / COLUMNS;
            addRenderableWidget(Button.builder(Component.translatable("config.colonydynasty.section." + section), button -> minecraft.setScreen(new SettingsPageScreen(this, draft, section, null)))
                    .bounds(left() + column * (BUTTON + GAP), TOP + row * (20 + GAP), BUTTON, 20).build());
            sections++;
        }
        int x = width / 2 - (mine == null ? 104 : 164);
        if (mine != null) {
            addRenderableWidget(Button.builder(Component.translatable("gui.colonydynasty.settings.mine", mode(mine)), button -> {
                mine = !mine;
                rebuildWidgets();
            }).bounds(x, BOTTOM, 120, 20).tooltip(Tooltip.create(Component.translatable("gui.colonydynasty.settings.mine.tip"))).build());
            x += 124;
        }
        boolean valid = draft == null || draft.valid();
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> {
            save();
            onClose();
        }).bounds(x, BOTTOM, BUTTON, 20).build()).active = valid;
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose()).bounds(x + BUTTON + GAP, BOTTOM, BUTTON, 20).build());
    }

    /** 경로의 앞부분 목록. 정의한 순서대로 한 번씩 든다. */
    static List<String> sections() {
        Set<String> sections = new LinkedHashSet<>();
        for (String path : ModConfig.paths()) {
            sections.add(path.substring(0, path.indexOf('.')));
        }
        return new ArrayList<>(sections);
    }

    private int left() {
        return (width - (BUTTON * COLUMNS + GAP * (COLUMNS - 1))) / 2;
    }

    private void save() {
        if (draft != null) {
            draft.save();
        }
        if (mine != null && !mine.equals(ClientViews.mortal)) {
            CompoundTag tag = ClientViews.message("mortal");
            tag.putBoolean("mortal", mine);
            Net.toServer(tag);
        }
    }

    private static Component mode(boolean mortal) {
        return Component.translatable("gui.colonydynasty.mode." + (mortal ? "mortal" : "immortal"));
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
        Component note;
        if (denied) {
            note = Component.translatable("gui.colonydynasty.settings.denied");
        } else if (draft == null) {
            note = Component.translatable("gui.colonydynasty.settings.loading");
        } else {
            note = Component.translatable(inWorld ? "gui.colonydynasty.settings.server" : "gui.colonydynasty.settings.local");
        }
        g.drawCenteredString(font, note, width / 2, 26, 0xFFFF55);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
