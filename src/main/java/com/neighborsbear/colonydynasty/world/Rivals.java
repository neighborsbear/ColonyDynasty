package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Person;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Nation;
import com.neighborsbear.colonydynasty.core.Battle;
import com.neighborsbear.colonydynasty.core.Rivalry;
import com.neighborsbear.colonydynasty.core.War;
import com.neighborsbear.colonydynasty.platform.Body;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** 플레이어끼리의 전쟁. 양쪽이 동의해야 시작되고, 둘 다 접속해 있을 때만 시간이 흐른다. */
public final class Rivals {
    /** 세계 탭에서 다른 왕의 줄에 붙이는 말. */
    static final String ROW = "player:";
    private static final int TRUCE = 20;
    /** 같은 전쟁에서 직접 쓰러뜨린 것을 다시 셀 때까지의 틱. */
    private static final long DUEL_WAIT = 6000;
    /** 싸움을 걸고 답을 기다리는 틱. 3분이다. */
    private static final long CALL_TICKS = 3600;
    private static final Random RANDOM = new Random();

    private Rivals() {
    }

    // ---- 누구와 ----

    /** 정착지나 이웃을 다스리는 다른 플레이어들. */
    public static List<UUID> kings(ServerPlayer player) {
        Set<UUID> kings = new LinkedHashSet<>();
        for (IColony colony : IColonyManager.getInstance().getAllColonies()) {
            if (DynastyService.level(colony) != null && Realm.king(colony) != null) {
                kings.add(Realm.king(colony));
            }
        }
        WorldData.get(player.server).lands.values().stream().filter(l -> l.owner != null && !l.tributary && !l.ruined).forEach(l -> kings.add(l.owner));
        kings.remove(player.getUUID());
        return new ArrayList<>(kings);
    }

    static Rivalry between(WorldData data, UUID a, UUID b) {
        return data.rivalries.stream().filter(r -> r.has(a) && r.has(b)).findFirst().orElse(null);
    }

    static boolean busy(WorldData data, UUID a, UUID b) {
        Rivalry rivalry = between(data, a, b);
        return rivalry != null && rivalry.state != Rivalry.State.TRUCE;
    }

    /** 이 플레이어의 답을 기다리는지. */
    static boolean waiting(Rivalry rivalry, UUID player) {
        return rivalry != null && (rivalry.state == Rivalry.State.ASKED && rivalry.defender.equals(player)
                || rivalry.state == Rivalry.State.WAR && rivalry.peace != null && !rivalry.peace.equals(player));
    }

    static Component news(ServerPlayer player, Rivalry rivalry) {
        UUID me = player.getUUID();
        Component stake = Component.translatable("stake.colonydynasty." + rivalry.stake.key(), Money.gold(Rivalry.GOLD));
        return switch (rivalry.state) {
            case ASKED -> Component.translatable("text.colonydynasty.rival_" + (rivalry.attacker.equals(me) ? "asked" : "asks"), stake);
            case WAR -> Component.translatable("text.colonydynasty.rival_war", String.format("%+d", rivalry.score(me)), stake);
            case TRUCE -> Component.translatable("text.colonydynasty.rival_truce", Math.max(0, rivalry.until - Stories.day(player.server)));
        };
    }

    // ---- 할 수 있는 일 ----

