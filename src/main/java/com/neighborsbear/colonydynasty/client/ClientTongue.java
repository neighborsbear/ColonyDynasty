package com.neighborsbear.colonydynasty.client;

import net.minecraft.client.Minecraft;

/** 게임의 언어. 전용 서버에서는 이 클래스를 부르지 않는다. */
public final class ClientTongue {
    private ClientTongue() {
    }

    public static boolean korean() {
        return "ko_kr".equals(Minecraft.getInstance().getLanguageManager().getSelected());
    }
}
