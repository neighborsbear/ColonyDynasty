package com.neighborsbear.colonydynasty.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.world.item.ItemStack;

/** 봉한 편지 속의 책을 바닐라 책 화면으로 연다. 책 화면은 버전마다 다르니 여기서만 부른다. */
public final class LetterScreen {
    private LetterScreen() {
    }

    public static void open(ItemStack book) {
        BookViewScreen.BookAccess access = BookViewScreen.BookAccess.fromItem(book);
        if (access != null) {
            Minecraft.getInstance().setScreen(new BookViewScreen(access));
        }
    }
}
