package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Captive;
import com.neighborsbear.colonydynasty.core.Battle;
import com.neighborsbear.colonydynasty.core.Heredity;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Names;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.Route;
import com.neighborsbear.colonydynasty.core.Service;
import com.neighborsbear.colonydynasty.core.War;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** 이웃 나라에 할 수 있는 일: 사절, 교역로, 혼인, 동맹, 전쟁, 다스림. */
public final class Diplomacy {
    private static final int GIFT = 5;
    private static final int ENVOY_DAYS = 3;
    private static final int MARRY = 30;
    /** 세금이 쌓이는 최대 날수. */
    private static final int TAX_DAYS = 20;
    private static final Random RANDOM = new Random();

    private Diplomacy() {
    }

    public static List<Act> acts(ServerPlayer player, Land land) {
        List<Act> acts = new ArrayList<>();
        if (land.ruined) {
            return acts;
        }
        WorldData data = WorldData.get(player.server);
        UUID id = player.getUUID();
        Relation relation = land.relation(id);
        long today = Stories.day(player.server);
        War war = relation.war;
        // 이 이웃 출신 포로가 있으면 몸값을 받거나 그냥 풀어 준다. 전쟁이 끝나도 된다
        List<Captive> held = Captives.of(data, land.id, id);
        if (!held.isEmpty()) {
            acts.add(Act.of("captive_ransom", null, Captives.price(held, land), held.size()));
            acts.add(Act.of("captive_free", null, held.size()));
        }
        if (war != null && war.fallen) {
            if (ModConfig.playerKings()) {
                acts.add(Act.grave("annex", null));
                acts.add(Act.of("tribute", null));
                acts.add(Act.of("vassal", null));
            }
            acts.add(Act.of("plunder", null));
            acts.add(Act.of("spare", null));
            acts.add(Act.grave("raze", null));
            return acts;
        }
        if (id.equals(land.owner)) {
            Colonize.acts(player, land, acts);
            int due = due(player, land, today);
            acts.add(Act.of("tax", Act.need(due > 0, "no_tax"), Money.gold(due)));
            acts.add(Act.grave("free", null));
            if (!land.tributary) {
                route(player, data, land, acts);
            }
            return acts;
        }
        if (war != null && war.battle != null) {
            // 싸움 중에는 명령만 내린다
            acts.add(Act.of("order_attack", null));
            acts.add(Act.of("order_defend", null));
            acts.add(Act.of("order_retreat", null));
            long wait = Battles.yieldWait(player, war.battle);
            acts.add(Act.of("order_yield", war.battle.phase != Battle.Phase.FIGHT ? Act.why("battle_muster") : wait > 0 ? Act.why("yield_wait", wait) : null,
                    Texts.percent(Battles.yielding(player, war.battle))));
            return acts;
        }
        if (war != null) {
            // 단추의 설명에 부르게 될 사람 수와 지원병에게 줄 돈을 적는다
            int[] men = Battles.muster(player.server, player.getUUID());
            int total = men[0] + men[1] + men[2] + men[3];
            for (Battle.Kind kind : List.of(Battle.Kind.FIELD, Battle.Kind.SIEGE, Battle.Kind.PLUNDER)) {
                acts.add(Act.of("battle_" + kind.key(), Battles.why(player, land, kind), total, Money.gold(Service.levyGold(men[2]))));
            }
            acts.add(Act.of("roster_squad", null));
            acts.add(Act.of("peace", null));
            return acts;
        }
        if (land.owner != null) {
            return acts; // 다른 플레이어의 땅에는 그 플레이어의 허락 없이 아무것도 하지 못한다
        }
        if (relation.homage) {
            acts.add(Act.grave("homage_end", null));
        }
        IColony colony = Residents.colony(player);
        boolean king = colony != null && Realm.isKing(player, colony);
        acts.add(Act.of("envoy", relation.envoy >= 0 && today - relation.envoy < ENVOY_DAYS ? Act.why("envoy_wait", ENVOY_DAYS - (today - relation.envoy))
                : CourtService.gold(player) < GIFT ? Act.why("gold", Money.gold(GIFT)) : null, Money.gold(GIFT)));
        if (king || Nations.seat(data, id) != null) {
            route(player, data, land, acts);
        }
        if (king) {
            acts.add(Act.of("royal_marriage", relation.kin ? Act.why("already_kin") : relation.opinion < MARRY ? Act.why("opinion", MARRY)
                    : single(player, colony) == null ? Act.why("no_match") : Act.need(colony.getCitizenManager().getCurrentCitizenCount() < colony.getCitizenManager().getMaxCitizens(), "full")));
        }
        if (relation.allied) {
            acts.add(Act.grave("break_ally", null));
        } else {
            acts.add(Act.of("ally", relation.opinion < Relation.ALLY && !(relation.kin && relation.opinion >= Relation.TRADE) ? Act.why("opinion", Relation.ALLY) : null));
        }
        if (land.start) {
            return acts; // 시작 왕국과는 싸울 수 없다
        }
        War.Cause cause = Wars.cause(player, land);
        acts.add(Act.grave("war", relation.allied ? Act.why("allied") : relation.truce > today ? Act.why("truce", String.valueOf(relation.truce - today))
                : Residents.home(player) != null ? Act.why("other_home") : null, Component.translatable("cause.colonydynasty." + cause.key())));
        return acts;
    }

