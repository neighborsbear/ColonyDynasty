package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.entity.citizen.Skill;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Heredity;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Names;
import com.neighborsbear.colonydynasty.core.Office;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.Route;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.core.Voyage;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModItems;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import com.mojang.datafixers.util.Pair;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/** 멀리 나가는 일: 교역로의 상단, 원정대와 대항해, 이웃에 맡긴 아이. 돌아올 때까지는 숫자로만 있다. */
public final class Trade {
    private static final Random RANDOM = new Random();
    /** 아이를 맡겨 두는 날수. */
    private static final int FOSTER_DAYS = 8;

    private Trade() {
    }

    // ---- 교역로 ----

    /** 상단이 떠나는 곳. land는 정착지에서 떠나면 null이다. */
    /** 같은 돈을 쓰는 곳만 이은 교역로는 돈을 바꿀 일이 없어 더 번다. */
    private static final double SHARED = 1.15;

    record Home(ServerLevel level, double x, double z, String name, IColony colony, Land land) {
    }

    /** 떠나는 곳이 없어졌거나 빼앗겼으면 null. */
    static Home home(MinecraftServer server, Route route) {
        if (route.home.startsWith(Route.LAND)) {
            Land land = WorldData.get(server).lands.get(UUID.fromString(route.home.substring(Route.LAND.length())));
            ServerLevel level = land == null || land.ruined || land.tributary || !route.player.equals(land.owner) ? null : Lands.level(server, land);
            return level == null ? null : new Home(level, land.x, land.z, land.name, null, land);
        }
        IColony colony = Citizens.byKey(route.home);
        ServerLevel level = colony == null ? null : DynastyService.level(colony);
        return level == null ? null : new Home(level, colony.getCenter().getX(), colony.getCenter().getZ(), colony.getName(), colony, null);
    }

    /** 떠나는 곳과 들르는 곳이 모두 같은 돈을 쓰는지. */
    static boolean shared(MinecraftServer server, Home home, List<Land> lands) {
        if (home == null || lands.isEmpty()) {
            return false;
        }
        Money.Currency coin = home.land == null ? Money.coin(server, home.colony) : Money.at(server, home.land).money();
        return lands.stream().allMatch(land -> Money.at(server, land).money().equals(coin));
    }

    static Route through(WorldData data, UUID player, Land land) {
        return data.routes.stream().filter(r -> r.player.equals(player) && r.stops.contains(land.id)).findFirst().orElse(null);
    }

    static Route last(WorldData data, UUID player) {
        List<Route> mine = data.routes.stream().filter(r -> r.player.equals(player)).toList();
        return mine.isEmpty() ? null : mine.get(mine.size() - 1);
    }

    /** 새 길을 열거나 마지막 길을 이 이웃까지 늘인다. */
    static Result open(ServerPlayer player, Land land, boolean extend) {
        WorldData data = WorldData.get(player.server);
        Route route = extend ? last(data, player.getUUID()) : null;
        if (route == null) {
            IColony colony = Residents.colony(player);
            Land seat = Nations.seat(data, player.getUUID());
            // 남의 정착지에 사는 왕은 자기 땅에서 상단을 보낸다
            boolean own = colony != null && (seat == null || Realm.isKing(player, colony));
            route = new Route(UUID.randomUUID(), player.getUUID(), own ? Citizens.key(colony) : Route.LAND + seat.id, new ArrayList<>());
            data.routes.add(route);
        }
        boolean famous = route.famous();
        route.stops.add(land.id);
        Treaties.sign(player.server, Treaties.Kind.TRADE, Signets.groupOf(player.server, player), Signets.groupOf(land));
        route.due = Math.max(route.due, Stories.day(player.server) + Route.days(length(player.server, route)));
        land.relation(player.getUUID()).change(5);
        data.setDirty();
        if (route.stops.size() == 1) {
            Stories.tell(player.server, "route", land.name, PlayerService.nameOf(player));
        } else if (!famous && route.famous()) {
            Stories.tell(player.server, "silk_road", land.name, PlayerService.nameOf(player), route.stops.size());
            return Result.ok("silk_road");
        }
        return Result.ok("route", land.name, Route.days(length(player.server, route)));
    }

