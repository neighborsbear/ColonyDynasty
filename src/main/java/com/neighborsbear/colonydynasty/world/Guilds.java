package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.compat.Maps;
import com.neighborsbear.colonydynasty.compat.Photos;
import com.neighborsbear.colonydynasty.core.Adventurer;
import com.neighborsbear.colonydynasty.core.Adventurer.Renown;
import com.neighborsbear.colonydynasty.core.Adventurer.Sight;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.Residence;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

/**
 * 모험가 길드. 작은 마을에서는 선술집 안의 접수대이고, 큰 도시와 시작 왕국에는 따로 지은 건물이 있다.
 * 플레이어가 지은 정착지의 선술집도 길드로 쓴다.
 */
public final class Guilds {
    /** 접수원과 이만큼 가까우면 길드에 있는 것으로 본다. */
    private static final double DESK = 12;
    /** 게시판에 다른 마을의 부탁이 붙는 거리와 수. 명성이 오를 때마다 늘어난다. */
    private static final int REACH = 1500;
    private static final int REACH_MORE = 1000;
    private static final int POSTS = 3;

    /** 플레이어가 있는 길드. 이웃 마을이면 land, 플레이어의 정착지면 colony가 있다. */
    record Place(Land land, IColony colony) {
        String name() {
            return land != null ? land.name : colony.getName();
        }
    }

    private Guilds() {
    }

    // ---- 신분 ----

    static Adventurer of(MinecraftServer server, UUID player) {
        return WorldData.get(server).adventurers.computeIfAbsent(player, id -> new Adventurer());
    }

    static Adventurer of(ServerPlayer player) {
        return of(player.server, player.getUUID());
    }

    /** 어느 마을이나 정착지에 속해 있는지. 그동안은 길드에 올린 이름이 쉰다. */
    static boolean settled(ServerPlayer player) {
        UUID id = player.getUUID();
        Person me = DynastyData.get(player.server).played(id);
        return Residents.home(player) != null || me != null && me.colony != null
                || !Nations.colonies(player.server, id).isEmpty() || WorldData.get(player.server).lands.values().stream().anyMatch(l -> id.equals(l.owner));
    }

    /** 지금 모험가인지. 어디에 살든 이름을 올리고 활동한다. */
    public static boolean member(ServerPlayer player) {
        return of(player).since >= 0;
    }

    static Renown renown(ServerPlayer player) {
        return of(player).renown();
    }

    /** 이웃 사람이 알아볼 만큼 이름난 모험가인지. */
    static boolean famous(ServerPlayer player) {
        return member(player) && renown(player).compareTo(Renown.TRUSTED) >= 0;
    }

    /** 접속했다. 설정이 켜져 있으면 처음 온 사람은 모험가로 시작한다. */
    public static void onLogin(ServerPlayer player) {
        WorldData data = WorldData.get(player.server);
        if (!data.adventurers.containsKey(player.getUUID()) && ModConfig.startAdventurer() && !settled(player)) {
            of(player).since = Stories.day(player.server);
            data.setDirty();
            player.sendSystemMessage(Component.translatable("message.colonydynasty.start_adventurer").withStyle(ChatFormatting.GOLD));
        }
    }

    // ---- 밖에서 하는 일 ----