    public static List<Act> acts(ServerPlayer player, UUID other) {
        List<Act> acts = new ArrayList<>();
        WorldData data = WorldData.get(player.server);
        UUID me = player.getUUID();
        if (!ModConfig.playerWars() || !Nations.king(player.server, me)) {
            return acts;
        }
        Rivalry rivalry = between(data, me, other);
        Component away = Act.need(Realm.online(player.server, other) != null, "away");
        if (rivalry == null || rivalry.state == Rivalry.State.TRUCE) {
            for (Rivalry.Stake stake : Rivalry.Stake.values()) {
                acts.add(Act.of("challenge_" + stake.key(), rivalry != null ? Act.why("truce_with", Math.max(1, rivalry.until - Stories.day(player.server)))
                        : fighting(data, me, other) ? Act.why("other_war") : stakes(player.server, me, other, stake), Money.gold(Rivalry.GOLD)));
            }
        } else if (rivalry.state == Rivalry.State.ASKED) {
            if (rivalry.attacker.equals(me)) {
                acts.add(Act.of("challenge_withdraw", null));
            } else {
                acts.add(Act.grave("challenge_accept", away != null ? away : fighting(data, me, other) ? Act.why("other_war") : ready(player, other, rivalry.stake), Money.gold(Rivalry.GOLD)));
                acts.add(Act.of("challenge_refuse", null));
            }
        } else {
            rallyActs(player, other, rivalry, data, acts);
            boolean asked = rivalry.peace != null && !rivalry.peace.equals(me);
            acts.add(asked ? Act.of("truce_accept", away) : Act.of("truce_offer", rivalry.peace != null ? Act.why("truce_asked") : null));
            acts.add(Act.grave("surrender", away));
        }
        return acts;
    }

    /** 싸움 걸기와 그 답. 전쟁 중이고 싸움이 없을 때만 있다. 건 사람은 거두고, 받은 사람은 받거나 거절한다. 못 거는 까닭은 상대가 없음, 다른 싸움 중, 벌써 불렀음이다. */
    private static void rallyActs(ServerPlayer player, UUID other, Rivalry rivalry, WorldData data, List<Act> acts) {
        UUID me = player.getUUID();
        if (rivalry.battleOf(me) != null || rivalry.battleOf(other) != null) {
            return;
        }
        Rivalry.Call call = rivalry.call;
        if (call != null && call.caller().equals(me)) {
            acts.add(Act.of("rally_withdraw", null));
            return;
        }
        Component away = Act.need(Realm.online(player.server, other) != null, "away");
        Component busy = Battles.busy(data, me) || Battles.busy(data, other) ? Act.why("battle_busy") : null;
        if (call != null) {
            acts.add(Act.of("rally_accept", away != null ? away : busy));
            acts.add(Act.of("rally_refuse", null));
        } else {
            acts.add(Act.of("rally", away != null ? away : busy));
        }
    }

    /** 둘 가운데 하나가 벌써 다른 플레이어와 싸우고 있는지. */
    private static boolean fighting(WorldData data, UUID a, UUID b) {
        return data.rivalries.stream().anyMatch(r -> r.state == Rivalry.State.WAR && (r.has(a) || r.has(b)));
    }

    /** 양쪽이 이것을 걸 수 없는 이유. 걸 수 있으면 null. */
    private static Component stakes(MinecraftServer server, UUID a, UUID b, Rivalry.Stake stake) {
        WorldData data = WorldData.get(server);
        for (IColony colony : Nations.colonies(server, a)) {
            Nation nation = Nations.of(data, colony);
            if (nation != null && Nations.colonies(server, b).stream().anyMatch(c -> Nations.of(data, c) == nation)) {
                return Act.why("same_nation");
            }
        }
        return switch (stake) {
            case GOLD -> null;
            case LAND -> !ModConfig.playerKings() ? Act.why("no_lands") : Act.need(!Nations.lands(data, a).isEmpty() && !Nations.lands(data, b).isEmpty(), "both_lands");
            case NATION -> Act.need(data.nations.containsKey(a) && data.nations.containsKey(b), "both_nations");
        };
    }

    /** 받아들이는 순간에 양쪽이 준비되었는지. */
    private static Component ready(ServerPlayer player, UUID other, Rivalry.Stake stake) {
        Component why = stakes(player.server, player.getUUID(), other, stake);
        ServerPlayer rival = Realm.online(player.server, other);
        return why != null || stake != Rivalry.Stake.GOLD ? why
                : CourtService.gold(player) < Rivalry.GOLD ? Act.why("gold", Money.gold(Rivalry.GOLD)) : Act.need(rival != null && CourtService.gold(rival) >= Rivalry.GOLD, "rival_gold", Money.gold(Rivalry.GOLD));
    }

