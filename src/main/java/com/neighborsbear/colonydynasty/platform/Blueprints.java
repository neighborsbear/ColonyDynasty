package com.neighborsbear.colonydynasty.platform;

import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.storage.StructurePacks;
import net.minecraft.server.level.ServerLevel;

import java.util.concurrent.CompletableFuture;

/** MineColonies 도면을 읽는다. 인자가 마인크래프트 버전마다 다르다. */
public final class Blueprints {
    private Blueprints() {
    }

    public static boolean ready(String pack) {
        return StructurePacks.hasPack(pack);
    }

    /** 다른 스레드에서 읽는다. 없는 도면이면 null이 나온다. */
    public static CompletableFuture<Blueprint> load(ServerLevel level, String pack, String path) {
        return StructurePacks.getBlueprintFuture(pack, path, level.registryAccess());
    }
}
