package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Battle;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Squad;
import com.neighborsbear.colonydynasty.platform.ModEntities;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 지휘 화면. 전투 중인 플레이어가 전장을 위에서 내려다보며 병사에게 명령을 내린다. 화면이 열려 있는 동안 서버가 상태를 보낸다. */
public final class Commands {
    /** 상태를 보내는 간격(틱). */
    static final int INTERVAL = 10;
    /** 한 번에 받는 병사의 수. 이보다 많으면 명령을 버린다. */
    static final int MAX_IDS = 2000;
    /** 한 번에 보내는 적의 수. */
    static final int MAX_FOES = 400;
    /** 화면을 연 플레이어들. */
    private static final Set<UUID> WATCHERS = new HashSet<>();

    private Commands() {
    }

    public static void clear() {
        WATCHERS.clear();
    }

    /** 이 플레이어가 치르고 있는 싸움. 없으면 null. */
    public static Battle current(ServerPlayer player) {
        for (Land land : WorldData.get(player.server).lands.values()) {
            var relation = land.relations.get(player.getUUID());
            if (relation != null && relation.war != null && relation.war.battle != null) {
                return relation.war.battle;
            }
        }
        // 플레이어끼리의 싸움도 지휘 화면에서 연다
        return Rivals.fightOf(WorldData.get(player.server), player.getUUID());
    }

    /** 지휘 화면을 연다. 싸움이 없거나 쓰러졌으면 까닭을 글로 알린다. */
    public static void open(ServerPlayer player) {
        Battle battle = current(player);
        if (battle == null || Downing.out(player)) {
            WATCHERS.remove(player.getUUID());
            player.sendSystemMessage(Component.translatable("message.colonydynasty.command_none").withStyle(ChatFormatting.RED));
            return;
        }
        WATCHERS.add(player.getUUID());
        send(player, battle, true);
    }

    /** 지휘 화면을 닫았다. 더 보내지 않는다. */
    public static void close(ServerPlayer player) {
        WATCHERS.remove(player.getUUID());
    }

    /** 화면을 연 플레이어에게 상태를 보낸다. 싸움이 끝났거나 쓰러졌으면 닫게 한다. 싸움 틱과 같이 부른다. */
    static void tick(MinecraftServer server) {
        for (UUID id : List.copyOf(WATCHERS)) {
            ServerPlayer player = Realm.online(server, id);
            if (player == null) {
                WATCHERS.remove(id);
                continue;
            }
            Battle battle = current(player);
            if (battle == null || Downing.out(player)) {
                WATCHERS.remove(id);
                Net.toPlayer(player, closed());
            } else {
                send(player, battle, false);
            }
        }
    }