    /** 떠나는 곳에서 마지막 이웃까지의 칸 수. */
    public static double length(MinecraftServer server, Route route) {
        WorldData data = WorldData.get(server);
        Home home = home(server, route);
        double length = 0;
        double x = home == null ? 0 : home.x;
        double z = home == null ? 0 : home.z;
        for (UUID id : route.stops) {
            Land land = data.lands.get(id);
            if (land != null) {
                length += home == null && length == 0 ? 500 : land.distance(x, z);
                x = land.x;
                z = land.z;
            }
        }
        return length;
    }

    public static int profit(MinecraftServer server, Route route) {
        WorldData data = WorldData.get(server);
        List<Land> lands = route.stops.stream().map(data.lands::get).filter(l -> l != null).toList();
        int matches = 0;
        for (int i = 0; i < lands.size(); i++) {
            for (int j = 0; j < i; j++) {
                matches += Goods.matches(server, lands.get(j), lands.get(i)) ? 1 : 0;
            }
        }
        Home home = home(server, route);
        int gold = Route.profit(length(server, route), lands.size(), matches, home == null || home.colony == null ? 0 : Offices.skill(DynastyData.get(server), home.colony, Office.STEWARD));
        return shared(server, home, lands) ? (int) Math.ceil(gold * SHARED) : gold;
    }

    /** 상단이 돌아왔다. 주인이 접속해 있을 때만 닿는다. */
    private static void caravan(ServerPlayer player, WorldData data, Route route) {
        long today = Stories.day(player.server);
        // 사이가 나빠졌거나 무너진 곳에서 길이 끊긴다
        route.stops.removeIf(id -> {
            Land land = data.lands.get(id);
            boolean closed = land == null || land.ruined || !player.getUUID().equals(land.owner) && (land.owner != null || land.relation(player.getUUID()).opinion < 0);
            if (closed && land != null) {
                player.sendSystemMessage(Component.translatable("message.colonydynasty.route_cut", land.name).withStyle(ChatFormatting.RED));
            }
            return closed;
        });
        if (route.stops.isEmpty() || home(player.server, route) == null) {
            data.routes.remove(route);
            return;
        }
        int gold = profit(player.server, route);
        route.trips++;
        route.due = today + Route.days(length(player.server, route));
        Wars.gold(player, gold);
        Land last = data.lands.get(route.stops.get(route.stops.size() - 1));
        List<Goods.Specialty> made = Goods.made(player.server, last);
        ItemStack good = made.isEmpty() ? new ItemStack(Money.at(player.server, last).money().kinds().get(0).item()) : made.get(0).worth(1 + route.stops.size());
        Component name = good.getHoverName();
        int amount = good.getCount();
        player.getInventory().placeItemBackInInventory(good);
        for (UUID id : route.stops) {
            Land land = data.lands.get(id);
            land.wealth += gold * 0.5;
            land.growth = Math.min(100, land.growth + 1.3);
            if (land.relation(player.getUUID()).opinion < 60) {
                land.relation(player.getUUID()).change(1);
            }
        }
        player.sendSystemMessage(Component.translatable("message.colonydynasty.caravan", last.name, Money.gold(gold), name, amount).withStyle(ChatFormatting.GOLD));
    }

    // ---- 원정과 항해 ----

    /** 이 사람이 지금 꾸리는 팀에 있는지. */
    static boolean inTeam(ServerPlayer player, Person person) {
        return TEAMS.getOrDefault(player.getUUID(), Set.of()).contains(person.id);
    }

    /** 팀 줄의 번호표. 원정 탭에서 여럿을 한꺼번에 보낸다. */
    public static final String TEAM = "team";
    /** 플레이어마다 꾸리고 있는 팀의 시민 id. 보내고 나면 비운다. */
    static final Map<UUID, Set<UUID>> TEAMS = new HashMap<>();

    /** 세계를 비울 때 꾸리던 팀도 비운다. */
    public static void clear() {
        TEAMS.clear();
    }

    /** 팀에 넣을 수 있는 사람: 정착지에 있고 어른이고 여행 중이 아니고 NPC 왕이 아니다. */
    private static boolean eligible(DynastyData dynasty, IColony colony, ICitizenData citizen) {
        if (citizen.isChild() || colony.getTravellingManager().isTravelling(citizen.getId())) {
            return false;
        }
        House throne = dynasty.state.houseOf(Citizens.key(colony));
        Person person = Citizens.person(dynasty, citizen);
        return throne == null || !person.id.equals(throne.ruler) || person.player;
    }