    /** INTERVAL마다 부른다. 처음 가 본 땅과 마을을 적어 둔다. */
    static void tick(MinecraftServer server) {
        WorldData data = WorldData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator() || !player.isAlive()) {
                continue;
            }
            visit(player, data);
        }
    }

    /** 지금 서 있는 곳을 가 본 곳으로 적는다. */
    public static void visit(ServerPlayer player, WorldData data) {
        Adventurer me = of(player);
        boolean fresh = player.level().getBiome(player.blockPosition()).unwrapKey().map(key -> me.see(Sight.BIOME, key.location().toString())).orElse(false);
        Land land = Lands.at(data, player.serverLevel(), player.blockPosition(), Lands.RADIUS);
        if (land != null && !land.ruined && me.see(Sight.LAND, land.id.toString())) {
            fresh = true;
            Relation relation = land.relation(player.getUUID());
            if (member(player) && !relation.hostile()) {
                // 이름난 모험가는 처음 가는 마을에서도 조금 더 반긴다
                relation.change(3 * me.renown().ordinal());
            }
        }
        if (fresh) {
            data.setDirty();
        }
    }

    /** 이 마을의 부탁을 하나 들어주었다. */
    static void deed(ServerPlayer player, Land land, Residence.Place before) {
        of(player).deeds++;
        land.relation(player.getUUID()).helped++;
        invite(player, land, before);
    }

    private static void invite(ServerPlayer player, Land land, Residence.Place before) {
        Residence.Place now = called(player, land);
        if (now != null && now != before) {
            player.sendSystemMessage(Component.translatable("message.colonydynasty.called", land.name, Component.translatable("place.colonydynasty." + now.key())).withStyle(ChatFormatting.GOLD));
        }
    }

    /** 이 마을의 통치자가 모험가를 불러 주는 자리. 없으면 null. */
    static Residence.Place called(ServerPlayer player, Land land) {
        if (player.getUUID().equals(land.owner)) {
            return null;
        }
        Residence home = Residents.home(player);
        if (home != null && home.land.equals(land.id)) {
            return null; // 이미 그 마을에 산다
        }
        Relation relation = land.relation(player.getUUID());
        if (land.ruined || relation.hostile() || !member(player)) {
            return null;
        }
        Renown renown = renown(player);
        return renown.compareTo(Renown.FAMED) >= 0 && relation.helped >= 8 && relation.opinion >= 60 ? Residence.Place.OFFICER
                : renown.compareTo(Renown.TRUSTED) >= 0 && relation.helped >= 3 && relation.opinion >= 30 ? Residence.Place.RESIDENT : null;
    }

    // ---- 길드에서 하는 일 ----

    /** 지금 있는 길드. 길드가 아니거나 받아 주지 않는 마을이면 null. */
    static Place at(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = player.blockPosition();
        Land land = Lands.at(WorldData.get(player.server), level, pos, Lands.RADIUS + 32);
        if (land != null) {
            boolean here = Villages.folk(land).stream().anyMatch(t -> t.job == Folk.CLERK && t.distanceTo(player) <= DESK)
                    || house(land) != null && house(land).overlaps(pos.getX(), pos.getZ(), 1, 1, 0) && Math.abs(pos.getY() - house(land).y) < 16;
            return here && !land.ruined && !land.relation(player.getUUID()).hostile() && !Secrets.shut(player, land) ? new Place(land, null) : null;
        }
        IColony colony = Citizens.at(level, pos);
        if (colony != null) {
            for (Object each : colony.getServerBuildingManager().getBuildings().values()) {
                IBuilding building = (IBuilding) each;
                if (building.getSchematicName().equals("tavern") && building.getBuildingLevel() > 0 && building.isInBuilding(pos)) {
                    return new Place(null, colony);
                }
            }
        }
        return null;
    }

    /** 길드로 쓰는 건물. 아직 없으면 null. */
    static Land.Plot house(Land land) {
        return land.guild != null && land.guild.level > 0 ? land.guild
                : land.plots.stream().filter(p -> p.kind.equals("tavern") && p.level > 0).findFirst().orElse(null);
    }

    static List<Act> acts(ServerPlayer player) {
        List<Act> acts = new ArrayList<>();
        Adventurer me = of(player);
        if (me.since < 0) {
            acts.add(Act.of("enlist", null));
        } else {
            acts.add(Act.of("report", Act.need(me.deeds > 0 || !me.untold.isEmpty() || !photos(player, me).isEmpty() || !maps(player, me).isEmpty(), "no_news")));
        }
        acts.add(Act.of("lodge", null));
        acts.add(Act.of("locker", null));
        if (me.since >= 0) {
            acts.add(Act.grave("resign", null));
        }
        return acts;
    }

    /** 다른 화면을 열었으면 null을 돌려준다. */
    static Result act(ServerPlayer player, String act) {
        Adventurer me = of(player);
        WorldData.get(player.server).setDirty();
        switch (act) {
            case "enlist" -> {
                me.since = Stories.day(player.server);
                return Result.ok("enlisted");
            }
            case "resign" -> {
                me.since = -1;
                return Result.ok("resigned");
            }
            case "report" -> {
                Set<String> shown = photos(player, me);
                shown.addAll(maps(player, me));
                shown.stream().filter(me.seen::add).forEach(me.untold::add);
                Renown before = me.renown();
                Map<Land, Residence.Place> called = new HashMap<>();
                WorldData.get(player.server).lands.values().stream().filter(l -> l.relations.containsKey(player.getUUID())).forEach(l -> called.put(l, called(player, l)));
                int gained = me.tell();
                DynastyData dynasty = DynastyData.get(player.server);
                SocialService.personOf(dynasty, player).impress(Math.min(8, gained / 6.0));
                dynasty.setDirty();
                called.forEach((land, place) -> invite(player, land, place));
                return me.renown() == before ? Result.ok("reported", gained) : Result.ok("renown", gained, Component.translatable("renown.colonydynasty." + me.renown().key()));
            }
            case "lodge" -> {
                player.setRespawnPosition(player.level().dimension(), player.blockPosition(), player.getYRot(), true, false);
                return Result.ok("lodged");
            }
            case "locker" -> {
                player.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, player.getEnderChestInventory()), Component.translatable("container.enderchest")));
                return null;
            }
            default -> {
                return Result.fail("not_now");
            }
        }
    }

    /** 가지고 있는 사진 가운데 자기가 찍었고 아직 보여 주지 않은 것. 사진은 돌려받는다. */
    private static Set<String> photos(ServerPlayer player, Adventurer me) {
        Set<String> found = new HashSet<>();
        if (Photos.loaded()) {
            for (ItemStack stack : player.getInventory().items) {
                Photos.Photo photo = Photos.read(stack);
                if (photo != null && photo.photographer().equals(player.getUUID())) {
                    photo.creatures().forEach(name -> found.add(Sight.CREATURE.key() + "/" + name));
                    photo.places().forEach(name -> found.add(Sight.PLACE.key() + "/" + name));
                }
            }
            found.removeAll(me.seen);
        }
        return found;
    }

    /** 가지고 있는 지도에 자기가 그린, 아직 보여 주지 않은 곳. 지도도 돌려받는다. */
    private static Set<String> maps(ServerPlayer player, Adventurer me) {
        Set<String> found = new HashSet<>();
        Maps.drawn(player).forEach(place -> found.add(Sight.MAP.key() + "/" + place));
        found.removeAll(me.seen);
        return found;
    }

    /** 길드에 들려줄 이야기를 적은 글. */
    static List<Component> lines(ServerPlayer player) {
        List<Component> lines = new ArrayList<>();
        Adventurer me = of(player);
        if (me.since < 0) {
            lines.add(text("guild_open"));
            lines.add(text("guild_how"));
            return lines;
        }
        lines.add(text("adventurer", Component.translatable("renown.colonydynasty." + me.renown().key())));
        lines.add(text("fame", me.fame).copy().withStyle(ChatFormatting.GRAY));
        int photos = photos(player, me).size();
        if (me.deeds > 0) {
            lines.add(text("news_deeds", me.deeds));
        }
        if (me.untold(Sight.LAND) > 0) {
            lines.add(text("news_lands", me.untold(Sight.LAND)));
        }
        if (me.untold(Sight.BIOME) > 0) {
            lines.add(text("news_biomes", me.untold(Sight.BIOME)));
        }
        if (photos > 0) {
            lines.add(text("news_photos", photos));
        }
        int maps = maps(player, me).size();
        if (maps > 0) {
            lines.add(text("news_maps", maps));
        }
        return lines;
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("text.colonydynasty." + key, args);
    }

    /** 게시판에 부탁이 붙은 마을. 이 마을이 맨 앞이고, 맡아 둔 것은 멀어도 보인다. */
    static List<Land> board(ServerPlayer player, Place place) {
        int renown = renown(player).ordinal();
        List<Land> posts = new ArrayList<>();
        if (place.land != null && !Wants.of(player, place.land).isEmpty()) {
            posts.add(place.land);
        }
        String dimension = player.level().dimension().location().toString();
        List<Land> others = WorldData.get(player.server).lands.values().stream().filter(l -> l != place.land && l.known && l.dimension.equals(dimension) && !Wants.of(player, l).isEmpty())
                .sorted(Comparator.comparingDouble(l -> l.distance(player.getX(), player.getZ()))).toList();
        int more = POSTS + renown;
        for (Land land : others) {
            if (land.relation(player.getUUID()).favors.stream().anyMatch(Relation.Favor::taken)) {
                posts.add(land);
            } else if (more > 0 && reaches(player, land)) {
                posts.add(land);
                more--;
            }
        }
        return posts;
    }

    /** 새 부탁이 게시판에 붙을 만큼 가까운 마을인지. */
    static boolean reaches(ServerPlayer player, Land land) {
        return land.distance(player.getX(), player.getZ()) <= REACH + REACH_MORE * renown(player).ordinal();
    }

    // ---- 건물 안의 자리 ----

    /** 길드 건물이 따로 서는 마을인지. */
    static boolean grand(Land land) {
        return land.start || land.scale.compareTo(Scale.CITY) >= 0;
    }

    /** 접수원이 설 자리. 길드로 쓸 건물이 없으면 마을 가운데의 바깥이다. 아직 불러오지 않았으면 null. */
    static BlockPos desk(ServerLevel level, Land land) {
        Land.Plot house = house(land);
        if (house == null) {
            return Villages.spot(level, land, 14, new java.util.Random());
        }
        if (!Villages.loaded(level, house.x, house.z, house.width, house.depth)) {
            return null;
        }
        if (house == land.guild && !house.touched) {
            return GuildHouse.desk(house);
        }
        List<BlockPos> room = room(level, house);
        return room.isEmpty() ? Villages.spot(level, land, 14, new java.util.Random()) : room.get(0);
    }

    /** 길드에 머무는 사람이 있을 자리. 없으면 null. */
    static BlockPos seat(ServerLevel level, Land land, java.util.Random random) {
        Land.Plot house = house(land);
        if (house == null) {
            return Villages.spot(level, land, 20, random);
        }
        if (!Villages.loaded(level, house.x, house.z, house.width, house.depth)) {
            return null;
        }
        List<BlockPos> room = room(level, house);
        // 접수원 바로 옆은 비워 둔다
        return room.isEmpty() ? Villages.spot(level, land, 20, random) : room.get(room.size() < 6 ? room.size() - 1 : 4 + random.nextInt(room.size() - 4));
    }

    /** 부활 자리로 삼을 길드 안의 자리. 없으면 null. */
    static BlockPos bed(ServerLevel level, Land land) {
        Land.Plot house = house(land);
        if (house == null || !Villages.loaded(level, house.x, house.z, house.width, house.depth)) {
            return null;
        }
        List<BlockPos> room = room(level, house);
        return room.isEmpty() ? null : room.get(room.size() / 2);
    }

    /** 1층에서 가장 넓은 방의 빈칸. 방의 가운데에서 가까운 것부터다. */
    private static List<BlockPos> room(ServerLevel level, Land.Plot house) {
        List<BlockPos> best = List.of();
        for (int up = 1; up <= 3; up++) {
            Set<BlockPos> free = new HashSet<>();
            for (int x = house.x; x < house.x + house.width; x++) {
                for (int z = house.z; z < house.z + house.depth; z++) {
                    BlockPos pos = new BlockPos(x, house.y + up, z);
                    if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) > pos.getY() + 2 && clear(level, pos) && clear(level, pos.above())
                            && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                        free.add(pos);
                    }
                }
            }
            while (!free.isEmpty()) {
                List<BlockPos> part = new ArrayList<>();
                Queue<BlockPos> next = new ArrayDeque<>();
                BlockPos first = free.iterator().next();
                free.remove(first);
                next.add(first);
                while (!next.isEmpty()) {
                    BlockPos pos = next.poll();
                    part.add(pos);
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        if (free.remove(pos.relative(side))) {
                            next.add(pos.relative(side));
                        }
                    }
                }
                if (part.size() > best.size()) {
                    best = part;
                }
            }
        }
        double x = best.stream().mapToInt(BlockPos::getX).average().orElse(0);
        double z = best.stream().mapToInt(BlockPos::getZ).average().orElse(0);
        return best.stream().sorted(Comparator.comparingDouble((BlockPos p) -> Math.hypot(p.getX() - x, p.getZ() - z)).thenComparing(p -> p)).toList();
    }

    private static boolean clear(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
    }
}
