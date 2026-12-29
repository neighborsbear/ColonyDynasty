package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.CourtEvent.Choice;
import com.neighborsbear.colonydynasty.core.CourtEvent.Effect;
import com.neighborsbear.colonydynasty.platform.BaseScreen;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.world.Money;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Mob;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 궁정 사건의 이야기를 읽고 답을 고르는 화면. 답하면 같은 화면에 결과가 나온다. */
public final class CourtScreen extends BaseScreen {
    private static final int WIDTH = 392;
    private static final int HEIGHT = 216;
    private static final int PORTRAIT = 62;
    private static final int BUTTON = 150;

    private record Guest(String name, int opinion, Mob body) {
    }

    private final CompoundTag view;
    private final CourtEvent event;
    private final List<Guest> guests = new ArrayList<>();
    /** 고른 답. 아직 고르지 않았으면 null. */
    private final Choice chosen;
    private int left;
    private int top;

    CourtScreen(CompoundTag view) {
        super(Component.translatable("court.colonydynasty." + view.getString("event")));
        this.view = view;
        event = CourtEvent.byKey(view.getString("event"));
        chosen = view.contains("choice") ? event.choices.get(view.getInt("choice")) : null;
        for (Tag entry : view.getList("people", Tag.TAG_COMPOUND)) {
            CompoundTag guest = (CompoundTag) entry;
            guests.add(new Guest(guest.getString("name"), guest.getInt("opinion"),
                    McaLooks.create(Minecraft.getInstance().level, guest.getCompound("look"), guest.getBoolean("child"))));
        }
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = Math.max(2, (height - HEIGHT) / 2);
        if (chosen != null) {
            addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                    .bounds(left + (WIDTH - BUTTON) / 2, top + HEIGHT - 28, BUTTON, 20).build());
            return;
        }
        for (int i = 0; i < event.choices.size(); i++) {
            Choice choice = event.choices.get(i);
            int index = i;
            Button button = addRenderableWidget(Button.builder(Component.translatable(key(choice)), pressed -> answer(index))
                    .bounds(left + 8, row(i), BUTTON, 20).tooltip(Tooltip.create(details(choice))).build());
            button.active = view.getInt("gold") >= choice.gold();
        }
    }

    private int row(int index) {
        return top + HEIGHT - 8 - (event.choices.size() - index) * 22;
    }

    private String key(Choice choice) {
        return "court.colonydynasty." + event.key() + "." + choice.key();
    }

    private void answer(int index) {
        CompoundTag tag = ClientViews.message("court");
        tag.putUUID("id", view.getUUID("id"));
        tag.putInt("choice", index);
        Net.toServer(tag);
        onClose();
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        Paper.panel(g, left, top, WIDTH, HEIGHT);
        g.drawString(font, title, left + 10, top + 8, Paper.INK, false);
        Component side = chosen == null ? Component.translatable("gui.colonydynasty.court.left", view.getString("left")) : Component.empty();
        g.drawString(font, side, left + WIDTH - 10 - font.width(side), top + 8, Paper.SOFT_INK, false);
        int x = left + 8;
        for (Guest guest : guests) {
            Paper.inset(g, x, top + 20, PORTRAIT, 74);
            drawPerson(g, guest.body, x + 1, top + 21, x + PORTRAIT - 1, top + 93, top + 90, 31, mouseX, mouseY);
            String name = font.plainSubstrByWidth(guest.name, PORTRAIT);
            g.drawString(font, name, x + (PORTRAIT - font.width(name)) / 2, top + 97, Paper.INK, false);
            String opinion = String.format("%+d", guest.opinion);
            g.drawString(font, opinion, x + (PORTRAIT - font.width(opinion)) / 2, top + 107, guest.opinion >= 0 ? 0xFF3F7A2C : 0xFFB8443A, false);
            x += PORTRAIT + 4;
        }
        boolean good = view.getBoolean("good");
        text(g, Component.translatable(chosen == null ? "court.colonydynasty." + event.key() + ".story." + view.getInt("story")
                : key(chosen) + (good ? ".good" : ".bad"), names()), x + 6, top + 22, left + WIDTH - 10, Paper.INK);
        if (chosen != null) {
            text(g, effects(chosen, good), left + 12, top + 126, left + WIDTH - 12, Paper.SOFT_INK);
            return;
        }
        for (int i = 0; i < event.choices.size(); i++) {
            boolean poor = view.getInt("gold") < event.choices.get(i).gold();
            g.drawString(font, price(event.choices.get(i)), left + 16 + BUTTON, row(i) + 6, poor ? 0xFFB8443A : Paper.SOFT_INK, false);
        }
    }

    private void text(GuiGraphics g, Component text, int x, int y, int right, int color) {
        for (FormattedCharSequence line : font.split(text, right - x)) {
            g.drawString(font, line, x, y, color, false);
            y += 10;
        }
    }

    private Object[] names() {
        Object[] names = {"", "", "", view.getString("house")};
        for (int i = 0; i < guests.size(); i++) {
            names[i] = guests.get(i).name;
        }
        return names;
    }

    /** 버튼 옆의 짧은 설명: 드는 금괴와 성공 확률. */
    private static Component price(Choice choice) {
        MutableComponent line = Component.empty();
        if (choice.gold() > 0) {
            line.append(Component.translatable("gui.colonydynasty.court.gold", Money.gold(choice.gold())));
        }
        if (choice.chance() < 1) {
            line.append(choice.gold() > 0 ? "  " : "").append(Component.translatable("gui.colonydynasty.court.chance", Math.round(choice.chance() * 100)));
        }
        return line;
    }

    private Component details(Choice choice) {
        if (choice.chance() >= 1) {
            return effects(choice, true);
        }
        return Component.translatable("gui.colonydynasty.court.good").append("\n").append(effects(choice, true))
                .append("\n").append(Component.translatable("gui.colonydynasty.court.bad")).append("\n").append(effects(choice, false));
    }

    private Component effects(Choice choice, boolean good) {
        Effect effect = choice.effect(good);
        List<Component> parts = new ArrayList<>();
        if (effect.prestige() != 0) {
            parts.add(effect("prestige", signed(effect.prestige())));
        }
        for (int i = 0; i < guests.size(); i++) {
            if (effect.opinion(i) != 0) {
                parts.add(effect("opinion", guests.get(i).name, signed(effect.opinion(i))));
            }
        }
        if (effect.levels() != 0) {
            parts.add(effect(effect.levels() > 0 ? "levels" : "weak", guests.get(0).name, signed(effect.levels())));
        }
        if (effect.days() != 0) {
            parts.add(effect("days", guests.get(0).name, effect.days()));
        }
        if (good && choice.growth() != null) {
            if (choice.growth().aptitude() != null) {
                parts.add(effect("learn", guests.get(0).name, Component.translatable("aptitude.colonydynasty." + choice.growth().aptitude().key()), signed(choice.growth().points())));
            }
            if (choice.growth().nature() != null) {
                parts.add(effect("nature", guests.get(0).name, Component.translatable("personality.colonydynasty." + choice.growth().nature().key())));
            }
        }
        if (choice.act() == CourtEvent.Act.NAME_HEIR) {
            parts.add(effect("heir", guests.get(0).name));
        } else if (choice.act() == CourtEvent.Act.REMARRY) {
            parts.add(effect("remarry", guests.get(0).name, guests.get(2).name));
        } else if (choice.act() != CourtEvent.Act.NONE) {
            parts.add(effect(choice.act().name().toLowerCase(Locale.ROOT), guests.get(0).name));
        }
        if (parts.isEmpty()) {
            return effect("none");
        }
        MutableComponent all = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            all.append(i == 0 ? "" : "\n").append(parts.get(i));
        }
        return all;
    }

    private static MutableComponent effect(String key, Object... args) {
        return Component.translatable("gui.colonydynasty.court.effect." + key, args);
    }

    private static String signed(int value) {
        return String.format("%+d", value);
    }
}