    /** 지금 꾸리는 팀에서 떠날 수 있는 사람들. */
    static List<ICitizenData> team(ServerPlayer player, IColony colony) {
        DynastyData dynasty = DynastyData.get(player.server);
        return TEAMS.getOrDefault(player.getUUID(), Set.of()).stream().map(id -> Citizens.find(colony, id))
                .filter(c -> c != null && eligible(dynasty, colony, c)).toList();
    }

    /** 원정에서 사람의 능력: 지혜와 힘(바다는 솜씨)의 평균. */
    private static double skill(Person person, Voyage.Kind kind) {
        return (person.effective(Aptitude.WIT) + person.effective(kind == Voyage.Kind.SAIL ? Aptitude.FINESSE : Aptitude.MIGHT)) / 2.0;
    }

    /** 팀의 이름: 한 명이면 그 이름, 여럿이면 첫 사람 외 몇 명. */
    static Component party(List<String> names) {
        if (names.isEmpty()) {
            return Component.empty();
        }
        return names.size() == 1 ? Component.literal(names.get(0)) : Component.translatable("text.colonydynasty.party", names.get(0), names.size() - 1);
    }

    /** 팀의 평균 능력. 팀이 비었으면 보통 사람의 50이다. */
    private static double teamSkill(ServerPlayer player, IColony colony, Voyage.Kind kind) {
        DynastyData dynasty = DynastyData.get(player.server);
        return team(player, colony).stream().mapToDouble(c -> skill(Citizens.person(dynasty, c), kind)).average().orElse(50);
    }

    /** 원정 한 번의 값들: 비용, 날수, 구간의 성공 확률, 한 사람이라도 다칠 확률, 잃을 확률. */
    private static List<Act> voyageActs(ServerPlayer player, IColony colony, Component why, List<Act> acts) {
        int people = team(player, colony).size();
        for (Voyage.Kind kind : List.of(Voyage.Kind.TREK, Voyage.Kind.SAIL)) {
            double skill = teamSkill(player, colony, kind);
            for (int reach = 1; reach <= Voyage.REACHES; reach++) {
                int gold = Voyage.gold(kind, reach, Math.max(1, people));
                int n = Math.max(1, people);
                Component none = people == 0 ? Act.why("no_team") : null;
                acts.add(Act.of(kind.key() + "_" + reach, why != null ? why : none != null ? none : CourtService.gold(player) < gold ? Act.why("gold", Money.gold(gold)) : null,
                        Money.gold(gold), Voyage.days(reach), Texts.percent(Voyage.success(skill, n)),
                        Texts.percent(Voyage.any(Voyage.hurt(reach, skill, n), n)), Texts.percent(Voyage.any(Voyage.lost(reach, skill, n), n))));
            }
        }
        return acts;
    }

    /** 원정 탭의 떠날 수 있는 날 제한. 설정이 0이면 제한이 없다. */
    private static Component limit(WorldData data, IColony colony) {
        int limit = ModConfig.voyages();
        long out = data.voyages.stream().filter(v -> v.colony().equals(Citizens.key(colony))).count();
        return limit > 0 && out >= limit ? Act.why("voyages", limit) : null;
    }

    /** 시민 줄의 버튼: 아이는 이웃에 맡기고, 어른은 팀에 넣거나 뺀다. 원정은 팀 줄에서 보낸다. */
    static List<Act> acts(ServerPlayer player, IColony colony, ICitizenData citizen) {
        List<Act> acts = new ArrayList<>();
        WorldData data = WorldData.get(player.server);
        DynastyData dynasty = DynastyData.get(player.server);
        Person person = Citizens.person(dynasty, citizen);
        Component why = limit(data, colony);
        if (citizen.isChild()) {
            Land friend = friend(data, player);
            acts.add(Act.of("foster", why != null ? why : friend == null ? Act.why("no_friend") : null, friend == null ? "?" : friend.name, FOSTER_DAYS));
            return acts;
        }
        House throne = dynasty.state.houseOf(Citizens.key(colony));
        if (throne != null && person.id.equals(throne.ruler)) {
            return acts;
        }
        boolean in = TEAMS.getOrDefault(player.getUUID(), Set.of()).contains(person.id);
        acts.add(Act.of(in ? "team_leave" : "team_join", null));
        return acts;
    }