    static Result act(ServerPlayer player, UUID other, String act) {
        WorldData data = WorldData.get(player.server);
        UUID me = player.getUUID();
        Rivalry rivalry = between(data, me, other);
        String name = PlayerService.nameOf(player);
        data.setDirty();
        switch (act) {
            case "challenge_gold", "challenge_land", "challenge_nation" -> {
                rivalry = new Rivalry(me, other, Rivalry.Stake.byKey(act.substring(10)));
                data.rivalries.add(rivalry);
                ask(player.server, rivalry);
                return Result.ok("challenged");
            }
            case "challenge_withdraw" -> data.rivalries.remove(rivalry);
            case "rally" -> {
                return rally(player, other, rivalry);
            }
            case "rally_withdraw" -> {
                if (rivalry != null) {
                    rivalry.call = null;
                }
            }
            case "rally_refuse" -> {
                // 거절에는 벌이 없다. 건 사람에게만 알린다
                if (rivalry == null || rivalry.call == null || !rivalry.call.caller().equals(other)) {
                    return Result.fail("not_now");
                }
                rivalry.call = null;
                tell(player.server, other, Component.translatable("message.colonydynasty.rally_refused", name).withStyle(ChatFormatting.GRAY));
            }
            case "rally_accept" -> {
                return accept(player, other, rivalry);
            }
            case "challenge_refuse" -> {
                // 바로 다시 신청하지 못하게 하루를 둔다
                rest(player.server, rivalry, 1);
                tell(player.server, other, Component.translatable("message.colonydynasty.challenge_refused", name).withStyle(ChatFormatting.GRAY));
            }
            case "challenge_accept" -> begin(player, Realm.online(player.server, other), rivalry);
            case "truce_offer" -> {
                rivalry.peace = me;
                tell(player.server, other, link(Component.translatable("message.colonydynasty.truce_offer", name)));
            }
            case "truce_accept" -> {
                Treaties.sign(player.server, Treaties.Kind.PEACE, Signets.keyOf(player.server, me), Signets.keyOf(player.server, other));
                refund(player.server, rivalry);
                rest(player.server, rivalry, TRUCE);
                Stories.tell(player.server, "rival_peace", name, Realm.nameOfPlayer(player.server, other));
                both(player.server, rivalry, Component.translatable("message.colonydynasty.rival_peace").withStyle(ChatFormatting.GOLD));
            }
            case "surrender" -> conclude(player.server, rivalry, other);
            case "held", "lift" -> {
                return Unions.lift(player, other, act.equals("held"));
            }
            case "wed_ask", "wed_withdraw", "wed_refuse", "wed_accept", "date_ask", "engage_ask", "date_accept", "engage_accept" -> {
                // 혼인 문서는 청혼을 받아들여 실제로 혼인했을 때만 남긴다
                boolean wedding = act.equals("wed_accept") && Unions.incomingKind(player, other).equals("wed");
                Result result = Unions.act(player, other, act);
                if (result.success() && wedding) {
                    Treaties.sign(player.server, Treaties.Kind.MARRIAGE, Signets.keyOf(player.server, me), Signets.keyOf(player.server, other));
                }
                return result;
            }
            case "child" -> {
                return Unions.child(player, other);
            }
            default -> {
                return Result.fail("not_now");
            }
        }
        return Result.ok("done");
    }

    // ---- 알림 ----

