package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Heredity;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Names;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Wanderer;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** 길드에서 길드로 떠도는 NPC 모험가. 며칠 머물다 떠나고, 다른 마을에서 같은 사람을 다시 만난다. */
public final class Wanderers {
    private static final int MOST = 12;
    /** 한 틱에 걷는 칸 수. 길에서 보이는 걸음과 같다. */
    static final double PACE = 0.1;
    /** 다음에 갈 만한 가까운 마을의 수. */
    private static final int NEAR = 5;
    /** 플레이어와 사람마다 마지막으로 소문을 들은 날. */
    private static final Map<String, Long> HEARD = new HashMap<>();

    private Wanderers() {
    }

    private static long seed(MinecraftServer server) {
        return server.overworld().getSeed();
    }

    /** PlayerService.INTERVAL마다 부른다. */
    public static void tick(MinecraftServer server) {
        WorldData data = WorldData.get(server);
        String dimension = server.overworld().dimension().location().toString();
        List<Land> lands = data.lands.values().stream().filter(l -> !l.ruined && l.dimension.equals(dimension)).toList();
        if (lands.isEmpty()) {
            return;
        }
        long now = server.overworld().getGameTime();
        while (data.wanderers.size() < Math.min(MOST, lands.size() + 1)) {
            Wanderer fresh = new Wanderer(data.wanderers.size());
            Random random = random(server, fresh, now);
            Land land = lands.get(random.nextInt(lands.size()));
            fresh.to = land.id;
            fresh.arrive = now;
            fresh.leave = now + stay(random);
            data.wanderers.add(fresh);
            data.setDirty();
        }
        for (Wanderer wanderer : data.wanderers) {
            Land here = data.lands.get(wanderer.to);
            if (here != null && !here.ruined && now < wanderer.leave) {
                continue;
            }
            Random random = random(server, wanderer, now);
            Land next = pick(data, lands, here, random, now);
            if (next == null) {
                // 갈 곳이 없으면 하루 더 머문다
                wanderer.leave = now + Life.DAY;
            } else {
                wanderer.from = here == null ? null : here.id;
                wanderer.to = next.id;
                wanderer.depart = now;
                wanderer.arrive = now + (here == null ? 0 : (long) (here.distance(next.x, next.z) / PACE));
                wanderer.leave = wanderer.arrive + stay(random);
            }
            data.setDirty();
        }
    }

    private static Random random(MinecraftServer server, Wanderer wanderer, long now) {
        return new Random((seed(server) + wanderer.index * 7919L + now) * 0x9E3779B97F4A7C15L);
    }

    private static long stay(Random random) {
        return (long) ((2 + 3 * random.nextDouble()) * Life.DAY);
    }

    /** 가까운 마을 가운데 하나. 큰 마을일수록 자주 간다. */
    private static Land pick(WorldData data, List<Land> lands, Land here, Random random, long now) {
        List<Land> open = lands.stream().filter(l -> l != here && data.wanderers.stream().filter(w -> l.id.equals(w.to)).count() <= l.scale.ordinal())
                .sorted(Comparator.comparingDouble(l -> here == null ? 0 : l.distance(here.x, here.z))).limit(NEAR).toList();
        int roll = open.isEmpty() ? 0 : random.nextInt(open.stream().mapToInt(l -> 1 + l.scale.ordinal()).sum());
        for (Land land : open) {
            roll -= 1 + land.scale.ordinal();
            if (roll < 0) {
                return land;
            }
        }
        return null;
    }

    /** 지금 이 마을에 머무는 사람들. */
    static List<UUID> guests(MinecraftServer server, Land land) {
        long now = server.overworld().getGameTime();
        return WorldData.get(server).wanderers.stream().filter(w -> w.stays(land.id, now)).map(w -> w.id(seed(server))).toList();
    }

    static UUID id(MinecraftServer server, Wanderer wanderer) {
        return wanderer.id(seed(server));
    }

    static boolean female(UUID id) {
        return (id.hashCode() & 1) == 0;
    }

    static String nameOf(MinecraftServer server, UUID id) {
        Person known = DynastyData.get(server).state.person(id);
        return known == null ? Names.person(id.hashCode(), female(id), Names.family(id.hashCode())) : known.name;
    }

    static Component title(MinecraftServer server, UUID id) {
        return Component.translatable("folk.colonydynasty.named", Component.translatable("folk.colonydynasty." + Folk.ADVENTURER.key()), nameOf(server, id));
    }

    /** 떠도는 사람을 가계도의 진짜 사람으로 만든다. 이미 만들었으면 그 사람이다. */
    public static Person meet(MinecraftServer server, UUID id) {
        DynastyData data = DynastyData.get(server);
        Person known = data.state.person(id);
        if (known != null) {
            return known;
        }
        Random random = new Random(id.getLeastSignificantBits() * 31 ^ id.getMostSignificantBits());
        Person person = data.state.addWild(id, nameOf(server, id), female(id), false, Heredity.wild(random, ModConfig.commonerMean() + 4 + random.nextInt(9)));
        person.age = (long) (Life.DAY * ModConfig.citizenDays() * 0.4 * random.nextDouble());
        CompoundTag look = Villages.LOOKS.get(id);
        if (look != null) {
            data.looks.putIfAbsent(id, look);
        }
        data.setDirty();
        return person;
    }

    /** 이 사람이 떠도는 일을 그만두었다. 그 자리에는 새 사람이 나선다. */
    static void settle(MinecraftServer server, UUID id) {
        WorldData data = WorldData.get(server);
        data.wanderers.stream().filter(w -> id(server, w).equals(id)).forEach(w -> {
            w.turn++;
            w.person = null;
        });
        data.setDirty();
    }

    static void die(MinecraftServer server, UUID id) {
        DynastyData data = DynastyData.get(server);
        Person person = data.state.person(id);
        if (person != null) {
            data.state.die(person, ModConfig.rules());
            data.setDirty();
        }
        settle(server, id);
    }

    static void clear() {
        HEARD.clear();
    }

    /** 오늘 이 사람에게서 이미 소문을 들었는지. */
    static boolean heard(ServerPlayer player, UUID id) {
        return Long.valueOf(Stories.day(player.server)).equals(HEARD.get(player.getUUID() + "/" + id));
    }

    static void hear(ServerPlayer player, UUID id) {
        HEARD.put(player.getUUID() + "/" + id, Stories.day(player.server));
    }

    /** 하루에 한 번 부른다. 만난 적이 있는 사람은 나이를 먹는다. */
    static void newDay(MinecraftServer server) {
        DynastyData data = DynastyData.get(server);
        if (ModConfig.citizenDays() <= 0) {
            return;
        }
        for (Wanderer wanderer : WorldData.get(server).wanderers) {
            Person person = data.state.person(id(server, wanderer));
            if (person != null) {
                person.age += Life.DAY;
                if (Life.over(person, ModConfig.citizenDays(), ModConfig.lifeSpread())) {
                    data.state.die(person, ModConfig.rules());
                    settle(server, person.id);
                }
                data.setDirty();
            }
        }
    }
}