    /** 팀 줄의 버튼: 원정과 팀 관리. */
    static List<Act> teamActs(ServerPlayer player, IColony colony) {
        WorldData data = WorldData.get(player.server);
        List<Act> acts = voyageActs(player, colony, limit(data, colony), new ArrayList<>());
        acts.add(Act.of("team_all", null));
        acts.add(Act.of("team_clear", team(player, colony).isEmpty() ? Act.why("no_team") : null));
        return acts;
    }

    /** 팀 줄의 글: 구성원과 거리마다의 확률, 사람이 많을수록의 이야기. */
    static List<Component> teamLines(ServerPlayer player, IColony colony) {
        List<Component> lines = new ArrayList<>();
        List<ICitizenData> party = team(player, colony);
        lines.add(Component.translatable("text.colonydynasty.team_note"));
        if (party.isEmpty()) {
            return lines;
        }
        DynastyData dynasty = DynastyData.get(player.server);
        lines.add(Component.literal(String.join(", ", party.stream().map(c -> Citizens.person(dynasty, c).name).toList())));
        int n = party.size();
        for (Voyage.Kind kind : List.of(Voyage.Kind.TREK, Voyage.Kind.SAIL)) {
            double skill = teamSkill(player, colony, kind);
            for (int reach = 1; reach <= Voyage.REACHES; reach++) {
                lines.add(Component.translatable("text.colonydynasty.team_odds", Component.translatable("act.colonydynasty." + kind.key() + "_" + reach),
                        Texts.percent(Voyage.success(skill, n)), Texts.percent(Voyage.any(Voyage.hurt(reach, skill, n), n)), Texts.percent(Voyage.any(Voyage.lost(reach, skill, n), n))));
            }
        }
        return lines;
    }

    /** 팀 버튼: 시민 줄의 team_join과 team_leave, 팀 줄의 team_all과 team_clear. */
    public static Result teamAct(ServerPlayer player, IColony colony, ICitizenData citizen, String act) {
        DynastyData dynasty = DynastyData.get(player.server);
        Set<UUID> team = TEAMS.computeIfAbsent(player.getUUID(), id -> new LinkedHashSet<>());
        switch (act) {
            case "team_join" -> {
                if (citizen == null || !eligible(dynasty, colony, citizen)) {
                    return Result.fail("not_now");
                }
                team.add(Citizens.person(dynasty, citizen).id);
                return Result.ok("team_joined", citizen.getName());
            }
            case "team_leave" -> {
                if (citizen == null) {
                    return Result.fail("not_now");
                }
                team.remove(Citizens.person(dynasty, citizen).id);
                return Result.ok("team_left", citizen.getName());
            }
            case "team_all" -> {
                colony.getCitizenManager().getCitizens().stream().filter(c -> eligible(dynasty, colony, c)).forEach(c -> team.add(Citizens.person(dynasty, c).id));
                return Result.ok("team_filled");
            }
            case "team_clear" -> {
                team.clear();
                return Result.ok("team_cleared");
            }
            default -> {
                return Result.fail("not_now");
            }
        }
    }

    /** 아이를 맡길 만큼 사이가 좋은 이웃. */
    private static Land friend(WorldData data, ServerPlayer player) {
        return data.lands.values().stream().filter(l -> l.known && !l.ruined && l.owner == null && l.relation(player.getUUID()).war == null && l.relation(player.getUUID()).opinion >= 20)
                .max(Comparator.comparingInt(l -> l.relation(player.getUUID()).opinion + 10 * l.scale.ordinal())).orElse(null);
    }

