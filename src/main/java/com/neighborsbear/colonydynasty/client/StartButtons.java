package com.neighborsbear.colonydynasty.client;

import java.util.Map;

import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** 월드 만들기 화면에 시작 왕국 버튼 두 개를 단다. 마지막 행 아래 3행이다. */
public final class StartButtons {
    private static final int ROW = 3;

    private StartButtons() {
    }

    public static void add(GridLayout layout, Screen screen) {
        Button[] toggle = new Button[1];
        toggle[0] = Button.builder(label(), button -> {
            ModConfig.put(Map.of("start.kingdom", String.valueOf(!kingdom())));
            toggle[0].setMessage(label());
        }).bounds(0, 0, 150, 20).tooltip(Tooltip.create(Component.translatable("gui.colonydynasty.settings.start_kingdom.tip"))).build();
        layout.addChild(toggle[0], ROW, 0);
        layout.addChild(Button.builder(Component.translatable("gui.colonydynasty.settings.start_open"), button -> {
            SettingsDraft draft = SettingsDraft.local();
            Minecraft.getInstance().setScreen(new SettingsPageScreen(screen, draft, "start", () -> {
                draft.save();
                toggle[0].setMessage(label());
            }));
        }).bounds(0, 0, 150, 20).build(), ROW, 1);
    }

    private static boolean kingdom() {
        return Boolean.TRUE.equals(ModConfig.value("start.kingdom"));
    }

    private static Component label() {
        return Component.translatable("gui.colonydynasty.settings.start_kingdom", kingdom() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
    }
}
