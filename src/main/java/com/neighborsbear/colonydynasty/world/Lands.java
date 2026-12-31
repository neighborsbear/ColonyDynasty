package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Heredity;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Names;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Random;
import java.util.UUID;

/** 이웃 나라의 장부. 마을을 찾아 규모를 정하고, 시간이 지난 만큼 숫자로 키운다. */
public final class Lands {
    /** 발견했을 때 플레이어가 이보다 오래 머문 마을은 손대지 않는다(틱). */
    private static final long LIVED_IN = 72_000;
    /** 이웃 마을의 반지름. */
    public static final int RADIUS = 96;

    private record Found(ServerLevel level, BoundingBox box, long lived, VillagePlan plan) {
    }

    private static final Queue<Found> FOUND = new ArrayDeque<>();
    /** 플레이어 정착지의 자리. 땅을 만드는 스레드에서도 읽으므로 통째로 바꾼다. */
    private static volatile List<BlockPos> havens = List.of();

    private Lands() {
    }

    // ---- 발견 ----

    /** 청크를 불러올 때 마을이 시작되는 곳인지 본다. 등록은 다음 틱에 한다. */
    public static void onChunk(ServerLevel level, ChunkAccess chunk) {
        if (!ModConfig.lands() || chunk.getAllStarts().isEmpty()) {
            return;
        }
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (Map.Entry<Structure, StructureStart> entry : chunk.getAllStarts().entrySet()) {
            if (entry.getValue().isValid() && registry.wrapAsHolder(entry.getKey()).is(StructureTags.VILLAGE)) {
                FOUND.add(new Found(level, entry.getValue().getBoundingBox(), chunk.getInhabitedTime(),
                        entry.getValue().getPieces().get(0) instanceof VillagePlan plan ? plan : null));
            }
        }
    }

    static void clear() {
        FOUND.clear();
        havens = List.of();
    }

    /** PlayerService.INTERVAL마다 부른다. */
    static void mark() {
        havens = IColonyManager.getInstance().getAllColonies().stream().map(IColony::getCenter).toList();
    }

    /** 시험용. 다음 틱을 기다리지 않는다. */
    public static void discoverNow() {
        discover();
    }

    /** 틱마다 부른다. */
    static void discover() {
        for (Found found = FOUND.poll(); found != null; found = FOUND.poll()) {
            BlockPos center = found.box.getCenter();
            WorldData data = WorldData.get(found.level.getServer());
            VillagePlan plan = found.plan;
            if (plan != null) {
                // 정착지가 된 이웃은 청크를 다시 읽어도 되살리지 않는다
                if (data.turned.contains(idOf(found.level, plan.seed, plan.x, plan.z))) {
                    continue;
                }
                if (at(data, found.level, new BlockPos(plan.x, plan.y, plan.z), 1) == null) {
                    Land land = register(found.level, plan.x, plan.z, plan.seed, plan.scale);
                    land.y = plan.y;
                    land.style = plan.style;
                    land.searched = plan.searched;
                    land.plots.addAll(plan.plots);
                    land.start = plan.start;
                    land.guild = plan.guild;
                    land.stable = plan.stable;
                    land.exchange = plan.exchange;
                    land.wharf = plan.wharf;
                    land.known = plan.start;
                    for (BoundingBox spot : plan.spots()) {
                        // 마을이 자라도 무역소와 부두 위에는 짓지 않는다
                        ChunkPos.rangeClosed(new ChunkPos(spot.minX() >> 4, spot.minZ() >> 4), new ChunkPos(spot.maxX() >> 4, spot.maxZ() >> 4))
                                .forEach(c -> land.claimed.add(c.toLong()));
                    }
                }
                continue;
            }
            if (at(data, found.level, center, 48) == null && found.lived < LIVED_IN) {
                if (data.turned.contains(idOf(found.level, seedAt(found.level, center.getX(), center.getZ()), center.getX(), center.getZ()))) {
                    continue;
                }
                Land land = register(found.level, center.getX(), center.getZ(), null);
                land.y = found.box.minY();
            }
        }
    }

    /** 이웃을 장부에 올린다. scale이 null이면 거리에 따라 정한다. */
    public static Land register(ServerLevel level, int x, int z, Scale scale) {
        return register(level, x, z, seedAt(level, x, z), scale);
    }