    /** 아이를 이웃에 맡기거나(citizen이 있을 때), 팀 전원을 원정이나 항해에 보낸다(citizen이 null일 때). */
    public static Result send(ServerPlayer player, IColony colony, ICitizenData citizen, String act) {
        if (citizen == null) {
            return sendTeam(player, colony, act);
        }
        WorldData data = WorldData.get(player.server);
        Person person = Citizens.person(DynastyData.get(player.server), citizen);
        long now = player.server.overworld().getGameTime();
        Land friend = friend(data, player);
        Voyage voyage = new Voyage(friend.id, player.getUUID(), Citizens.key(colony), Voyage.Kind.FOSTER, 0, List.of(person.id), now, now + FOSTER_DAYS * Life.DAY, RANDOM.nextLong());
        friend.relation(player.getUUID()).change(15);
        Stories.tell(player.server, "foster", friend.name, person.name);
        data.voyages.add(voyage);
        data.setDirty();
        away(colony, citizen, (int) (voyage.end() - now));
        DynastyService.announce(colony, Component.translatable("message.colonydynasty.depart_" + voyage.kind().key(), person.name, (voyage.end() - now) / Life.DAY).withStyle(ChatFormatting.GOLD));
        return Result.ok("done");
    }

    /** 팀 전원을 한 원정이나 항해로 보낸다. 보낸 뒤 팀을 비운다. */
    private static Result sendTeam(ServerPlayer player, IColony colony, String act) {
        List<ICitizenData> party = team(player, colony);
        if (party.isEmpty()) {
            return Result.fail("no_team");
        }
        WorldData data = WorldData.get(player.server);
        DynastyData dynasty = DynastyData.get(player.server);
        long now = player.server.overworld().getGameTime();
        Voyage.Kind kind = Voyage.Kind.byKey(act.substring(0, act.length() - 2));
        int reach = act.charAt(act.length() - 1) - '0';
        CourtService.pay(player, Voyage.gold(kind, reach, party.size()));
        List<UUID> people = party.stream().map(c -> Citizens.person(dynasty, c).id).toList();
        Voyage voyage = new Voyage(UUID.randomUUID(), player.getUUID(), Citizens.key(colony), kind, reach, people, now, now + Voyage.days(reach) * Life.DAY, RANDOM.nextLong());
        data.voyages.add(voyage);
        data.setDirty();
        for (ICitizenData citizen : party) {
            away(colony, citizen, (int) (voyage.end() - now));
        }
        TEAMS.remove(player.getUUID());
        List<String> names = party.stream().map(c -> Citizens.person(dynasty, c).name).toList();
        DynastyService.announce(colony, Component.translatable("message.colonydynasty.depart_" + kind.key(), party(names), (voyage.end() - now) / Life.DAY).withStyle(ChatFormatting.GOLD));
        return Result.ok("done");
    }

    /** 돌아올 때까지 시민을 정착지에서 보이지 않게 한다. MineColonies의 여행 기능을 쓴다. */
    private static void away(IColony colony, ICitizenData citizen, int ticks) {
        colony.getTravellingManager().startTravellingTo(citizen, colony.getCenter(), ticks + 200);
        citizen.getEntity().ifPresent(entity -> entity.remove(Entity.RemovalReason.DISCARDED));
    }

    /** PlayerService.INTERVAL마다 부른다. */
    static void tick(MinecraftServer server) {
        WorldData data = WorldData.get(server);
        long now = server.overworld().getGameTime();
        long today = Stories.day(server);
        for (Voyage voyage : List.copyOf(data.voyages)) {
            if (now >= voyage.end()) {
                IColony colony = Citizens.byKey(voyage.colony());
                ServerPlayer player = Realm.online(server, voyage.player());
                if (colony == null) {
                    data.voyages.remove(voyage);
                    data.setDirty();
                } else if (player != null) {
                    data.voyages.remove(voyage);
                    data.setDirty();
                    settle(player, colony, voyage);
                }
            }
        }
        for (Route route : List.copyOf(data.routes)) {
            ServerPlayer player = Realm.online(server, route.player);
            if (player != null && today >= route.due) {
                caravan(player, data, route);
                data.setDirty();
            }
        }
    }