    private static void route(ServerPlayer player, WorldData data, Land land, List<Act> acts) {
        Route mine = Trade.through(data, player.getUUID(), land);
        if (mine != null) {
            acts.add(Act.of("route_close", null));
            return;
        }
        Land seat = Nations.seat(data, player.getUUID());
        if (Residents.colony(player) == null && (seat == null || seat == land)) {
            return;
        }
        Component why = land.relation(player.getUUID()).opinion < Relation.TRADE && !player.getUUID().equals(land.owner) ? Act.why("opinion", Relation.TRADE) : null;
        acts.add(Act.of("route_new", why));
        Route last = Trade.last(data, player.getUUID());
        if (last != null) {
            acts.add(Act.of("route_add", why, last.stops.size() + 1));
        }
    }

    public static Result act(ServerPlayer player, Land land, String act) {
        WorldData data = WorldData.get(player.server);
        UUID id = player.getUUID();
        Relation relation = land.relation(id);
        long today = Stories.day(player.server);
        String name = PlayerService.nameOf(player);
        data.setDirty();
        switch (act) {
            case "annex", "tribute", "vassal", "plunder", "raze", "spare" -> {
                return Wars.decide(player, land, act);
            }
            case "captive_ransom" -> {
                return Captives.ransom(player, land);
            }
            case "captive_free" -> {
                return Captives.free(player, land);
            }
            case "tax" -> {
                int gold = due(player, land, today);
                land.taxed = today;
                // 세금은 그 땅의 돈으로 걷힌다
                Money.Tender tender = Money.at(player.server, land);
                Money.give(player, gold * Money.GOLD, tender);
                return Result.ok("taxed", tender.text(gold * Money.GOLD));
            }
            case "free" -> {
                land.owner = null;
                land.tributary = false;
                land.vassal = false;
                relation.change(60);
                relation.remember(Relation.Memory.SPARED);
                Stories.tell(player.server, "land_freed", land.name, name);
                return Result.ok("done");
            }
            case "homage_end" -> {
                // 섬기기를 그만두면 이웃은 잊지 않는다. 전쟁은 저절로 나지 않는다
                relation.homage = false;
                relation.change(-40);
                relation.remember(Relation.Memory.BETRAYED);
                return Result.ok("done");
            }
            case "order_yield" -> {
                return Battles.yield(player, land);
            }
            case "order_attack" -> {
                return Battles.order(player, land, Battle.Order.ATTACK);
            }
            case "order_defend" -> {
                return Battles.order(player, land, Battle.Order.DEFEND);
            }
            case "order_retreat" -> {
                return Battles.order(player, land, Battle.Order.RETREAT);
            }
            case "war" -> {
                return Wars.declare(player, land, false);
            }
            case "envoy" -> {
                CourtService.pay(player, GIFT);
                return sendEnvoy(land, relation, today);
            }
            case "ally" -> {
                relation.allied = true;
                relation.change(10);
                Treaties.sign(player.server, Treaties.Kind.ALLY, Signets.groupOf(player.server, player), Signets.groupOf(land));
                Stories.tell(player.server, "alliance", land.name, name);
                return Result.ok("allied", land.name);
            }
            case "break_ally" -> {
                relation.allied = false;
                relation.change(-50);
                relation.remember(Relation.Memory.BETRAYED);
                Lands.gossip(data, id, land, -8, null);
                Treaties.breakOff(player.server, Treaties.Kind.ALLY, Signets.groupOf(player.server, player), Signets.groupOf(land));
                Stories.tell(player.server, "alliance_broken", land.name, name);
                return Result.ok("done");
            }
            case "royal_marriage" -> {
                return marry(player, land, relation);
            }
            case "route_new", "route_add" -> {
                return Trade.open(player, land, act.equals("route_add"));
            }
            case "route_close" -> {
                Route route = Trade.through(data, id, land);
                route.stops.remove(land.id);
                if (route.stops.isEmpty()) {
                    data.routes.remove(route);
                }
                Treaties.breakOff(player.server, Treaties.Kind.TRADE, Signets.groupOf(player.server, player), Signets.groupOf(land));
                return Result.ok("done");
            }
            default -> {
                return Result.fail("not_now");
            }
        }
    }

