package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.platform.Ids;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** MineColonies 창과 같은 종이와 버튼. 그림은 함께 깔린 MineColonies의 것을 그대로 불러 쓴다. */
final class Parchment {
    static final int WIDTH = 400;
    static final int HEIGHT = 244;
    static final int INK = 0xFF1E140C;
    static final int SOFT = 0xFF6B5136;
    static final int RED = 0xFF9E2A20;
    static final int GREEN = 0xFF3C6E28;
    private static final int LINE = 0x55805E38;
    private static final ResourceLocation SHEET = hut("builder_paper_wide2");
    private static final ResourceLocation BUTTON = hut("builder_button_medium_large");
    private static final ResourceLocation BUTTON_OFF = hut("builder_button_medium_large_disabled");
    private static final int BUTTON_WIDTH = 129;
    private static final int BUTTON_HEIGHT = 17;

    private Parchment() {
    }

    private static ResourceLocation hut(String name) {
        return Ids.of("minecolonies", "textures/gui/builderhut/" + name + ".png");
    }

    static void sheet(GuiGraphics g, int x, int y) {
        g.blit(SHEET, x, y, 0, 0, WIDTH, HEIGHT, WIDTH, HEIGHT);
    }

    static void line(GuiGraphics g, int x, int y, int width) {
        g.fill(x, y, x + width, y + 1, LINE);
    }

    static void column(GuiGraphics g, int x, int y, int height) {
        g.fill(x, y, x + 1, y + height, LINE);
    }

    /** 너비에 맞게 자른 한 줄. */
    static FormattedCharSequence clip(Font font, Component text, int width) {
        List<FormattedCharSequence> parts = font.split(text, width);
        return parts.isEmpty() ? FormattedCharSequence.EMPTY : parts.get(0);
    }

    /** 돈 하나의 그림과 값. */
    record Unit(ItemStack stack, long value) {
    }

    /** 값을 돈의 그림과 수로 그리고 그 너비를 돌려준다. units는 비싼 것부터다. */
    static int money(GuiGraphics g, Font font, List<Unit> units, long amount, int x, int y, int color) {
        int at = x;
        for (int i = 0; i < units.size(); i++) {
            long count = amount / units.get(i).value;
            amount %= units.get(i).value;
            if (count > 0 || at == x && i == units.size() - 1) {
                small(g, units.get(i).stack, at, y - 1);
                g.drawString(font, String.valueOf(count), at + 11, y, color, false);
                at += 15 + font.width(String.valueOf(count));
            }
        }
        return at - x;
    }

    static int moneyWidth(Font font, List<Unit> units, long amount) {
        int width = 0;
        for (int i = 0; i < units.size(); i++) {
            long count = amount / units.get(i).value;
            amount %= units.get(i).value;
            if (count > 0 || width == 0 && i == units.size() - 1) {
                width += 15 + font.width(String.valueOf(count));
            }
        }
        return width;
    }

    /** 글 한 줄 높이의 작은 그림. */
    static void small(GuiGraphics g, ItemStack stack, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.625F, 0.625F, 1);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }

    /** 종이로 된 버튼. */
    static final class Tab extends Button {
        Tab(int x, int y, int width, int height, Component text, OnPress press) {
            super(x, y, width, height, text, press, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            ResourceLocation image = active ? BUTTON : BUTTON_OFF;
            // 양 끝의 찢긴 가장자리가 늘어나지 않게 반씩 그린다
            int half = getWidth() / 2;
            g.blit(image, getX(), getY(), half, getHeight(), 0, 0, half, BUTTON_HEIGHT, BUTTON_WIDTH, BUTTON_HEIGHT);
            g.blit(image, getX() + half, getY(), getWidth() - half, getHeight(), BUTTON_WIDTH - (getWidth() - half), 0, getWidth() - half, BUTTON_HEIGHT, BUTTON_WIDTH, BUTTON_HEIGHT);
            if (active && isHoveredOrFocused()) {
                g.fill(getX() + 2, getY() + 1, getX() + getWidth() - 2, getY() + getHeight() - 2, 0x30B28019);
            }
            Font font = Minecraft.getInstance().font;
            g.drawString(font, getMessage(), getX() + (getWidth() - font.width(getMessage())) / 2, getY() + (getHeight() - 8) / 2, active ? INK : 0xFFD8D2BE, false);
        }
    }
}