    private static CompoundTag closed() {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "command_close");
        return tag;
    }

    /** 지휘 화면이 보내는 명령을 받는다. 확인은 Battles.command가 한다. */
    public static void order(ServerPlayer player, CompoundTag tag) {
        Battle battle = current(player);
        if (battle != null) {
            order(player, battle, tag);
        }
    }

    /** 이 싸움에 대한 명령을 받는다. 시험도 이 자리로 부른다. */
    public static void order(ServerPlayer player, Battle battle, CompoundTag tag) {
        Battle.Order order = orderOf(tag.getString("order"));
        int[] ids = tag.getIntArray("ids");
        if (order == null || ids.length > MAX_IDS) {
            return;
        }
        long squad = tag.contains("squad", Tag.TAG_LONG) ? tag.getLong("squad") : 0;
        int[] spot = tag.contains("spot", Tag.TAG_INT_ARRAY) ? tag.getIntArray("spot") : null;
        if (spot != null && (spot.length != 3 || !inReach(battle, spot))) {
            // 전장에서 먼 자리나 잘못된 자리는 거절한다
            player.sendSystemMessage(Component.translatable("message.colonydynasty.command_refused").withStyle(ChatFormatting.RED));
            return;
        }
        int foe = tag.contains("foe", Tag.TAG_INT) ? tag.getInt("foe") : -1;
        if (!Battles.command(player, battle, order, ids, squad, spot, foe)) {
            player.sendSystemMessage(Component.translatable("message.colonydynasty.command_refused").withStyle(ChatFormatting.RED));
        }
    }

    /** 공성 무기의 예약 명령을 받는다. 싸움이 없으면 버린다. */
    public static void engine(ServerPlayer player, CompoundTag tag) {
        Battle battle = current(player);
        if (battle != null && !Downing.out(player)) {
            Sieges.handle(player, battle, tag);
        }
    }

    /** 명령 이름을 정확히 맞춰 본다. 모르는 이름이면 null이다. */
    private static Battle.Order orderOf(String key) {
        for (Battle.Order order : Battle.Order.values()) {
            if (order.key().equals(key)) {
                return order;
            }
        }
        return null;
    }

    /** 자리가 전장 가까이 있는지. 높이는 세지 않는다. 수가 너무 커도 거절한다. */
    private static boolean inReach(Battle battle, int[] spot) {
        for (int value : spot) {
            if (Math.abs(value) > 30_000_000) {
                return false;
            }
        }
        return Math.hypot(spot[0] + 0.5 - battle.x, spot[2] + 0.5 - battle.z) <= Battles.REACH;
    }

    /** 화면의 내용을 보낸다. open이면 화면을 새로 연다. 아니면 열려 있을 때만 바꾼다. 병사와 적은 몸이 있는 것만 엔티티 번호를 붙인다. */
    private static void send(ServerPlayer player, Battle battle, boolean open) {
        ServerLevel level = player.serverLevel();
        Map<Battle.Troop, Entity> bodies = new HashMap<>();
        level.getEntities(ModEntities.TROOPER.get(), trooper -> trooper.battle == battle && trooper.isAlive() && trooper.troop != null)
                .forEach(trooper -> bodies.put(trooper.troop, trooper));
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "command");
        tag.putBoolean("open", open);
        tag.putString("order", battle.order.key());
        tag.putString("phase", battle.phase.name());
        tag.putInt("ticks", battle.ticks);
        tag.putString("dimension", battle.dimension);
        tag.putInt("x", battle.x);
        tag.putInt("y", battle.y);
        tag.putInt("z", battle.z);
        ListTag troops = new ListTag();
        Set<Long> squads = new HashSet<>();
        for (Battle.Troop troop : battle.troops) {
            CompoundTag row = new CompoundTag();
            Entity body = bodies.get(troop);
            row.putInt("entity", body == null ? -1 : body.getId());
            row.putString("name", troop.name);
            row.putLong("squad", troop.squad);
            row.putString("role", troop.role.name());
            row.putString("state", troop.state.name());
            row.putString("order", troop.order == null ? "" : troop.order.key());
            if (body instanceof net.minecraft.world.entity.LivingEntity living) {
                row.putInt("percent", percent(living));
            } else {
                row.putInt("percent", -1);
            }
            troops.add(row);
            if (troop.squad != 0) {
                squads.add(troop.squad);
            }
        }
        tag.put("troops", troops);
        ListTag foes = new ListTag();
        // 플레이어끼리의 싸움에서는 상대 병사와 상대 플레이어(우두머리)가 적이다
        List<LivingEntity> enemies = new ArrayList<>(level.getEntities(ModEntities.SOLDIER.get(), soldier -> soldier.battle == battle && soldier.isAlive()));
        if (battle.rival != null) {
            enemies.addAll(level.getEntities(ModEntities.TROOPER.get(), trooper -> trooper.battle == battle.rival && trooper.isAlive()));
            ServerPlayer rival = battle.lord == null ? null : Realm.online(player.server, battle.lord);
            if (rival != null && Battles.hostile(battle, player.getUUID(), rival)) {
                enemies.add(rival);
            }
        }
        enemies.stream().limit(MAX_FOES).forEach(body -> {
            CompoundTag row = new CompoundTag();
            row.putInt("entity", body.getId());
            row.putInt("percent", percent(body));
            row.putBoolean("boss", body instanceof Soldier soldier ? soldier.boss : body instanceof ServerPlayer);
            row.putBoolean("down", body instanceof Townsman townsman && townsman.down > 0);
            foes.add(row);
        });
        tag.put("foes", foes);
        ListTag names = new ListTag();
        for (Squad squad : WorldData.get(player.server).squads.getOrDefault(player.getUUID(), List.of())) {
            if (squads.contains(squad.id)) {
                CompoundTag row = new CompoundTag();
                row.putLong("id", squad.id);
                row.putString("name", squad.name);
                row.putInt("color", squad.color);
                names.add(row);
            }
        }
        tag.put("squads", names);
        ListTag engines = new ListTag();
        Sieges.writeEngines(player, battle, engines);
        tag.put("engines", engines);
        // 가진 재료: 통나무, 끈, 철괴
        tag.putIntArray("stock", Sieges.stock(player));
        Net.toPlayer(player, tag);
    }

    private static int percent(net.minecraft.world.entity.LivingEntity body) {
        float max = body.getMaxHealth();
        return max <= 0 ? 0 : (int) Math.max(0, Math.min(100, Math.round(body.getHealth() / max * 100)));
    }
}