    /** 사절을 보낸다. 값은 치르지 않는다. 지난 사절에서 며칠이 지나지 않았으면 이유를 돌려준다. */
    public static Result envoyBy(ServerPlayer player, Land land) {
        Relation relation = land.relation(player.getUUID());
        long today = Stories.day(player.server);
        if (relation.envoy >= 0 && today - relation.envoy < ENVOY_DAYS) {
            return Result.fail("envoy_wait", ENVOY_DAYS - (today - relation.envoy));
        }
        WorldData.get(player.server).setDirty();
        return sendEnvoy(land, relation, today);
    }

    /** 사절의 결과. 값을 치르는 것은 호출한 쪽이 한다. */
    private static Result sendEnvoy(Land land, Relation relation, long today) {
        relation.envoy = today;
        int change = 7 + RANDOM.nextInt(6);
        relation.change(change);
        relation.remember(Relation.Memory.GIFTS);
        return Result.ok("envoy", land.name, "+" + change);
    }

    static int due(Land land, long today) {
        return (int) (land.tax() * Math.min(TAX_DAYS, today - land.taxed));
    }

    /** 플레이어의 세금 제도를 곱한 하루 세금. 가벼우면 줄고 무거우면 는다. */
    static int due(ServerPlayer player, Land land, long today) {
        return Service.tax(due(land, today), WorldData.get(player.server).policy(player.getUUID()).tax());
    }

    // ---- 혼인 동맹 ----

    /** 이웃과 혼인할 우리 집안의 어른. 왕가 사람이 먼저다. 없으면 null. */
    static ICitizenData single(ServerPlayer player, IColony colony) {
        DynastyData data = DynastyData.get(player.server);
        House throne = data.state.houseOf(Citizens.key(colony));
        if (throne == null) {
            return null;
        }
        return colony.getCitizenManager().getCitizens().stream()
                .filter(c -> !c.isChild() && throne.id.equals(Citizens.person(data, c).house) && !DynastyService.taken(data, c, Citizens.person(data, c)))
                .min(Comparator.comparingLong(c -> Citizens.person(data, c).order)).orElse(null);
    }

    /** 통치자의 자녀가 며느리나 사위로 온다. 큰 나라의 핏줄일수록 뛰어나다. */
    static Result marry(ServerPlayer player, Land land, Relation relation) {
        DynastyData data = DynastyData.get(player.server);
        IColony colony = Residents.colony(player);
        ICitizenData ours = single(player, colony);
        Person mine = Citizens.person(data, ours);
        Person ruler = Lands.ruler(player.server, land);
        boolean female = !mine.female;
        Person theirs = data.state.addChild(UUID.randomUUID(), Names.person(RANDOM.nextLong(), female, land.family()), female,
                Heredity.child(ruler.genome, Heredity.wild(RANDOM, ModConfig.commonerMean() + 4 * land.scale.ordinal()), new double[4], new double[4], 0, ModConfig.rules(), RANDOM), ruler, null);
        Residents.settle(player.server, colony, theirs);
        Result result = DynastyService.marry(ours, Citizens.find(colony, theirs.id));
        relation.kin = true;
        relation.remember(Relation.Memory.KIN);
        relation.change(25);
        Treaties.sign(player.server, Treaties.Kind.MARRIAGE, Signets.groupOf(player.server, player), Signets.groupOf(land));
        Stories.tell(player.server, "royal_marriage", land.name, mine.name, theirs.name);
        DynastyService.announce(colony, Component.translatable("story.colonydynasty.royal_marriage", land.name, mine.name, theirs.name).withStyle(ChatFormatting.LIGHT_PURPLE));
        return result;
    }
}
