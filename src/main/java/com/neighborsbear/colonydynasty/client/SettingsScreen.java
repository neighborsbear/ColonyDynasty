package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.platform.BaseScreen;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** 모드 목록에서 여는 설정 화면. 자주 바꾸는 것만 있고 나머지는 설정 파일에서 바꾼다. */
public final class SettingsScreen extends BaseScreen {
    private static final int WIDTH = 260;

    private final Screen parent;
    private Boolean mine = ClientViews.mortal;
    private boolean defaultMortal = ModConfig.defaultMortal();
    private int playerDays = ModConfig.playerDays();
    private int citizenDays = ModConfig.citizenDays();
    private boolean everyoneAges = ModConfig.everyoneAges();
    private boolean deathIsFinal = ModConfig.deathIsFinal();
    private boolean mcaVillagers = ModConfig.mcaVillagers();
    private int spread = (int) Math.round(ModConfig.lifeSpread() * 100);
    private int row;
    private int step;
    private final List<Label> labels = new ArrayList<>();
    /** 시작 왕국 설정 화면. 나갔다 들어와도 고치던 값이 남도록 한 번 만든 것을 계속 쓴다. */
    private StartSettingsScreen start;

    private record Label(Component text, int y) {
    }

    public SettingsScreen(Screen parent) {
        super(Component.translatable("gui.colonydynasty.settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        labels.clear();
        // 낮은 화면에서도 아래의 단추가 잘리지 않게 줄 사이를 좁힌다
        step = Math.max(20, Math.min(22, (height - 26 - 24) / 9));
        row = Math.max(26, height / 2 - 100);
        if (minecraft.level == null) {
            mine = null;
        }
        if (mine != null) {
            option("mine", mode(mine), () -> mine = !mine);
        }
        option("default", mode(defaultMortal), () -> defaultMortal = !defaultMortal);
        number("player_days", playerDays, 100000, value -> playerDays = value);
        number("citizen_days", citizenDays, 100000, value -> citizenDays = value);
        number("spread", spread, 90, value -> spread = value);
        option("everyone", yes(everyoneAges), () -> everyoneAges = !everyoneAges);
        option("final", yes(deathIsFinal), () -> deathIsFinal = !deathIsFinal);
        option("mca", yes(mcaVillagers), () -> mcaVillagers = !mcaVillagers);
        addRenderableWidget(Button.builder(Component.translatable("gui.colonydynasty.settings.start_open"), button -> {
            if (start == null) {
                start = new StartSettingsScreen(this);
            }
            minecraft.setScreen(start);
        }).bounds((width - WIDTH) / 2, row, WIDTH, 20).build());
        row += step;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> {
            save();
            onClose();
        }).bounds(width / 2 - 130, row + 2, 128, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose()).bounds(width / 2 + 2, row + 2, 128, 20).build());
    }

    private void option(String key, Component value, Runnable change) {
        addRenderableWidget(Button.builder(Component.translatable("gui.colonydynasty.settings." + key, value), button -> {
            change.run();
            rebuildWidgets();
        }).bounds((width - WIDTH) / 2, row, WIDTH, 20).tooltip(Tooltip.create(Component.translatable("gui.colonydynasty.settings." + key + ".tip"))).build());
        row += step;
    }

    /** 숫자를 직접 적는 칸. 비워 두면 0이다. */
    private void number(String key, int value, int max, IntConsumer change) {
        Component name = Component.translatable("gui.colonydynasty.settings." + key);
        labels.add(new Label(name, row + 6));
        EditBox box = new EditBox(font, (width + WIDTH) / 2 - 61, row + 1, 60, 18, name);
        box.setMaxLength(6);
        box.setFilter(text -> text.chars().allMatch(c -> c >= '0' && c <= '9'));
        box.setValue(String.valueOf(value));
        box.setResponder(text -> change.accept(text.isEmpty() ? 0 : Math.min(max, Integer.parseInt(text))));
        box.setTooltip(Tooltip.create(Component.translatable("gui.colonydynasty.settings." + key + ".tip")));
        addRenderableWidget(box);
        row += step;
    }

    private static Component mode(boolean mortal) {
        return Component.translatable("gui.colonydynasty.mode." + (mortal ? "mortal" : "immortal"));
    }

    private static Component yes(boolean value) {
        return value ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
    }

    private void save() {
        ModConfig.save(defaultMortal, playerDays, citizenDays, spread / 100.0, everyoneAges, deathIsFinal, mcaVillagers);
        if (mine != null && !mine.equals(ClientViews.mortal)) {
            CompoundTag tag = ClientViews.message("mortal");
            tag.putBoolean("mortal", mine);
            Net.toServer(tag);
        }
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
        labels.forEach(label -> g.drawString(font, label.text, (width - WIDTH) / 2 + 4, label.y, 0xFFFFFF));
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
