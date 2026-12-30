package com.neighborsbear.colonydynasty.client;

import com.ldtteam.blockui.BOGuiGraphics;
import com.ldtteam.blockui.Pane;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.ListTag;

/** 시민 창의 오른쪽 아래에 있는 붉은 밀랍 자리에 찍는 인장 칸. 서버가 보낸 시민의 인장을 그린다. */
public final class SealPane extends Pane {
    private static final int WIDTH = 120;
    /** 창에 그려진 밀랍을 덮는 크기. */
    private static final int SIZE = 36;
    private final int colony;
    private final int citizen;

    public SealPane(int colony, int citizen) {
        this.colony = colony;
        this.citizen = citizen;
        setSize(WIDTH, SIZE);
    }

    @Override
    public void drawSelf(BOGuiGraphics g, double mouseX, double mouseY) {
        ListTag seals = ClientViews.sealsOf(colony, citizen);
        // 인장이 하나라도 있으면 밑의 붉은 밀랍을 가려, 비치거나 삐져나오지 않게 한다. 밀랍이 없는 탭도 있다
        Pane wax = getWindow() == null ? null : getWindow().findPaneOfTypeByID("gender", Pane.class);
        if (wax != null) {
            wax.setVisible(seals.isEmpty());
        }
        SealBadge.draw(g, Minecraft.getInstance().font, seals, x + getWidth(), y, SIZE, (int) mouseX, (int) mouseY);
    }
}
