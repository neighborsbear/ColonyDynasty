package com.neighborsbear.colonydynasty.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.core.Seal;
import com.neighborsbear.colonydynasty.platform.Ids;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * 인장 그림. 밀랍 바탕(색을 입힘), 층마다 무늬(색을 입힘), 맨 위의 음영 순서로 그린다.
 * 무늬는 밀랍 안의 16/24 크기 자리에 겹친다.
 */
public final class SealDraw {
    private static final ResourceLocation WAX = Ids.of(ColonyDynasty.MOD_ID, "textures/gui/seal_wax.png");
    private static final ResourceLocation PATTERNS = Ids.of(ColonyDynasty.MOD_ID, "textures/gui/seal_patterns.png");

    private SealDraw() {
    }

    /** 인장 하나를 size x size로 그린다. */
    public static void draw(GuiGraphics g, int x, int y, int size, Seal seal) {
        RenderSystem.enableBlend();
        tint(Seal.rgb(seal.base()));
        g.blit(WAX, x, y, size, size, 0, 0, 24, 24, 48, 24);
        untint();
        int inset = size * 4 / 24;
        int cell = size * 16 / 24;
        for (Seal.Layer layer : seal.layers()) {
            int index = Seal.PATTERNS.indexOf(layer.pattern());
            if (index >= 0) {
                pattern(g, x + inset, y + inset, cell, index, layer.dye());
            }
        }
        g.blit(WAX, x, y, size, size, 24, 0, 24, 24, 48, 24);
        RenderSystem.disableBlend();
    }

    /** 무늬 한 칸만 색을 입혀 그린다. 격자의 그림으로 쓴다. */
    public static void pattern(GuiGraphics g, int x, int y, int size, int index, int dye) {
        tint(Seal.rgb(dye));
        g.blit(PATTERNS, x, y, size, size, (index % 16) * 16, (index / 16) * 16, 16, 16, 256, 64);
        untint();
    }

    private static void tint(int rgb) {
        RenderSystem.setShaderColor(((rgb >> 16) & 0xFF) / 255F, ((rgb >> 8) & 0xFF) / 255F, (rgb & 0xFF) / 255F, 1F);
    }

    private static void untint() {
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }
}