    /** 이 자리의 이웃이 가질 seed. */
    static long seedAt(ServerLevel level, int x, int z) {
        return level.getSeed() * 31 + BlockPos.asLong(x >> 4, level.dimension().location().toString().hashCode() & 0xFF, z >> 4);
    }

    /** seed와 자리로 정해지는 이웃의 id. 정착지가 된 이웃도 같은 id로 다시 읽힌다. */
    static UUID idOf(ServerLevel level, long seed, int x, int z) {
        return new UUID(seed, level.dimension().location().toString().hashCode() * 31L + x * 7L + z);
    }

    private static Land register(ServerLevel level, int x, int z, long seed, Scale scale) {
        MinecraftServer server = level.getServer();
        WorldData data = WorldData.get(server);
        String dimension = level.dimension().location().toString();
        UUID id = idOf(level, seed, x, z);
        if (scale == null) {
            scale = Scale.roll(safety(level, x, z), ModConfig.safeDistance(), new Random(seed ^ 0x5CA1E));
        }
        Land land = new Land(id, dimension, x, z, seed, scale);
        land.settle(Stories.day(server));
        for (int i = 1; i < 20 && data.lands.values().stream().anyMatch(other -> other.name.equals(land.name)); i++) {
            land.name = Names.place(seed + i);
        }
        data.lands.put(id, land);
        data.setDirty();
        return land;
    }

    /** 월드 스폰과 플레이어 정착지 가운데 가까운 쪽까지의 거리. */
    static double safety(ServerLevel level, int x, int z) {
        BlockPos spawn = level.getSharedSpawnPos();
        double near = Math.hypot(spawn.getX() - x, spawn.getZ() - z);
        for (BlockPos center : havens) {
            near = Math.min(near, Math.hypot(center.getX() - x, center.getZ() - z));
        }
        return near;
    }

    // ---- 조회 ----

    public static Land at(WorldData data, ServerLevel level, BlockPos pos, int radius) {
        String dimension = level.dimension().location().toString();
        return data.lands.values().stream().filter(land -> land.dimension.equals(dimension) && land.distance(pos.getX(), pos.getZ()) <= radius)
                .min(Comparator.comparingDouble(land -> land.distance(pos.getX(), pos.getZ()))).orElse(null);
    }

    /** 사람이 사는 이웃 마을이나 플레이어의 정착지 안인지. */
    public static boolean inhabited(ServerLevel level, BlockPos pos) {
        Land land = at(WorldData.get(level.getServer()), level, pos, RADIUS + 32);
        return land != null && !land.ruined || Citizens.at(level, pos) != null;
    }

    /** 다른 모드의 거래 블록을 쓰려 한다. 당신을 미워하는 마을이면 false. */
    public static boolean serves(ServerPlayer player, BlockPos pos) {
        Land land = at(WorldData.get(player.server), player.serverLevel(), pos, RADIUS + 32);
        return land == null || land.ruined || !land.relation(player.getUUID()).hostile();
    }

    /** 사람의 colony에 적힌 이름표로 이웃을 찾는다. 이웃이 아니면 null. */
    static Land byKey(WorldData data, String key) {
        return key != null && key.startsWith("land:") ? data.lands.get(UUID.fromString(key.substring(5))) : null;
    }