    static Component link(MutableComponent text) {
        return text.withStyle(style -> style.withColor(ChatFormatting.LIGHT_PURPLE).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/dynasty world")));
    }

    private static void ask(MinecraftServer server, Rivalry rivalry) {
        tell(server, rivalry.defender, link(Component.translatable("message.colonydynasty.challenge", Realm.nameOfPlayer(server, rivalry.attacker),
                Component.translatable("stake.colonydynasty." + rivalry.stake.key(), Money.gold(Rivalry.GOLD)))));
    }

    /** 접속한 왕에게 답하지 않은 신청을 알린다. */
    public static void remind(ServerPlayer player) {
        WorldData.get(player.server).rivalries.stream().filter(r -> r.state == Rivalry.State.ASKED && r.defender.equals(player.getUUID())).forEach(r -> ask(player.server, r));
    }

    private static void tell(MinecraftServer server, UUID player, Component message) {
        ServerPlayer online = Realm.online(server, player);
        if (online != null) {
            online.sendSystemMessage(Whereabouts.link(DynastyData.get(server), null, message));
        }
    }

    /** 두 나라의 사람 모두에게 알린다. */
    private static void both(MinecraftServer server, Rivalry rivalry, Component message) {
        for (UUID side : List.of(rivalry.attacker, rivalry.defender)) {
            side(server, side, message);
        }
    }

    private static void side(MinecraftServer server, UUID side, Component message) {
        List<IColony> colonies = Nations.colonies(server, side);
        if (colonies.isEmpty()) {
            tell(server, side, message);
        } else {
            DynastyService.announce(colonies.get(0), message);
        }
    }

    // ---- 싸움 ----

    /** 걸 것을 내고 전쟁을 시작한다. */
    public static void begin(ServerPlayer defender, ServerPlayer attacker, Rivalry rivalry) {
        // 싸움이 시작되면 화친, 동맹, 교역 약속은 모두 깨진다
        for (Treaties.Kind kind : Treaties.Kind.values()) {
            if (kind != Treaties.Kind.MARRIAGE) {
                Treaties.breakOff(defender.server, kind, Signets.groupOf(defender.server, defender), Signets.groupOf(attacker.server, attacker));
            }
        }
        if (rivalry.stake == Rivalry.Stake.GOLD) {
            CourtService.pay(defender, Rivalry.GOLD);
            CourtService.pay(attacker, Rivalry.GOLD);
        }
        rivalry.state = Rivalry.State.WAR;
        rivalry.war.ticks = Life.DAY;
        WorldData.get(defender.server).setDirty();
        String a = PlayerService.nameOf(attacker);
        String b = PlayerService.nameOf(defender);
        Stories.tell(defender.server, "rival_war", a, b);
        both(defender.server, rivalry, Component.translatable("message.colonydynasty.rival_war", a, b).withStyle(ChatFormatting.DARK_RED));
    }

    /** PlayerService.INTERVAL마다 부른다. */
    static void tick(MinecraftServer server) {
        WorldData data = WorldData.get(server);
        long today = Stories.day(server);
        for (Rivalry rivalry : List.copyOf(data.rivalries)) {
            boolean attacker = Nations.king(server, rivalry.attacker);
            boolean defender = Nations.king(server, rivalry.defender);
            if (rivalry.state != Rivalry.State.WAR) {
                if (!attacker || !defender || rivalry.state == Rivalry.State.TRUCE && today >= rivalry.until) {
                    data.rivalries.remove(rivalry);
                    data.setDirty();
                }
                continue;
            }
            if (rivalry.call != null && server.overworld().getGameTime() >= rivalry.call.until()) {
                // 답이 없이 시간이 지나면 걸린 싸움은 없던 일이다. 벌은 없다
                rivalry.call = null;
                data.setDirty();
            }
            if (Realm.online(server, rivalry.attacker) == null || Realm.online(server, rivalry.defender) == null) {
                continue;
            }
            data.setDirty();
            if (!attacker || !defender) {
                // 다스리는 곳을 모두 잃은 쪽이 진다
                conclude(server, rivalry, attacker ? rivalry.attacker : rivalry.defender);
                continue;
            }
            // 싸움이 있는 동안에는 하루 한 번의 숫자 싸움을 쉰다
            if (rivalry.attackerBattle != null || rivalry.defenderBattle != null) {
                continue;
            }
            rivalry.war.ticks -= PlayerService.INTERVAL;
            if (rivalry.war.ticks <= 0) {
                battle(server, rivalry);
            }
        }
    }

    /** 하루의 싸움. */
    public static void battle(MinecraftServer server, Rivalry rivalry) {
        rivalry.war.ticks = Life.DAY;
        War.Clash battle = rivalry.war.fight(Wars.strength(server, rivalry.attacker), Wars.strength(server, rivalry.defender), RANDOM);
        WorldData.get(server).setDirty();
        for (UUID side : List.of(rivalry.attacker, rivalry.defender)) {
            boolean won = battle.won() == side.equals(rivalry.attacker);
            side(server, side, Component.translatable("message.colonydynasty.battle_" + (won ? "won" : "lost"), Realm.nameOfPlayer(server, rivalry.other(side)),
                    String.format("%+d", rivalry.score(side))).withStyle(won ? ChatFormatting.GOLD : ChatFormatting.RED));
        }
        settle(server, rivalry);
    }

    static void settle(MinecraftServer server, Rivalry rivalry) {
        if (rivalry.winner() != null) {
            conclude(server, rivalry, rivalry.winner());
        }
    }

    /** 플레이어가 따르는 왕. 정착지의 왕이면 자기 자신이다. */
    private static UUID lord(ServerPlayer player) {
        if (Nations.king(player.server, player.getUUID())) {
            return player.getUUID();
        }
        IColony home = Citizens.home(player);
        return home == null ? null : Realm.king(home);
    }

    /** 플레이어가 플레이어를 쓰러뜨렸다. 두 나라가 전쟁 중이면 전황이 기운다. */
    public static void onKill(ServerPlayer killer, ServerPlayer victim) {
        UUID winner = lord(killer);
        UUID loser = lord(victim);
        if (winner == null || loser == null || winner.equals(loser)) {
            return;
        }
        WorldData data = WorldData.get(killer.server);
        Rivalry rivalry = between(data, winner, loser);
        long now = killer.server.overworld().getGameTime();
        if (rivalry == null || rivalry.state != Rivalry.State.WAR || now < rivalry.until || Realm.online(killer.server, winner) == null || Realm.online(killer.server, loser) == null) {
            return;
        }
        // 전쟁 중에는 until을 다음 결투를 셀 시각으로 쓴다
        rivalry.until = now + DUEL_WAIT;
        rivalry.tilt(winner, Rivalry.DUEL);
        data.setDirty();
        both(killer.server, rivalry, Component.translatable("message.colonydynasty.duel", PlayerService.nameOf(killer), PlayerService.nameOf(victim)).withStyle(ChatFormatting.GOLD));
        settle(killer.server, rivalry);
    }

    // ---- 싸움 걸기 ----

    /** 플레이어끼리의 싸움이 있으면 그 싸움. 없으면 null. */
    static Battle fightOf(WorldData data, UUID player) {
        Rivalry rivalry = fighting(data, player);
        return rivalry == null ? null : rivalry.battleOf(player);
    }

    /** 이 플레이어가 싸움을 치르고 있는 전쟁. 없으면 null. */
    static Rivalry fighting(WorldData data, UUID player) {
        return data.rivalries.stream().filter(r -> r.battleOf(player) != null).findFirst().orElse(null);
    }

    /** 저장에서 읽은 뒤 두 쪽의 싸움을 서로 잇는다. 짝이 없으면 그대로 두고, 싸움을 처리할 때 치운다. */
    static void link(Rivalry rivalry) {
        Battle attacker = rivalry.attackerBattle;
        Battle defender = rivalry.defenderBattle;
        if (attacker == null || defender == null) {
            return;
        }
        attacker.rival = defender;
        defender.rival = attacker;
        attacker.lord = rivalry.defender;
        defender.lord = rivalry.attacker;
        defender.asked = true;
    }

    /** 응한 사람이 옮겨졌다면 싸움이 끝났을 때 있던 곳으로 돌아가는 글을 준다. */
    static void homeLink(MinecraftServer server, Rivalry rivalry) {
        if (rivalry.home != null) {
            tell(server, rivalry.home.player(), Component.translatable("message.colonydynasty.battle_home").withStyle(style -> style.withColor(ChatFormatting.AQUA)
                    .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/dynasty battle home"))));
        }
    }

    /** 싸움을 건다. 누른 사람이 선 곳이 전장의 중심이 된다. 저장하지 않는 Call에 적고 상대에게 알린다. */
    private static Result rally(ServerPlayer player, UUID other, Rivalry rivalry) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        UUID me = player.getUUID();
        if (rivalry == null || rivalry.state != Rivalry.State.WAR || rivalry.call != null || rivalry.battleOf(me) != null || rivalry.battleOf(other) != null) {
            return Result.fail("not_now");
        }
        if (Realm.online(server, other) == null) {
            return Result.fail("away");
        }
        if (Battles.busy(data, me) || Battles.busy(data, other)) {
            return Result.fail("battle_busy");
        }
        rivalry.call = new Rivalry.Call(me, player.level().dimension().location().toString(), player.getBlockX(), player.getBlockY(), player.getBlockZ(),
                server.overworld().getGameTime() + CALL_TICKS);
        data.setDirty();
        String name = PlayerService.nameOf(player);
        tell(server, other, link(Component.translatable("message.colonydynasty.rally", name)));
        return Result.ok("rallied");
    }

    /** 걸린 싸움에 응한다. 둘 다 접속해 있고, 답하는 사람이 받은 사람이고, 시간이 지나지 않았고, 둘 다 다른 싸움이 없어야 한다. */
    private static Result accept(ServerPlayer player, UUID other, Rivalry rivalry) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        UUID me = player.getUUID();
        Rivalry.Call call = rivalry == null ? null : rivalry.call;
        if (rivalry == null || rivalry.state != Rivalry.State.WAR || call == null || !call.caller().equals(other)
                || server.overworld().getGameTime() >= call.until() || rivalry.battleOf(me) != null) {
            return Result.fail("not_now");
        }
        if (Realm.online(server, other) == null) {
            return Result.fail("away");
        }
        if (Battles.busy(data, me) || Battles.busy(data, other)) {
            return Result.fail("battle_busy");
        }
        Battles.beginRival(server, rivalry, player);
        data.setDirty();
        return Result.ok("rally_accepted");
    }

    /** /dynasty battle home: 응하러 옮겨졌던 사람이 있던 곳으로 돌아간다. 한 번 쓰면 지운다. 싸움 중이면 쓸 수 없다. */
    public static Result home(ServerPlayer player) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        for (Rivalry rivalry : data.rivalries) {
            if (rivalry.home == null || !rivalry.home.player().equals(player.getUUID())) {
                continue;
            }
            if (fightOf(data, player.getUUID()) != null) {
                return Result.fail("battle_busy");
            }
            ServerLevel level = Downing.level(server, rivalry.home.dimension());
            if (level == null) {
                return Result.fail("not_now");
            }
            Rivalry.Home home = rivalry.home;
            rivalry.home = null;
            data.setDirty();
            player.teleportTo(level, home.x() + 0.5, home.y(), home.z() + 0.5, player.getYRot(), player.getXRot());
            return Result.ok("battle_home_back");
        }
        return Result.fail("not_now");
    }

