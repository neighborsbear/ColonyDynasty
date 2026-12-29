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
            land.growth = Math.min(100, land.growth + 0.3);
            if (land.relation(player.getUUID()).opinion < 60) {
                land.relation(player.getUUID()).change(1);
            }
        }
        player.sendSystemMessage(Component.translatable("message.colonydynasty.caravan", last.name, Money.gold(gold), name, amount).withStyle(ChatFormatting.GOLD));
    }

    // ---- 원정과 항해 ----

    static List<Act> acts(ServerPlayer player, IColony colony, ICitizenData citizen) {
        List<Act> acts = new ArrayList<>();
        WorldData data = WorldData.get(player.server);
        DynastyData dynasty = DynastyData.get(player.server);
        Person person = Citizens.person(dynasty, citizen);
        long out = data.voyages.stream().filter(v -> v.colony().equals(Citizens.key(colony))).count();
        Component why = out >= ModConfig.voyages() ? Act.why("voyages", ModConfig.voyages()) : null;
        if (citizen.isChild()) {
            Land friend = friend(data, player);
            acts.add(Act.of("foster", why != null ? why : friend == null ? Act.why("no_friend") : null, friend == null ? "?" : friend.name, FOSTER_DAYS));
            return acts;
        }
        House throne = dynasty.state.houseOf(Citizens.key(colony));
        if (throne != null && person.id.equals(throne.ruler)) {
            return acts;
        }
        for (Voyage.Kind kind : List.of(Voyage.Kind.TREK, Voyage.Kind.SAIL)) {
            for (int reach = 1; reach <= Voyage.REACHES; reach++) {
                int gold = Voyage.gold(kind, reach);
                acts.add(Act.of(kind.key() + "_" + reach, why != null ? why : CourtService.gold(player) < gold ? Act.why("gold", Money.gold(gold)) : null, Money.gold(gold), Voyage.days(reach)));
            }
        }
        return acts;
    }

    /** 아이를 맡길 만큼 사이가 좋은 이웃. */
    private static Land friend(WorldData data, ServerPlayer player) {
        return data.lands.values().stream().filter(l -> l.known && !l.ruined && l.owner == null && l.relation(player.getUUID()).war == null && l.relation(player.getUUID()).opinion >= 20)
                .max(Comparator.comparingInt(l -> l.relation(player.getUUID()).opinion + 10 * l.scale.ordinal())).orElse(null);
    }

    public static Result send(ServerPlayer player, IColony colony, ICitizenData citizen, String act) {
        WorldData data = WorldData.get(player.server);
        Person person = Citizens.person(DynastyData.get(player.server), citizen);
        long now = player.server.overworld().getGameTime();
        Voyage voyage;
        if (act.equals("foster")) {
            Land friend = friend(data, player);
            voyage = new Voyage(friend.id, player.getUUID(), Citizens.key(colony), Voyage.Kind.FOSTER, 0, List.of(person.id), now, now + FOSTER_DAYS * Life.DAY, RANDOM.nextLong());
            friend.relation(player.getUUID()).change(15);
            Stories.tell(player.server, "foster", friend.name, person.name);
        } else {
            Voyage.Kind kind = Voyage.Kind.byKey(act.substring(0, act.length() - 2));
            int reach = act.charAt(act.length() - 1) - '0';
            CourtService.pay(player, Voyage.gold(kind, reach));
            voyage = new Voyage(UUID.randomUUID(), player.getUUID(), Citizens.key(colony), kind, reach, List.of(person.id), now, now + Voyage.days(reach) * Life.DAY, RANDOM.nextLong());
        }
        data.voyages.add(voyage);
        data.setDirty();
        away(colony, citizen, (int) (voyage.end() - now));
        DynastyService.announce(colony, Component.translatable("message.colonydynasty.depart_" + voyage.kind().key(), person.name, (voyage.end() - now) / Life.DAY).withStyle(ChatFormatting.GOLD));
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

    /** 돌아온 사람이 겪은 일. */
    public static void settle(ServerPlayer player, IColony colony, Voyage voyage) {
        MinecraftServer server = player.server;
        DynastyData dynasty = DynastyData.get(server);
        ICitizenData citizen = voyage.people().isEmpty() ? null : Citizens.find(colony, voyage.people().get(0));
        if (citizen == null) {
            return;
        }
        colony.getTravellingManager().finishTravellingFor(citizen);
        Person person = Citizens.person(dynasty, citizen);
        if (voyage.kind() == Voyage.Kind.FOSTER) {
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
            return;
        }
        double skill = (person.effective(Aptitude.WIT) + person.effective(voyage.kind() == Voyage.Kind.SAIL ? Aptitude.FINESSE : Aptitude.MIGHT)) / 2.0;
        List<Voyage.Find> finds = voyage.finds(skill);
        DynastyService.announce(colony, Component.translatable("message.colonydynasty.return_" + voyage.kind().key(), person.name).withStyle(ChatFormatting.GOLD));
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
                    Stories.tell(server, "elixir", colony.getName(), person.name);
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
                case STORM, WOUND -> person.age += 8 * Life.DAY;
                case LOST -> {
                    Stories.tell(server, "lost", colony.getName(), person.name);
                    DynastyService.onDeath(citizen);
                    Citizens.remove(citizen, DynastyService.level(colony), colony.getCenter());
                }
            }
            DynastyService.announce(colony, Component.translatable("find.colonydynasty." + find.key(), person.name, detail).withStyle(find == Voyage.Find.LOST ? ChatFormatting.DARK_RED : ChatFormatting.YELLOW));
        }
        if (!finds.contains(Voyage.Find.LOST)) {
            raise(citizen, voyage.kind() == Voyage.Kind.SAIL ? Aptitude.FINESSE : Aptitude.MIGHT, voyage.reach());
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
