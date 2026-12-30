package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.world.CourtTexts;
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
    private final List<String> names;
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
        names = guests.stream().map(Guest::name).toList();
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
            Button button = addRenderableWidget(Button.builder(Component.translatable(key(choice), names.toArray()), pressed -> answer(index))
                    .bounds(left + 8, row(i), BUTTON, 20).tooltip(Tooltip.create(CourtTexts.details(choice, names, new double[]{view.getDouble("shield"), view.getDouble("shrink")}))).build());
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

    /** 궁정 사건의 정착지 인장. 이웃 인장은 사건에 이웃이 적히지 않아 아직 없다. */
    @Override
    protected void drawFront(GuiGraphics g, int mouseX, int mouseY) {
        super.drawFront(g, mouseX, mouseY);
        SealBadge.draw(g, font, SealBadge.of(view), left + WIDTH - 8, top + 8, mouseX, mouseY);
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        Paper.panel(g, left, top, WIDTH, HEIGHT);
        g.drawString(font, title, left + 10, top + 8, Paper.INK, false);
        Component side = chosen == null ? Component.translatable("gui.colonydynasty.court.left", view.getString("left")) : Component.empty();
        int seals = SealBadge.width(SealBadge.of(view));
        g.drawString(font, side, left + WIDTH - 10 - (seals > 0 ? seals + 4 : 0) - font.width(side), top + 8, Paper.SOFT_INK, false);
        int x = left + 8;
        for (Guest guest : guests) {
            Paper.inset(g, x, top + 20, PORTRAIT, 74);
            drawPerson(g, guest.body, x + 1, top + 21, x + PORTRAIT - 1, top + 93, top + 90, 31, mouseX, mouseY);
            // 긴 이름은 자르지 않고 칸에 맞게 줄여 쓴다
            float fit = Math.min(1F, (float) PORTRAIT / font.width(guest.name));
            g.pose().pushPose();
            g.pose().translate(x + (PORTRAIT - font.width(guest.name) * fit) / 2, top + 97 + (1 - fit) * 4, 0);
            g.pose().scale(fit, fit, 1);
            g.drawString(font, guest.name, 0, 0, Paper.INK, false);
            g.pose().popPose();
            String opinion = String.format("%+d", guest.opinion);
            g.drawString(font, opinion, x + (PORTRAIT - font.width(opinion)) / 2, top + 107, guest.opinion >= 0 ? 0xFF3F7A2C : 0xFFB8443A, false);
            x += PORTRAIT + 4;
        }
        boolean good = view.getBoolean("good");
        text(g, Component.translatable(chosen == null ? "court.colonydynasty." + event.key() + ".story." + view.getInt("story")
                : key(chosen) + (good ? ".good" : ".bad"), names()), x + 6, top + 22, left + WIDTH - 10 - (seals > 0 ? seals + 4 : 0), Paper.INK);
        if (chosen != null) {
            Integer actual = view.contains("prestige") ? view.getInt("prestige") : null;
            text(g, CourtTexts.effects(chosen, good, names, new double[]{view.getDouble("shield"), view.getDouble("shrink")}, actual), left + 12, top + 126, left + WIDTH - 12, Paper.SOFT_INK);
            return;
        }
        for (int i = 0; i < event.choices.size(); i++) {
            boolean poor = view.getInt("gold") < event.choices.get(i).gold();
            g.drawString(font, CourtTexts.price(event.choices.get(i)), left + 16 + BUTTON, row(i) + 6, poor ? 0xFFB8443A : Paper.SOFT_INK, false);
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
}
