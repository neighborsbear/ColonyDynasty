package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.core.Seal;
import com.neighborsbear.colonydynasty.platform.BaseScreen;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.world.Seals;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** 인장 꾸미기. 왼쪽에 미리 보기, 가운데에 무늬, 오른쪽에 색, 아래에 층의 목록과 단추. 320x240 안에 든다. */
public final class SealScreen extends BaseScreen {
    private static final int WIDTH = 320;
    private static final int HEIGHT = 240;
    private static final int COLUMNS = 9;
    private static final int CELL = 17;
    private static final int SWATCH = 12;
    private static final int ROW = 10;
    private static final int LIST = 8;
    private static final int BUTTON_Y = 216;

    private final CompoundTag view;
    private final Screen parent;
    private final String key;
    private int base;
    private final List<Seal.Layer> layers = new ArrayList<>();
    /** 지금 고른 무늬 색. */
    private int dye = 15;
    /** true면 색 칸을 누를 때 바탕색을 바꾼다. */
    private boolean baseMode;
    private Parchment.Tab mode;
    private int left;
    private int top;

    public SealScreen(CompoundTag view, Screen parent) {
        super(Component.translatable("gui.colonydynasty.seal.title"));
        this.view = view;
        this.parent = parent;
        this.key = view.getString("key");
        Seal seal = Seals.read(view.getCompound("seal"));
        this.base = seal.base();
        layers.addAll(seal.layers());
    }

    private Seal current() {
        return new Seal(base, List.copyOf(layers));
    }

    @Override
    protected void init() {
        clearWidgets();
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        int x = left + 4;
        mode = addRenderableWidget(new Parchment.Tab(x, top + BUTTON_Y, 80, 18, modeText(), b -> {
            baseMode = !baseMode;
            mode.setMessage(modeText());
        }));
        x += 84;
        addRenderableWidget(new Parchment.Tab(x, top + BUTTON_Y, 55, 18, Component.translatable("gui.colonydynasty.seal.undo"), b -> {
            if (!layers.isEmpty()) {
                layers.remove(layers.size() - 1);
            }
        }));
        x += 58;
        addRenderableWidget(new Parchment.Tab(x, top + BUTTON_Y, 55, 18, Component.translatable("gui.colonydynasty.seal.clear"), b -> layers.clear()));
        x += 58;
        addRenderableWidget(new Parchment.Tab(x, top + BUTTON_Y, 55, 18, Component.translatable("gui.colonydynasty.seal.done"), b -> {
            CompoundTag tag = ClientViews.message("seal_save");
            tag.putString("key", key);
            tag.put("seal", Seals.write(current(), new CompoundTag()));
            Net.toServer(tag);
            minecraft.setScreen(parent);
        }));
        x += 58;
        addRenderableWidget(new Parchment.Tab(x, top + BUTTON_Y, 55, 18, Component.translatable("gui.colonydynasty.seal.cancel"), b -> onClose()));
    }

