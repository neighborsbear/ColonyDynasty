package com.neighborsbear.colonydynasty.platform;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;

/** 이 모드 화면의 바탕. 그리는 순서와 인자가 마인크래프트 버전마다 달라서 여기 모아 둔다. */
public abstract class BaseScreen extends Screen {
    protected BaseScreen(Component title) {
        super(title);
    }

    /** 버튼 밑에 그릴 것. */
    protected abstract void drawBack(GuiGraphics graphics, int mouseX, int mouseY);

    /** 버튼 위에 그릴 것. */
    protected void drawFront(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    /** 참이면 바탕을 어둡게 하거나 흐리게 하지 않는다. 지휘 화면은 세계가 그대로 보여야 한다. */
    protected boolean clear() {
        return false;
    }

    @Override
    public final void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        drawFront(graphics, mouseX, mouseY);
    }

    /** 마우스 휠. 위로 올리면 양수다. */
    public boolean scrolled(double amount) {
        return false;
    }

    @Override
    public final boolean mouseScrolled(double mouseX, double mouseY, double amountX, double amount) {
        return scrolled(amount) || super.mouseScrolled(mouseX, mouseY, amountX, amount);
    }

    @Override
    public final void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!clear()) {
            super.renderBackground(graphics, mouseX, mouseY, partialTick);
        }
        drawBack(graphics, mouseX, mouseY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** 상자 안에 사람을 그린다. footY는 발의 높이다. 상자 밖은 잘라 낸다. */
    protected static void drawPerson(GuiGraphics graphics, LivingEntity entity, int left, int top, int right, int bottom, int footY, int scale, int mouseX, int mouseY) {
        int eyes = footY - (int) (entity.getEyeHeight() * scale);
        float middle = (top + bottom) / 2F;
        // 상자 가운데에 몸의 가운데가 오므로 발이 footY에 닿도록 옮긴다
        float offset = (footY - middle) / scale - entity.getBbHeight() / entity.getScale() / 2;
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, left, top, right, bottom, scale, offset, mouseX, mouseY + middle - eyes, entity);
    }
}
