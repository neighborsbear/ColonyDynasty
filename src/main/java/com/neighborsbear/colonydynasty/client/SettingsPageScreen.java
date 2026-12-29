package com.neighborsbear.colonydynasty.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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

/** 갈래 하나의 설정을 한 줄에 하나씩 고치는 화면. */
public final class SettingsPageScreen extends BaseScreen {
    private static final int WIDTH = 300;
    private static final int ROW = 22;
    private static final int TOP = 44;
    private static final int BOTTOM = 26;
    private static final int CONTROL = 110;

    private record Label(Component text, int y) {
    }

    private final Screen parent;
    private final SettingsDraft draft;
    private final String section;
    /** 갈래를 닫을 때 부른다. 없으면 null이다. */
    private final Runnable closed;
    private final List<String> paths = new ArrayList<>();
    private final List<Label> labels = new ArrayList<>();
    private int scroll;
    private int maxScroll;

    public SettingsPageScreen(Screen parent, SettingsDraft draft, String section, Runnable closed) {
        super(Component.translatable("config.colonydynasty.section." + section));
        this.parent = parent;
        this.draft = draft;
        this.section = section;
        this.closed = closed;
        for (String path : ModConfig.paths()) {
            if (path.startsWith(section + ".")) {
                paths.add(path);
            }
        }
    }

    @Override
    protected void init() {
        labels.clear();
        int left = (width - WIDTH) / 2;
        int viewBottom = height - 34;
        maxScroll = Math.max(0, TOP + paths.size() * ROW - viewBottom);
        scroll = Math.min(scroll, maxScroll);
        for (int i = 0; i < paths.size(); i++) {
            int y = TOP + i * ROW - scroll;
            if (y >= TOP && y + 18 <= viewBottom) {
                row(paths.get(i), left, y);
            }
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).bounds(width / 2 - 104, height - BOTTOM, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.colonydynasty.settings.reset"), button -> {
            draft.reset(section);
            rebuildWidgets();
        }).bounds(width / 2 + 4, height - BOTTOM, 100, 20).build());
    }

    private void row(String path, int left, int y) {
        Component name = Component.translatable("config.colonydynasty." + path);
        Object base = ModConfig.fallback(path);
        Component tip = tooltip(path, base);
        labels.add(new Label(name, y + 6));
        int x = left + WIDTH - CONTROL;
        if (base instanceof Boolean) {
            boolean on = Boolean.parseBoolean(draft.get(path));
            addRenderableWidget(Button.builder(on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF, button -> {
                draft.set(path, String.valueOf(!on));
                rebuildWidgets();
            }).bounds(x, y, CONTROL, 20).tooltip(Tooltip.create(tip)).build());
        } else if (base instanceof Enum<?> constant) {
            Object[] all = constant.getDeclaringClass().getEnumConstants();
            Object parsed = ModConfig.parse(path, draft.get(path));
            Enum<?> current = parsed instanceof Enum<?> value ? value : constant;
            int index = java.util.Arrays.asList(all).indexOf(current);
            Object next = all[(index + 1) % all.length];
            addRenderableWidget(Button.builder(enumName(current), button -> {
                draft.set(path, ((Enum<?>) next).name());
                rebuildWidgets();
            }).bounds(x, y, CONTROL, 20).tooltip(Tooltip.create(tip)).build());
        } else if (base instanceof List<?>) {
            addRenderableWidget(Button.builder(Component.translatable("gui.colonydynasty.settings.edit"), button -> minecraft.setScreen(new SettingsListScreen(this, draft, path)))
                    .bounds(x, y, CONTROL, 20).tooltip(Tooltip.create(tip)).build());
        } else {
            EditBox box = new EditBox(font, left + WIDTH - 80, y + 1, 80, 18, name);
            box.setMaxLength(16);
            box.setValue(draft.get(path));
            box.setTextColor(ModConfig.parse(path, draft.get(path)) == null ? 0xFF5555 : 0xE0E0E0);
            box.setResponder(text -> {
                draft.set(path, text);
                box.setTextColor(ModConfig.parse(path, text) == null ? 0xFF5555 : 0xE0E0E0);
            });
            box.setTooltip(Tooltip.create(tip));
            addRenderableWidget(box);
        }
    }

    /** 툴팁: 설명, 기본값, 숫자라면 주석의 범위. */
    private static Component tooltip(String path, Object base) {
        Component text = Component.translatable("config.colonydynasty." + path + ".tip");
        if (base instanceof List<?>) {
            return text;
        }
        Component value;
        if (base instanceof Boolean) {
            value = Boolean.TRUE.equals(base) ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
        } else if (base instanceof Enum<?> constant) {
            value = enumName(constant);
        } else {
            value = Component.literal(String.valueOf(base));
        }
        Component result = text.copy().append("\n").append(Component.translatable("gui.colonydynasty.settings.default_value", value));
        String comment = ModConfig.comment(path);
        int range = comment == null ? -1 : comment.indexOf("Range:");
        if (range >= 0) {
            result = result.copy().append("\n").append(Component.translatable("gui.colonydynasty.settings.range", comment.substring(range + 6).trim()));
        }
        return result;
    }

    /** 열거형 값의 이름. 규모는 있는 번역을 쓴다. */
    static Component enumName(Enum<?> constant) {
        if (constant instanceof Scale scale) {
            return Component.translatable("scale.colonydynasty." + scale.key());
        }
        return Component.translatable("config.colonydynasty.value." + constant.name().toLowerCase(Locale.ROOT));
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
        if ("start".equals(section)) {
            g.drawCenteredString(font, Component.translatable("gui.colonydynasty.settings.start_note"), width / 2, 26, 0xFFFF55);
        }
        int left = (width - WIDTH) / 2;
        labels.forEach(label -> g.drawString(font, label.text, left + 4, label.y, 0xFFFFFF));
        if (scroll > 0) {
            g.drawString(font, "▲", left + WIDTH + 6, TOP, 0xFFFFFF);
        }
        if (scroll < maxScroll) {
            g.drawString(font, "▼", left + WIDTH + 6, height - 52, 0xFFFFFF);
        }
    }

    /** 휠로 넘긴다. 위로 올리면 위로 간다. */
    @Override
    public boolean scrolled(double amount) {
        int next = Math.max(0, Math.min(maxScroll, scroll - (int) Math.signum(amount) * ROW));
        if (next == scroll) {
            return false;
        }
        scroll = next;
        rebuildWidgets();
        return true;
    }

    @Override
    public void onClose() {
        if (closed != null) {
            closed.run();
        }
        minecraft.setScreen(parent);
    }
}
