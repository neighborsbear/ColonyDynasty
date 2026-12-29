package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Story;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;

import java.util.Arrays;
import java.util.List;

/** 연대기: 큰 선택을 한 줄씩 남긴다. */
public final class Stories {
    /** 연대기에 적는 별명의 이름 앞에 붙는 말. */
    static final String EPITHET = "epithet.colonydynasty.";

    private Stories() {
    }

    public static long day(MinecraftServer server) {
        return server.overworld().getGameTime() / Life.DAY;
    }

    public static void tell(MinecraftServer server, String key, String place, Object... args) {
        List<String> words = Arrays.stream(args).map(arg -> arg instanceof Component text ? text.getString() : String.valueOf(arg)).toList();
        WorldData.get(server).tell(new Story(day(server), key, place, words));
    }

    public static MutableComponent text(Story story) {
        Object[] args = new Object[story.args().size() + 1];
        args[0] = story.place();
        for (int i = 1; i < args.length; i++) {
            String word = story.args().get(i - 1);
            // 화폐의 이름과 별명은 보는 사람의 언어로 나온다
            args[i] = word.startsWith(EPITHET) ? Component.translatable(word) : word.startsWith(Reforms.CURRENCY) ? Component.translatableWithFallback(word, word.substring(Reforms.CURRENCY.length())) : word;
        }
        return Component.translatable("story.colonydynasty." + story.key(), args);
    }
}
