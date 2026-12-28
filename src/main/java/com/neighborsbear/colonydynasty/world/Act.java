package com.neighborsbear.colonydynasty.world;

import net.minecraft.network.chat.Component;

/**
 * 화면의 버튼 하나. 이름은 act.colonydynasty.key, 설명은 act.colonydynasty.key.tip이다.
 *
 * @param why   지금 할 수 없는 이유. 할 수 있으면 null
 * @param grave 되돌리기 어려워 한 번 더 묻는 일
 */
public record Act(String key, Component why, boolean grave, Object... args) {
    static Act of(String key, Component why, Object... args) {
        return new Act(key, why, false, args);
    }

    static Act grave(String key, Component why, Object... args) {
        return new Act(key, why, true, args);
    }

    static Component why(String key, Object... args) {
        return Component.translatable("why.colonydynasty." + key, args);
    }

    /** ok면 null, 아니면 이유. */
    static Component need(boolean ok, String key, Object... args) {
        return ok ? null : why(key, args);
    }
}
