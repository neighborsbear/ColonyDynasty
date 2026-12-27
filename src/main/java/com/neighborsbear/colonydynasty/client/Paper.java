package com.neighborsbear.colonydynasty.client;

import net.minecraft.client.gui.GuiGraphics;

/** MineColonies 창과 어울리는 양피지 색의 바탕. */
final class Paper {
    static final int INK = 0xFF2E2014;
    static final int SOFT_INK = 0xFF5A4630;
    static final int EDGE = 0xFF6B5136;
    private static final int PAPER = 0xFFEBDDB9;
    private static final int LIGHT = 0xFFF7EDD0;
    private static final int SHADE = 0xFFCDB88A;

    private Paper() {
    }

    static void panel(GuiGraphics g, int x, int y, int width, int height) {
        g.fill(x - 2, y - 2, x + width + 2, y + height + 2, INK);
        g.fill(x - 1, y - 1, x + width + 1, y + height + 1, EDGE);
        g.fill(x, y, x + width, y + height, LIGHT);
        g.fill(x + 1, y + 1, x + width, y + height, SHADE);
        g.fill(x + 1, y + 1, x + width - 1, y + height - 1, PAPER);
    }

    static void inset(GuiGraphics g, int x, int y, int width, int height) {
        g.fill(x, y, x + width, y + height, EDGE);
        g.fillGradient(x + 1, y + 1, x + width - 1, y + height - 1, 0xFF9FB2AE, 0xFF6F7F78);
    }
}