    /** 돌아온 사람들이 겪은 일. 아이를 맡긴 것은 한 사람이고, 원정과 항해는 팀 전원이다. */
    public static void settle(ServerPlayer player, IColony colony, Voyage voyage) {
        MinecraftServer server = player.server;
        DynastyData dynasty = DynastyData.get(server);
        List<ICitizenData> crew = new ArrayList<>();
        for (UUID id : voyage.people()) {
            ICitizenData citizen = Citizens.find(colony, id);
            if (citizen != null) {
                colony.getTravellingManager().finishTravellingFor(citizen);
                crew.add(citizen);
            }
        }
        if (crew.isEmpty()) {
            return;
        }
        if (voyage.kind() == Voyage.Kind.FOSTER) {
            ICitizenData citizen = crew.get(0);
            Person person = Citizens.person(dynasty, citizen);
            Land land = WorldData.get(server).lands.get(voyage.id());
            Aptitude taught = land == null ? Aptitude.WIT : best(Lands.ruler(server, land));
            if (person.youth != null && land != null) {
                Schooling.abroad(dynasty, colony, person, Lands.ruler(server, land), taught, FOSTER_DAYS * Life.DAY);
            } else {
                raise(citizen, taught, 4);
            }
            if (land != null) {
                land.relation(player.getUUID()).change(10);
            }
            DynastyService.announce(colony, Component.translatable("message.colonydynasty.return_foster", person.name, Component.translatable("aptitude.colonydynasty." + taught.key())).withStyle(ChatFormatting.GOLD));
            dynasty.setDirty();
            return;
        }
        Voyage.Kind kind = voyage.kind();
        // 사람마다의 능력을 그 사람의 순서대로 모아 둔다. 자리를 떠난 사람은 평균 능력으로 채운다
        double[] skills = voyage.people().stream().mapToDouble(id -> {
            ICitizenData citizen = Citizens.find(colony, id);
            return citizen == null ? 50 : skill(Citizens.person(dynasty, citizen), kind);
        }).toArray();
        double average = Arrays.stream(skills).average().orElse(50);
        List<Voyage.Find> finds = voyage.finds(average);
        List<Voyage.Find> fates = voyage.fates(skills);
        List<String> names = crew.stream().map(c -> Citizens.person(dynasty, c).name).toList();
        Component party = party(names);
        Person first = Citizens.person(dynasty, crew.get(0));
        DynastyService.announce(colony, Component.translatable("message.colonydynasty.return_" + kind.key(), party).withStyle(ChatFormatting.GOLD));
        Random random = new Random(voyage.seed() + 1);
        for (Voyage.Find find : finds) {
            Object detail = "";
            switch (find) {
                case GOLD -> {
                    int gold = (int) Math.round((4 + voyage.reach() * (4 + random.nextInt(5))) * (1 + 0.3 * Skills.merit(player, Aptitude.WIT)));
                    Wars.gold(player, gold);
                    detail = Money.gold(gold);
                }
                case GOODS -> {
                    Goods.Specialty good = Goods.any(server, random);
                    if (good == null) {
                        continue;
                    }
                    ItemStack found = good.worth(3 + voyage.reach() * (2 + random.nextInt(3)));
                    detail = Component.translatable("text.colonydynasty.amount", good.name(), found.getCount());
                    player.getInventory().placeItemBackInInventory(found);
                }
                case RELIC -> {
                    Item relic = List.of(Items.DIAMOND, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.NAME_TAG, Items.SADDLE, Items.MUSIC_DISC_WAIT, Items.EXPERIENCE_BOTTLE).get(random.nextInt(7));
                    player.getInventory().placeItemBackInInventory(new ItemStack(relic, relic == Items.DIAMOND ? 1 + voyage.reach() : relic == Items.EXPERIENCE_BOTTLE ? 8 : 1));
                    detail = relic.getDescription();
                }
                case ELIXIR -> {
                    player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.elixir()));
                    Stories.tell(server, "elixir", colony.getName(), first.name);
                }
                case LAND -> {
                    Land land = discover(player, colony, voyage.reach(), random);
                    if (land == null) {
                        continue;
                    }
                    detail = Component.translatable("text.colonydynasty.land_found", land.name, Component.translatable("scale.colonydynasty." + land.scale.key()), land.x, land.z);
                }
                case TALENT -> {
                    if (colony.getCitizenManager().getCurrentCitizenCount() >= colony.getCitizenManager().getMaxCitizens()) {
                        continue;
                    }
                    Person guest = stranger(dynasty, random, ModConfig.commonerMean() + 12);
                    Residents.settle(player.server, colony, guest);
                    detail = guest.name;
                }
                default -> {
                }
            }
            DynastyService.announce(colony, Component.translatable("find.colonydynasty." + find.key(), party, detail).withStyle(ChatFormatting.YELLOW));
        }
        // 사람마다 다치거나 돌아오지 못한다. 다친 사람과 잃은 사람은 각각 한 줄로 알린다
        List<String> hurt = new ArrayList<>();
        List<String> lost = new ArrayList<>();
        List<ICitizenData> survivors = new ArrayList<>();
        for (int i = 0; i < voyage.people().size(); i++) {
            ICitizenData citizen = Citizens.find(colony, voyage.people().get(i));
            if (citizen == null) {
                continue;
            }
            Person person = Citizens.person(dynasty, citizen);
            Voyage.Find fate = fates.get(i);
            if (fate == Voyage.Find.LOST) {
                lost.add(person.name);
                Stories.tell(server, "lost", colony.getName(), person.name);
                DynastyService.onDeath(citizen);
                Citizens.remove(citizen, DynastyService.level(colony), colony.getCenter());
                continue;
            }
            if (fate != null) {
                person.age += 8 * Life.DAY;
                hurt.add(person.name);
            }
            survivors.add(citizen);
        }
        if (!hurt.isEmpty()) {
            DynastyService.announce(colony, Component.translatable("find.colonydynasty." + (kind == Voyage.Kind.SAIL ? "storm" : "wound"), String.join(", ", hurt), "").withStyle(ChatFormatting.YELLOW));
        }
        if (!lost.isEmpty()) {
            DynastyService.announce(colony, Component.translatable("find.colonydynasty.lost", String.join(", ", lost), "").withStyle(ChatFormatting.DARK_RED));
        }
        for (ICitizenData citizen : survivors) {
            raise(citizen, kind == Voyage.Kind.SAIL ? Aptitude.FINESSE : Aptitude.MIGHT, voyage.reach());
        }
        dynasty.setDirty();
    }

    /** 아무도 모르던 사람. */
    static Person stranger(DynastyData data, Random random, double mean) {
        boolean female = random.nextBoolean();
        long seed = random.nextLong();
        Person person = data.state.addWild(UUID.randomUUID(), Names.person(seed, female, Names.family(seed)), female, false, Heredity.wild(random, mean));
        data.setDirty();
        return person;
    }

    static Aptitude best(Person person) {
        Aptitude best = Aptitude.MIGHT;
        for (Aptitude aptitude : Aptitude.values()) {
            if (person.effective(aptitude) > person.effective(best)) {
                best = aptitude;
            }
        }
        return best;
    }

    private static void raise(ICitizenData citizen, Aptitude aptitude, int levels) {
        for (Skill skill : Skill.values()) {
            if (Aptitude.ofSkill(skill.name()) == aptitude) {
                citizen.getCitizenSkillHandler().incrementLevel(skill, levels);
            }
        }
        citizen.markDirty(0);
    }

    /** 멀리서 새 이웃을 찾는다. 이미 아는 곳만 있으면 null. */
    public static Land discover(ServerPlayer player, IColony colony, int reach, Random random) {
        ServerLevel level = DynastyService.level(colony);
        WorldData data = WorldData.get(player.server);
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = 1000 + 2500 * reach;
        BlockPos from = colony.getCenter().offset((int) (Math.cos(angle) * distance), 0, (int) (Math.sin(angle) * distance));
        long start = System.nanoTime();
        Optional<HolderSet.Named<Structure>> villages = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getTag(StructureTags.VILLAGE);
        // 바로 둘레만 찾는다. 넓게 찾으면 그동안 게임이 멈춘다
        Pair<BlockPos, Holder<Structure>> found = villages.isEmpty() || !player.server.getWorldData().worldGenOptions().generateStructures() ? null
                : level.getChunkSource().getGenerator().findNearestMapStructure(level, villages.get(), from, 2, false);
        ColonyDynasty.LOGGER.debug("Looked for a village in {} ms", (System.nanoTime() - start) / 1_000_000);
        if (found == null) {
            return null;
        }
        BlockPos pos = found.getFirst();
        Land land = Lands.at(data, level, pos, 64);
        if (land == null) {
            land = Lands.register(level, pos.getX(), pos.getZ(), (Scale) null);
        } else if (land.known) {
            return null;
        }
        land.known = true;
        Relation relation = land.relation(player.getUUID());
        relation.change(5);
        data.setDirty();
        Stories.tell(player.server, "found_by_voyage", land.name, colony.getName());
        return land;
    }
}
