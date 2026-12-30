package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.core.Seal;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.world.Seals;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

import java.util.List;

/** 정보 화면의 오른쪽 위에 찍는 작은 인장. 서버가 보낸 목록의 첫째가 그 사람의 집단이다. */
public final class SealBadge {
    /** 첫 인장의 칸. 글과 겹치지 않도록 이 너비만큼 비워 둔다. */
    public static final int SIZE = 24;
    /** 둘째부터의 인장 칸. */
    public static final int SMALL = 16;
    private static final int GAP = 2;

    private SealBadge() {
    }

    private static int size(int index) {
        return index == 0 ? SIZE : SMALL;
    }

    /** 인장들이 차지하는 너비. 글의 너비를 이만큼 줄인다. */
    public static int width(ListTag seals) {
        int total = 0;
        for (int i = 0; i < seals.size(); i++) {
            total += size(i) + (i > 0 ? GAP : 0);
        }
        return total;
    }

    /** right에서 왼쪽으로 한 줄에 찍는다. 마우스를 올리면 집단과 수장을 적는다. */
    public static void draw(GuiGraphics g, Font font, ListTag seals, int right, int top, int mouseX, int mouseY) {
        draw(g, font, seals, right, top, SIZE, mouseX, mouseY);
    }

    /** first는 첫 인장의 크기다. */
    public static void draw(GuiGraphics g, Font font, ListTag seals, int right, int top, int first, int mouseX, int mouseY) {
        int cursor = right;
        for (int i = 0; i < seals.size(); i++) {
            CompoundTag view = seals.getCompound(i);
            int size = i == 0 ? first : SMALL;
            int x = cursor - size;
            Seal seal = Seals.read(view.getCompound("seal"));
            SealDraw.draw(g, x, top, size, seal);
            if (mouseX >= x && mouseX < x + size && mouseY >= top && mouseY < top + size) {
                String head = view.getString("head");
                List<Component> lines = List.of(
                        Component.translatable("gui.colonydynasty.seal.of", Net.read(view.getString("name")).getString()),
                        Component.translatable("gui.colonydynasty.seal.head", head.isEmpty() ? "-" : head));
                g.renderComponentTooltip(font, lines, mouseX, mouseY);
            }
            cursor = x - GAP;
        }
    }

    /** 목록을 빈 목록으로 읽는다. */
    public static ListTag of(CompoundTag tag) {
        return tag.getList("seals", Tag.TAG_COMPOUND);
    }
}