    private Component modeText() {
        return Component.translatable(baseMode ? "gui.colonydynasty.seal.pick.base" : "gui.colonydynasty.seal.pick.layer");
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    private static int gridX(int left, int index) {
        return left + 108 + (index % COLUMNS) * CELL;
    }

    private int gridY(int index) {
        return top + 20 + (index / COLUMNS) * CELL;
    }

    private int swatchX(int dye) {
        return left + 272 + (dye / 8) * (SWATCH + 2);
    }

    private int swatchY(int dye) {
        return top + 20 + (dye % 8) * (SWATCH + 1);
    }

    private int listX(int index) {
        return left + 10 + (index / LIST) * 150;
    }

    private int listY(int index) {
        return top + 131 + (index % LIST) * ROW;
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        Paper.panel(g, left, top, WIDTH, HEIGHT);
        g.drawString(font, getTitle(), left + (WIDTH - font.width(getTitle())) / 2, top + 8, Paper.INK, false);
        SealDraw.draw(g, left + 8, top + 16, 96, current());
        g.drawString(font, Parchment.clip(font, Net.read(view.getString("name")), 90), left + 10, top + 112, Paper.SOFT_INK, false);
        for (int i = 0; i < Seal.PATTERNS.size(); i++) {
            int x = gridX(left, i);
            int y = gridY(i);
            g.fill(x, y, x + 16, y + 16, 0x33000000);
            SealDraw.pattern(g, x, y, 16, i, dye);
        }
        for (int d = 0; d < 16; d++) {
            int x = swatchX(d);
            int y = swatchY(d);
            boolean chosen = baseMode ? d == base : d == dye;
            g.fill(x - 1, y - 1, x + SWATCH + 1, y + SWATCH + 1, chosen ? Paper.INK : Paper.EDGE);
            g.fill(x, y, x + SWATCH, y + SWATCH, 0xFF000000 | Seal.rgb(d));
        }
        g.drawString(font, Component.translatable("gui.colonydynasty.seal.layers"), left + 10, top + 122, Paper.INK, false);
        Component note = layers.size() >= Seal.MAX_LAYERS ? Component.translatable("gui.colonydynasty.seal.full")
                : Component.translatable("gui.colonydynasty.seal.hint");
        g.drawString(font, Parchment.clip(font, note, 220), left + 46, top + 122, Paper.SOFT_INK, false);
        for (int i = 0; i < layers.size(); i++) {
            int x = listX(i);
            int y = listY(i);
            String name = Component.translatable("gui.colonydynasty.seal.pattern." + layers.get(i).pattern()).getString();
            g.drawString(font, Parchment.clip(font, Component.literal((i + 1) + ". " + name), 96), x, y, Paper.INK, false);
            g.drawString(font, "^", x + 112, y, Paper.SOFT_INK, false);
            g.drawString(font, "v", x + 124, y, Paper.SOFT_INK, false);
            g.drawString(font, "x", x + 136, y, Parchment.RED, false);
        }
    }

    @Override
    protected void drawFront(GuiGraphics g, int mouseX, int mouseY) {
        for (int i = 0; i < Seal.PATTERNS.size(); i++) {
            int x = gridX(left, i);
            int y = gridY(i);
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
                g.renderTooltip(font, Component.translatable("gui.colonydynasty.seal.pattern." + Seal.PATTERNS.get(i)), mouseX, mouseY);
            }
        }
        for (int d = 0; d < 16; d++) {
            int x = swatchX(d);
            int y = swatchY(d);
            if (mouseX >= x && mouseX < x + SWATCH && mouseY >= y && mouseY < y + SWATCH) {
                g.renderTooltip(font, Component.translatable("gui.colonydynasty.seal.dye." + DYES[d]), mouseX, mouseY);
            }
        }
        if (mouseX >= left + 8 && mouseX < left + 104 && mouseY >= top + 16 && mouseY < top + 112) {
            g.renderTooltip(font, Component.translatable("gui.colonydynasty.seal.head", view.getString("head").isEmpty() ? "-" : view.getString("head")), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        for (int i = 0; i < Seal.PATTERNS.size(); i++) {
            int x = gridX(left, i);
            int y = gridY(i);
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
                if (layers.size() < Seal.MAX_LAYERS) {
                    layers.add(new Seal.Layer(Seal.PATTERNS.get(i), dye));
                }
                return true;
            }
        }
        for (int d = 0; d < 16; d++) {
            int x = swatchX(d);
            int y = swatchY(d);
            if (mouseX >= x && mouseX < x + SWATCH && mouseY >= y && mouseY < y + SWATCH) {
                if (baseMode) {
                    base = d;
                } else {
                    dye = d;
                }
                return true;
            }
        }
        for (int i = 0; i < layers.size(); i++) {
            int x = listX(i);
            int y = listY(i);
            if (mouseY < y || mouseY >= y + ROW || mouseX < x || mouseX >= x + 146) {
                continue;
            }
            if (mouseX >= x + 136) {
                layers.remove(i);
            } else if (mouseX >= x + 124) {
                if (i + 1 < layers.size()) {
                    java.util.Collections.swap(layers, i, i + 1);
                }
            } else if (mouseX >= x + 112) {
                if (i > 0) {
                    java.util.Collections.swap(layers, i, i - 1);
                }
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static final String[] DYES = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"};
}