    // ---- 끝 ----

    private static void rest(MinecraftServer server, Rivalry rivalry, int days) {
        // 전투가 있으면 치우고 병사를 돌려보내며, 있던 곳으로 돌아가는 글을 준다
        if (rivalry.attackerBattle != null || rivalry.defenderBattle != null) {
            Battles.dropRival(server, rivalry);
            homeLink(server, rivalry);
        }
        rivalry.call = null;
        rivalry.state = Rivalry.State.TRUCE;
        rivalry.peace = null;
        rivalry.until = Stories.day(server) + days;
        WorldData.get(server).setDirty();
    }

    private static void refund(MinecraftServer server, Rivalry rivalry) {
        if (rivalry.stake == Rivalry.Stake.GOLD) {
            for (UUID side : List.of(rivalry.attacker, rivalry.defender)) {
                Wars.gold(Realm.online(server, side), Rivalry.GOLD);
            }
        }
    }

    /** 전쟁이 끝나고 건 것이 넘어간다. */
    private static void conclude(MinecraftServer server, Rivalry rivalry, UUID winner) {
        ServerPlayer player = Realm.online(server, winner);
        if (player != null && rivalry.stake == Rivalry.Stake.GOLD) {
            Wars.gold(player, 2 * Rivalry.GOLD);
        }
        award(server, rivalry, winner);
        if (player != null) {
            Body.title(player, Component.translatable("message.colonydynasty.victory"), Component.literal(Realm.nameOfPlayer(server, rivalry.other(winner))));
        }
    }

