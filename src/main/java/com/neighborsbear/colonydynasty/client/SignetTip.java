package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.platform.SignetItem;
import com.neighborsbear.colonydynasty.core.Seal;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;

/** 인장을 툴팁에서 48칸 그림으로 보여 준다. */
public final class SignetTip implements ClientTooltipComponent {
    private static final int SIZE = 48;
    private final Seal seal;

    public SignetTip(SignetItem.Tip tip) {
        this.seal = tip.seal();
    }

    @Override
    public int getHeight() {
        return SIZE + 2;
    }

    @Override
    public int getWidth(Font font) {
        return SIZE;
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics g) {
        SealDraw.draw(g, x, y + 1, SIZE, seal);
    }
}
