package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.platform.ModItems;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** 인벤토리에서 내 능력치를 여는 버튼. 조합법 책을 열어 창이 움직이면 따라간다. */
public final class AbilityButton extends Button {
    private final AbstractContainerScreen<?> screen;

    public AbilityButton(AbstractContainerScreen<?> screen) {
        super(0, 0, 20, 18, Component.empty(), button -> ClientViews.askSelf(), DEFAULT_NARRATION);
        this.screen = screen;
        setTooltip(Tooltip.create(Component.translatable("gui.colonydynasty.my_ability")));
        follow();
    }

    private void follow() {
        boolean creative = screen instanceof CreativeModeInventoryScreen;
        setX(screen.getGuiLeft() + (creative ? -24 : 128));
        setY(screen.getGuiTop() + (creative ? 6 : 61));
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        follow();
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
        graphics.renderItem(new ItemStack(ModItems.CROWN.get()), getX() + 2, getY() + 1);
    }
}