    public static ServerLevel level(MinecraftServer server, Land land) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.dimension().location().toString().equals(land.dimension)) {
                return level;
            }
        }
        return null;
    }

    /** 플레이어의 힘이 미치는 곳에서 이웃까지의 거리. 정착지가 없으면 플레이어가 있는 곳에서 잰다. */
    static double distance(ServerPlayer player, Land land) {
        return Nations.colonies(player.server, player.getUUID()).stream().filter(c -> c.getDimension().location().toString().equals(land.dimension))
                .mapToDouble(c -> land.distance(c.getCenter().getX(), c.getCenter().getZ())).min().orElse(land.distance(player.getX(), player.getZ()));
    }

    /** 이웃을 처음 알게 된다. */
    static void meetLand(ServerPlayer player, Land land) {
        if (!land.known) {
            land.known = true;
            WorldData.get(player.server).setDirty();
            Stories.tell(player.server, "found_land", land.name, PlayerService.nameOf(player));
        }
    }

    // ---- 사람 ----

    /** 이웃의 자리에 있는 사람을 가계도의 진짜 사람으로 만든다. 이미 만들었으면 그 사람이다. */
    public static Person meet(MinecraftServer server, Land land, int slot) {
        DynastyData data = DynastyData.get(server);
        UUID id = land.slot(slot);
        Person known = data.state.person(id);
        if (known != null) {
            return known;
        }
        Random random = new Random(id.getLeastSignificantBits() ^ id.getMostSignificantBits());
        // 큰 나라의 통치자일수록 뛰어난 혈통이다
        double mean = ModConfig.commonerMean() + (slot == 0 ? 8 + 5 * land.scale.ordinal() : random.nextInt(9));
        Person person = data.state.addWild(id, land.nameOf(slot), land.female(slot), false, Heredity.wild(random, mean));
        person.colony = land.key();
        person.age = (long) (Life.DAY * ModConfig.citizenDays() * 0.5 * random.nextDouble());
        // 이미 눈앞에 보이던 사람이면 그 모습을 그대로 쓴다
        CompoundTag look = Villages.LOOKS.get(id);
        if (look != null) {
            data.looks.putIfAbsent(id, look);
        }
        land.met.put(id, slot);
        data.setDirty();
        WorldData.get(server).setDirty();
        if (slot == 0 && land.owner != null) {
            crown(data, land, person);
        }
        return person;
    }

    public static Person ruler(MinecraftServer server, Land land) {
        return meet(server, land, 0);
    }

    /** 플레이어에게 들어온 땅의 통치자는 귀족 가문의 시조가 되고, 뒤를 잇는 사람은 그 가문의 다음 대가 된다. */
    static House crown(DynastyData data, Land land, Person ruler) {
        House house = data.state.houses().stream().filter(h -> h.colony.equals(land.key())).findFirst().orElse(null);
        if (house == null) {
            house = new House(UUID.randomUUID(), land.key(), ruler.id, land.family());
            house.noble = true;
            data.state.load(house);
        }
        if (ruler.house == null) {
            Person before = data.state.members(house).stream().max(Comparator.comparingInt(p -> p.houseGeneration)).orElse(null);
            ruler.house = house.id;
            ruler.houseGeneration = before == null ? 1 : before.houseGeneration + 1;
        }
        if (!ruler.id.equals(house.ruler)) {
            house.ruler = ruler.id;
            house.reigns++;
        }
        data.setDirty();
        return house;
    }

    /** 눈앞에 있는 이 사람을 가계도의 진짜 사람으로 만든다. */
    public static Person meet(MinecraftServer server, Land land, Townsman townsman) {
        return townsman.guise != null ? Wanderers.meet(server, townsman.guise) : meet(server, land, townsman.slot);
    }

    /** 자리를 비우게 한다. dead면 죽은 것으로 적는다. */
    static void vacate(MinecraftServer server, Land land, int slot, boolean dead) {
        DynastyData data = DynastyData.get(server);
        Person person = data.state.person(land.slot(slot));
        land.vacate(slot);
        if (person != null && !person.player) {
            if (dead) {
                data.state.die(person, ModConfig.rules());
            }
            data.setDirty();
        }
        Villages.forget(land, slot);
        WorldData.get(server).setDirty();
    }

    // ---- 시간 ----

    /** 하루에 한 번 부른다. 아는 이웃만 계산한다. */
    static void newDay(MinecraftServer server) {
        WorldData data = WorldData.get(server);
        long today = Stories.day(server);
        for (Land land : List.copyOf(data.lands.values())) {
            if (land.known) {
                grow(server, land, today);
            }
        }
        if (today % Land.STEP == 0 && ModConfig.landWars()) {
            conquest(server, data, new Random(server.overworld().getSeed() + today));
        }
        loyalty(data, today);
        data.setDirty();
    }

    /** 하루마다 다스리는 영지의 충성도가 주인의 세금에 따라 바뀐다. 지난 징집과 총동원 기록은 지운다. */
    private static void loyalty(WorldData data, long today) {
        for (Land land : data.lands.values()) {
            if (land.owner != null && !land.ruined) {
                land.loyalty = Math.max(0, Math.min(100, land.loyalty + data.policy(land.owner).tax().loyalty(today)));
            }
        }
        data.drafted.values().removeIf(draft -> draft.until() <= today);
        data.drafting.values().removeIf(until -> until <= today);
    }

    /** 이웃을 오늘까지 키우고, 만났던 사람들의 세월도 흐르게 한다. */
    static void grow(MinecraftServer server, Land land, long today) {
        long before = land.day;
        DynastyData data = DynastyData.get(server);
        Person old = data.state.person(land.slot(0));
        Scale was = land.scale;
        int rulers = land.grow(today);
        if (land.scale != was) {
            // 규모가 바뀌면 건물 찾기가 끝났던 마을도 새 건물을 찾게 되돌린다
            if (land.searched >= Villages.SITES) {
                land.searched = 0;
            }
            if (land.stable == null && land.stableSearched >= Villages.SITES) {
                land.stableSearched = 0;
            }
            if (land.exchange == null && land.exchangeSearched >= Villages.SITES) {
                land.exchangeSearched = 0;
            }
            if (land.wharf == null && land.wharfSearched >= Villages.SITES) {
                land.wharfSearched = 0;
            }
            Component scale = Component.translatable("scale.colonydynasty." + land.scale.key());
            Stories.tell(server, "land_grew", land.name, scale);
            for (UUID uuid : land.related()) {
                ServerPlayer player = server.getPlayerList().getPlayer(uuid);
                if (player != null) {
                    player.sendSystemMessage(Component.translatable("message.colonydynasty.land_grew", land.name, scale).withStyle(ChatFormatting.GOLD));
                }
            }
        }
        if (rulers > 0) {
            if (old != null) {
                land.met.remove(old.id);
                if (old.alive) {
                    data.state.die(old, ModConfig.rules());
                }
            }
            Villages.forget(land, 0);
            if (land.owner != null) {
                Stories.tell(server, "new_ruler", land.name, meet(server, land, 0).name);
            }
        }
        long passed = (land.day - before) * Life.DAY;
        if (passed > 0 && ModConfig.citizenDays() > 0) {
            for (Map.Entry<UUID, Integer> entry : List.copyOf(land.met.entrySet())) {
                Person person = data.state.person(entry.getKey());
                if (person == null || !land.key().equals(person.colony)) {
                    land.met.remove(entry.getKey());
                } else if (entry.getValue() > 0 && !person.player) {
                    person.age += passed;
                    if (Life.over(person, ModConfig.citizenDays(), ModConfig.lifeSpread())) {
                        vacate(server, land, entry.getValue(), true);
                    }
                }
            }
        }
        WorldData.get(server).setDirty();
    }

    /** 열흘에 한 번, 아는 이웃 가운데 하나가 가까운 약한 이웃을 삼킬 수 있다. */
    private static void conquest(MinecraftServer server, WorldData data, Random random) {
        List<Land> free = data.lands.values().stream().filter(l -> l.known && !l.ruined && !l.start && l.owner == null && l.liege == null).toList();
        if (free.size() < 2 || random.nextDouble() > 0.25) {
            return;
        }
        Land strong = free.get(random.nextInt(free.size()));
        free.stream().filter(l -> l != strong && l.dimension.equals(strong.dimension) && l.army * 1.5 < strong.army && l.distance(strong.x, strong.z) < 3000)
                .min(Comparator.comparingDouble(l -> l.distance(strong.x, strong.z))).ifPresent(weak -> {
                    weak.liege = strong.id;
                    weak.people *= 0.8;
                    weak.army *= 0.4;
                    strong.army *= 0.9;
                    strong.wealth += weak.wealth * 0.5;
                    weak.wealth *= 0.5;
                    Stories.tell(server, "land_conquered", weak.name, strong.name);
                    Component news = Component.translatable("story.colonydynasty.land_conquered", weak.name, strong.name).withStyle(ChatFormatting.GRAY);
                    server.getPlayerList().getPlayers().forEach(p -> p.sendSystemMessage(news));
                });
    }

    /** 다른 이웃들이 플레이어의 일을 듣고 마음을 바꾼다. 가까운 곳일수록 크게 바뀐다. */
    static void gossip(WorldData data, UUID player, Land about, int change, Relation.Memory memory) {
        for (Land land : data.lands.values()) {
            if (land != about && land.known && !land.ruined && land.dimension.equals(about.dimension) && !player.equals(land.owner)) {
                double near = Math.max(0.2, 1 - land.distance(about.x, about.z) / 8000);
                Relation relation = land.relation(player);
                relation.change((int) Math.round(change * near));
                if (memory != null) {
                    relation.remember(memory);
                }
            }
        }
        data.setDirty();
    }
}
