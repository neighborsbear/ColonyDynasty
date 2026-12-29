package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.IVisitorData;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.neighborsbear.colonydynasty.compat.PirateMod;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Tale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec2;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** 선술집의 방문자가 이웃의 소식을 들려준다. 방문자마다 하루에 한 번이다. */
public final class Rumors {
    /** 이보다 먼 곳의 소문은 돌지 않는다. */
    private static final double RANGE = 8000;
    /** 마지막으로 이야기한 날. */
    private static final Map<String, Long> HEARD = new HashMap<>();

    private Rumors() {
    }

    static void clear() {
        HEARD.clear();
    }

    /** 플레이어가 누군가를 우클릭했다. 방문자가 아니면 아무 일도 없다. */
    public static void onTalk(ServerPlayer player, Entity target) {
        if (target instanceof AbstractEntityCitizen citizen && citizen.getCitizenData() instanceof IVisitorData visitor && visitor.getColony() != null) {
            long today = Stories.day(player.server);
            String key = visitor.getColony().getID() + ":" + visitor.getId();
            Long last = HEARD.put(key, today);
            if (last == null || last != today) {
                // 이어지는 시드는 첫 난수가 비슷해서 날마다 같은 이야기가 나온다. 큰 수를 곱해 흩는다
                Component rumor = pick(player, new Random((key.hashCode() * 31L + today) * 0x9E3779B97F4A7C15L));
                player.sendSystemMessage(Component.translatable("rumor.colonydynasty.said", visitor.getName(), rumor).withStyle(ChatFormatting.AQUA));
            }
        }
    }

    /** 들려줄 이야기를 고른다. 모르던 이웃의 이야기를 들으면 그곳을 알게 된다. */
    public static Component pick(ServerPlayer player, Random random) {
        WorldData data = WorldData.get(player.server);
        String dimension = player.level().dimension().location().toString();
        List<Land> lands = data.lands.values().stream().filter(l -> !l.ruined && l.dimension.equals(dimension) && Lands.distance(player, l) < RANGE)
                .sorted(Comparator.comparingDouble(l -> Lands.distance(player, l))).toList();
        Land unknown = lands.stream().filter(l -> !l.known).findFirst().orElse(null);
        if (unknown != null && random.nextInt(2) == 0) {
            unknown.known = true;
            data.setDirty();
            Stories.tell(player.server, "found_by_rumor", unknown.name);
            return text("found", unknown.name, Component.translatable("scale.colonydynasty." + unknown.scale.key()), Board.where(player, unknown));
        }
        // 네 번에 한 번쯤은 바다의 소문이다
        Vec2 pirates = random.nextInt(4) == 0 ? PirateMod.sea(player.serverLevel(), player.getX(), player.getZ()) : null;
        if (pirates != null) {
            return text("pirates", Board.where(player, pirates.x, pirates.y));
        }
        List<Land> known = lands.stream().filter(l -> l.known).toList();
        Land angry = known.stream().filter(l -> l.owner == null && l.relation(player.getUUID()).war == null && l.relation(player.getUUID()).opinion <= -60).findFirst().orElse(null);
        if (angry != null && random.nextInt(2) == 0) {
            return text("threat", angry.name, Math.round(angry.army));
        }
        if (!known.isEmpty()) {
            Land land = known.get(random.nextInt(known.size()));
            long today = Stories.day(player.server);
            List<Tale> tales = land.tales(today - 100, today, 3);
            if (!tales.isEmpty()) {
                Tale tale = tales.get(random.nextInt(tales.size()));
                return text("tale", today - tale.day(), Component.translatable("tale.colonydynasty." + tale.kind().key(), land.name));
            }
        }
        return text("quiet");
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("rumor.colonydynasty." + key, args);
    }
}
