package com.neighborsbear.colonydynasty.client;

import com.mojang.math.Axis;
import com.neighborsbear.colonydynasty.platform.BaseScreen;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.platform.TreatyItem;
import com.neighborsbear.colonydynasty.world.Treaties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/** 조약서. 위에 조약의 종류와 두 집단, 아래에 두 인장. 깨졌으면 비스듬한 붉은 도장이 찍힌다. */
public final class TreatyScreen extends BaseScreen {
    private static final int SEAL = 48;
    private static final int TEXT = 150;

    private final TreatyItem.Data data;
    private int left;
    private int top;

    public TreatyScreen(ItemStack stack) {
        super(Component.translatable("gui.colonydynasty.treaty.title"));
        this.data = TreatyItem.read(stack);
    }

    /** 클라이언트에서 연다. 스택의 자료를 그대로 쓴다. */
    public static void open(ItemStack stack) {
        Minecraft.getInstance().setScreen(new TreatyScreen(stack));
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        left = (width - Parchment.WIDTH) / 2;
        top = (height - Parchment.HEIGHT) / 2;
        Parchment.sheet(g, left, top);
        centered(g, Component.translatable("treaty.colonydynasty." + kind()), left + Parchment.WIDTH / 2, top + 26, Parchment.INK);
        String names = Net.read(data.nameA()).getString() + " · " + Net.read(data.nameB()).getString();
        centered(g, font.plainSubstrByWidth(names, 340), left + Parchment.WIDTH / 2, top + 50, Parchment.INK);
        centered(g, Component.translatable("gui.colonydynasty.treaty.day", data.day()), left + Parchment.WIDTH / 2, top + 66, Parchment.SOFT);
        int y = top + 92;
        SealDraw.draw(g, left + 70, y, SEAL, data.sealA());
        SealDraw.draw(g, left + Parchment.WIDTH - 70 - SEAL, y, SEAL, data.sealB());
        centered(g, font.plainSubstrByWidth(Component.translatable("gui.colonydynasty.seal.head", data.headA()).getString(), TEXT), left + 70 + SEAL / 2, y + SEAL + 8, Parchment.INK);
        centered(g, font.plainSubstrByWidth(Component.translatable("gui.colonydynasty.seal.head", data.headB()).getString(), TEXT), left + Parchment.WIDTH - 70 - SEAL / 2, y + SEAL + 8, Parchment.INK);
        // 합의 내용을 한두 줄로
        int lineY = top + 176;
        for (var line : font.split(Component.translatable("treaty.colonydynasty." + kind() + ".body"), Parchment.WIDTH - 60)) {
            if (lineY > top + 186) {
                break;
            }
            g.drawString(font, line, left + 30, lineY, Parchment.SOFT, false);
            lineY += 10;
        }
        if (data.broken()) {
            stamp(g);
        }
    }

    /** 깨진 조약에 찍는 붉은 도장. 두 배 크기에 붉은 테두리, 조금 비스듬하다. */
    private void stamp(GuiGraphics g) {
        g.pose().pushPose();
        g.pose().translate(left + Parchment.WIDTH / 2.0, top + 124, 0);
        g.pose().mulPose(Axis.ZP.rotation(-0.35F));
        g.pose().scale(2F, 2F, 1F);
        g.renderOutline(-30, -9, 60, 18, Parchment.RED);
        centered(g, Component.translatable("gui.colonydynasty.treaty.broken"), 0, -4, Parchment.RED);
        g.pose().popPose();
    }

    /** 양피지 위의 글이라 그림자 없이 가운데에 쓴다. */
    private void centered(GuiGraphics g, Component text, int x, int y, int color) {
        g.drawString(font, text, x - font.width(text) / 2, y, color, false);
    }

    private void centered(GuiGraphics g, String text, int x, int y, int color) {
        centered(g, Component.literal(text), x, y, color);
    }

    private String kind() {
        return data.kind().name().toLowerCase(Locale.ROOT);
    }
}
