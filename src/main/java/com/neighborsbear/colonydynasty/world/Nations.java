package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Nation;
import com.neighborsbear.colonydynasty.core.Reform;
import com.neighborsbear.colonydynasty.platform.Body;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 국가: 플레이어가 다스리는 정착지와 이웃을 모은 것. */
public final class Nations {
    /** 정착지마다의 경험치 보너스. 시민이 배울 때마다 세지 않도록 미리 계산해 둔다. */
    private static final Map<String, Double> BONUS = new HashMap<>();

    private Nations() {
    }

    public static void clear() {
        BONUS.clear();
    }

    /** 플레이어가 주인인 정착지들. */
    static List<IColony> colonies(MinecraftServer server, UUID player) {
        List<IColony> owned = new ArrayList<>();
        for (IColony colony : IColonyManager.getInstance().getAllColonies()) {
            if (DynastyService.level(colony) != null && player.equals(Realm.king(colony))) {
                owned.add(colony);
            }
        }
        return owned;
    }

    /** 플레이어가 결정권을 가진 이웃들. 조공만 바치는 곳은 빠진다. */
    static List<Land> lands(WorldData data, UUID player) {
        return data.lands.values().stream().filter(land -> player.equals(land.owner) && !land.tributary && !land.ruined).toList();
    }

    /** 정착지가 없는 왕의 본거지: 다스리는 이웃 가운데 가장 큰 곳. 없으면 null. */
    static Land seat(WorldData data, UUID player) {
        return lands(data, player).stream().max(Comparator.comparingInt((Land l) -> l.scale.ordinal()).thenComparingDouble(l -> l.people)).orElse(null);
    }

    /** 정착지나 이웃을 다스리는 왕인지. */
    public static boolean king(MinecraftServer server, UUID player) {
        return !colonies(server, player).isEmpty() || seat(WorldData.get(server), player) != null;
    }

    public static int holdings(MinecraftServer server, UUID player) {
        WorldData data = WorldData.get(server);
        Nation nation = data.nations.get(player);
        return colonies(server, player).size() + lands(data, player).size()
                + (nation == null ? 0 : (int) nation.vassals.stream().filter(key -> Citizens.byKey(key) != null).count());
    }

    static Nation.Title title(MinecraftServer server, UUID player) {
        return Nation.Title.of(holdings(server, player));
    }

    /** 이 정착지가 속한 국가. 없으면 null. */
    static Nation of(WorldData data, IColony colony) {
        String key = Citizens.key(colony);
        Nation own = data.nations.get(Realm.king(colony));
        return own != null ? own : data.nations.values().stream().filter(n -> n.vassals.contains(key)).findFirst().orElse(null);
    }

    static Component name(MinecraftServer server, Nation nation) {
        return Component.translatable("nation.colonydynasty." + title(server, nation.owner).key(), nation.name);
    }

    public static double bonus(IColony colony) {
        return BONUS.getOrDefault(Citizens.key(colony), 0.0);
    }

    /** PlayerService.INTERVAL마다 부른다. */
    static void tick(MinecraftServer server) {
        BONUS.clear();
        WorldData data = WorldData.get(server);
        for (Nation nation : List.copyOf(data.nations.values())) {
            // 정착지 번호는 다시 쓰이므로, 삭제된 정착지가 남으면 새 정착지가 저절로 이 국가에 들어온다
            if (nation.vassals.removeIf(key -> Citizens.byKey(key) == null)) {
                data.setDirty();
            }
            if (holdings(server, nation.owner) == 0) {
                data.nations.remove(nation.owner);
                data.setDirty();
                Stories.tell(server, "nation_fallen", nation.name);
                continue;
            }
            double learning = title(server, nation.owner).learning;
            colonies(server, nation.owner).forEach(colony -> BONUS.put(Citizens.key(colony), learning));
            nation.vassals.forEach(key -> BONUS.put(key, learning));
        }
    }

    static Result found(ServerPlayer player, String name) {
        WorldData data = WorldData.get(player.server);
        name = name.trim();
        if (name.isEmpty() || name.length() > PlayerService.MAX_NAME) {
            return Result.fail("bad_name", PlayerService.MAX_NAME);
        }
        Nation nation = data.nations.get(player.getUUID());
        if (nation != null) {
            nation.name = name;
            data.setDirty();
            return Result.ok("done");
        }
        if (holdings(player.server, player.getUUID()) < ModConfig.nationHoldings()) {
            return Result.fail("nation_small", ModConfig.nationHoldings());
        }
        nation = new Nation(player.getUUID(), name, Stories.day(player.server));
        data.nations.put(player.getUUID(), nation);
        data.setDirty();
        Stories.tell(player.server, "nation", name, PlayerService.nameOf(player));
        Component news = Component.translatable("story.colonydynasty.nation", name, PlayerService.nameOf(player)).withStyle(ChatFormatting.GOLD);
        player.server.getPlayerList().getPlayers().forEach(p -> p.sendSystemMessage(news));
        Body.title(player, name(player.server, nation), Component.translatable("message.colonydynasty.nation_founded"));
        tick(player.server);
        return Result.ok("done");
    }

    /** 왕위가 바뀌어 옛 왕에게 정착지가 남지 않았으면, 다스리던 땅과 국가도 새 왕에게 넘어간다. */
    static void inherit(MinecraftServer server, UUID old, UUID next) {
        if (!colonies(server, old).isEmpty()) {
            return;
        }
        WorldData data = WorldData.get(server);
        data.lands.values().stream().filter(land -> old.equals(land.owner)).forEach(land -> {
            land.owner = next;
            if (land.relations.containsKey(old)) {
                land.relations.put(next, land.relations.remove(old));
            }
        });
        data.rivalries.stream().filter(r -> r.has(old) && !r.has(next)).forEach(r -> {
            if (old.equals(r.attacker)) {
                r.attacker = next;
            } else {
                r.defender = next;
            }
            r.peace = null;
        });
        Reform reform = data.reforms.remove(old);
        if (reform != null) {
            data.reforms.putIfAbsent(next, reform);
        }
        Nation nation = data.nations.remove(old);
        if (nation != null && !data.nations.containsKey(next)) {
            Nation moved = new Nation(next, nation.name, nation.founded);
            moved.vassals.addAll(nation.vassals);
            data.nations.put(next, moved);
        }
        data.setDirty();
    }

    /** 자기 정착지를 이끌고 다른 플레이어의 국가에 들어간다. */
    static Result swear(ServerPlayer player, UUID lord) {
        WorldData data = WorldData.get(player.server);
        Nation nation = data.nations.get(lord);
        List<IColony> own = colonies(player.server, player.getUUID());
        if (nation == null || own.isEmpty() || data.nations.containsKey(player.getUUID())) {
            return Result.fail("not_now");
        }
        own.forEach(colony -> nation.vassals.add(Citizens.key(colony)));
        data.setDirty();
        Stories.tell(player.server, "sworn", own.get(0).getName(), nation.name);
        return Result.ok("sworn", nation.name);
    }

    /** 국가에서 나온다. 봉신이 스스로 나오거나 주인이 놓아준다. */
    static Result release(MinecraftServer server, Nation nation, String colony) {
        nation.vassals.remove(colony);
        WorldData.get(server).setDirty();
        return Result.ok("done");
    }
}