    /** 금괴를 뺀 나머지를 넘기고 위신을 정산한다. */
    public static void award(MinecraftServer server, Rivalry rivalry, UUID winner) {
        WorldData data = WorldData.get(server);
        UUID loser = rivalry.other(winner);
        String won = Realm.nameOfPlayer(server, winner);
        String lost = Realm.nameOfPlayer(server, loser);
        rest(server, rivalry, TRUCE);
        if (rivalry.stake == Rivalry.Stake.LAND && ModConfig.playerKings()) {
            Nations.lands(data, loser).stream().max(Comparator.comparingInt((Land l) -> l.scale.ordinal()).thenComparingDouble(l -> l.people)).ifPresent(land -> {
                land.owner = winner;
                land.taxed = Stories.day(server);
                Wars.unhomage(land);
                Stories.tell(server, "land_won", land.name, won, lost);
            });
        }
        Nation winners = data.nations.get(winner);
        if (rivalry.stake == Rivalry.Stake.NATION && winners != null) {
            Nation fallen = data.nations.remove(loser);
            Nations.colonies(server, loser).forEach(c -> winners.vassals.add(Citizens.key(c)));
            if (Nations.colonies(server, loser).isEmpty()) {
                // 정착지가 없는 왕은 본거지만 남기고 땅을 넘긴다
                Land seat = Nations.seat(data, loser);
                Nations.lands(data, loser).stream().filter(l -> l != seat).forEach(l -> {
                    l.owner = winner;
                    l.taxed = Stories.day(server);
                });
            }
            if (fallen != null) {
                winners.vassals.addAll(fallen.vassals);
                Stories.tell(server, "nation_joined", fallen.name, winners.name);
            }
        }
        prestige(server, winner, true);
        prestige(server, loser, false);
        Stories.tell(server, "rival_won", won, lost);
        both(server, rivalry, Component.translatable("message.colonydynasty.rival_won", won, lost, Component.translatable("stake.colonydynasty." + rivalry.stake.key(), Money.gold(Rivalry.GOLD)))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static void prestige(MinecraftServer server, UUID king, boolean won) {
        DynastyData dynasty = DynastyData.get(server);
        for (IColony colony : Nations.colonies(server, king)) {
            House house = dynasty.state.houseOf(Citizens.key(colony));
            if (house != null) {
                if (won) {
                    DynastyService.addPrestige(colony, dynasty, house, 40);
                } else {
                    DynastyService.lose(colony, dynasty, house, (int) Math.round(house.prestige * ModConfig.rules().crisisLoss() / 2), false);
                }
                Person head = dynasty.state.head(house);
                if (won && head != null) {
                    head.impress(8);
                }
                return;
            }
        }
    }
}
