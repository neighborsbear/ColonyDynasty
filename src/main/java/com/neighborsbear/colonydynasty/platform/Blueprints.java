package com.neighborsbear.colonydynasty.platform;

import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.storage.StructurePackMeta;
import com.ldtteam.structurize.storage.StructurePacks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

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

    /**
     * 지금 스레드에서 읽는다. 없는 도면이면 null이다.
     * 이름으로 읽는 메서드는 싱글플레이에서 플레이어가 접속할 때까지 기다리므로, 땅을 만드는 동안에는 파일의 자리로 읽어야 한다.
     */
    public static Blueprint read(ServerLevel level, String pack, String path) {
        StructurePackMeta meta = StructurePacks.getStructurePack(pack);
        return meta == null ? null : StructurePacks.getBlueprint(pack, meta.getPath().resolve(meta.getNormalizedSubPath(path)), true, level.registryAccess());
    }

    /** 만들고 있는 땅에 놓은 블록의 내용을 채운다. */
    public static void fill(BlockEntity block, CompoundTag tag, ServerLevel level) {
        block.loadWithComponents(tag, level.registryAccess());
    }
}
