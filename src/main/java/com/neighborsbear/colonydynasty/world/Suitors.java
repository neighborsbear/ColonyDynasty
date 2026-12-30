package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.Courtship;
import com.neighborsbear.colonydynasty.core.Faction;
import com.neighborsbear.colonydynasty.core.Kin;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * 이웃이 플레이어와 그 아이에게 먼저 건네는 사귀자, 약혼, 청혼과, 이웃의 아이들끼리 정해지는 약혼.
 * 제안은 하루에 한 번씩 정해지고, 답하지 않으면 {@link #DAYS}일 뒤 사라진다. 접속해 있으면 채팅에서 누르고, 아니면 "/dynasty offers"로 본다.
 */
public final class Suitors {
    /** 하루에 한 사람이 제안할 가능성은 1/CHANCE다. */
    private static final int CHANCE = 4;
    /** 답하지 않은 제안이 사라지기까지의 날. */
    private static final int DAYS = 6;
    /** 한 플레이어에게 답을 기다리는 제안의 최대 수. */
    private static final int MAX = 3;
    /** 아이에게 하는 제안은 이웃의 마음(친밀도)으로 정한다. 사귀자와 약혼의 기준. */
    private static final int KID_DATE = 35;
    private static final int KID_ENGAGE = 50;
    private static final Random RANDOM = new Random();

    private Suitors() {
    }

    /** 제안을 기다리는 한 쌍. from이 to에게 kind를 건다. */
    private record Candidate(Person from, Person to, String kind) {
    }

    /** 하루에 한 번. 기한이 지난 제안을 지우고, 새 제안을 정하고, 이웃의 아이들끼리 약혼을 정한다. */
    public static void newDay(MinecraftServer server) {
        DynastyData dynasty = DynastyData.get(server);
        WorldData data = WorldData.get(server);
        long now = server.overworld().getGameTime();
        data.offers.removeIf(offer -> now - offer.day() >= DAYS * Life.DAY);
        for (UUID owner : List.copyOf(dynasty.roles.keySet())) {
            Person me = dynasty.played(owner);
            if (me != null && me.alive) {
                offer(server, dynasty, data, owner, me, now);
            }
        }
        matchChildren(dynasty);
        data.setDirty();
    }

    /** 플레이어 한 사람에게 제안 하나를 건넨다. 나와 내 아이 가운데 하나를 고른다. */
    private static void offer(MinecraftServer server, DynastyData dynasty, WorldData data, UUID owner, Person me, long now) {
        if (data.offers.stream().filter(offer -> offer.owner().equals(owner)).count() >= MAX) {
            return;
        }
        List<Candidate> options = new ArrayList<>();
        List<Person> known = known(dynasty, me);
        for (Person x : known) {
            options.addAll(kinds(dynasty, x, me, SocialService.opinion(dynasty, me, x), false));
        }
        for (Person kid : dynasty.state.childrenOf(me.id)) {
            if (!kid.alive) {
                continue;
            }
            for (Person x : known) {
                options.addAll(kinds(dynasty, x, kid, Faction.affinity(x, kid), true));
            }
        }
        Collections.shuffle(options, RANDOM);
        for (Candidate option : options) {
            if (RANDOM.nextInt(CHANCE) != 0 || data.offers.stream().anyMatch(o -> o.from().equals(option.from().id) && o.to().equals(option.to().id))) {
                continue;
            }
            data.offers.add(new WorldData.Offer(owner, option.from().id, option.to().id, option.kind(), now));
            notify(server, owner, option);
            return;
        }
    }

    /** 플레이어가 아는 이웃(살아 있는 시민)들. */
    private static List<Person> known(DynastyData dynasty, Person me) {
        List<Person> known = new ArrayList<>();
        for (UUID id : dynasty.bonds.getOrDefault(me.id, Map.of()).keySet()) {
            Person x = dynasty.state.person(id);
            if (x != null && x.alive && !x.player && !isPlayers(dynasty, x)) {
                known.add(x);
            }
        }
        return known;
    }

    /** x가 target에게 걸 수 있는 제안. 아이에게는 친밀도(kid)로, 플레이어에게는 호감도로 정한다. */
    private static List<Candidate> kinds(DynastyData dynasty, Person x, Person target, int feel, boolean kid) {
        boolean direct = dynasty.state.direct(x, target);
        if (direct) {
            return List.of();
        }
        int aversion = Kin.aversion(dynasty.state.closeness(x, target), ModConfig.kinAversion());
        List<Candidate> list = new ArrayList<>();
        if (Courtship.canDate(x, target, false) && !Courtship.dating(x, target) && feel >= (kid ? KID_DATE : Bond.FLIRT)) {
            list.add(new Candidate(x, target, "date"));
        }
        if (Courtship.canEngage(x, target, false) && feel >= (kid ? KID_ENGAGE : Bond.ENGAGE) + aversion) {
            list.add(new Candidate(x, target, "engage"));
        }
        if (Courtship.canMarry(x, target, false) && feel >= Bond.PROPOSE + aversion) {
            list.add(new Candidate(x, target, "wed"));
        }
        return list;
    }

    private static boolean isPlayers(DynastyData dynasty, Person person) {
        return dynasty.roles.values().stream().anyMatch(role -> person.id.equals(role.person));
    }

    /** 이웃의 아이들끼리, 서로 마음이 깊으면 약혼한다. 플레이어의 아이는 빼고 플레이어가 제안한다. */
    private static void matchChildren(DynastyData dynasty) {
        Set<UUID> playing = new HashSet<>();
        dynasty.roles.values().forEach(role -> playing.add(role.person));
        List<Person> live = dynasty.state.people().stream().filter(p -> p.alive && !p.player && p.colony != null && !playing.contains(p.id)
                && p.parents().map(dynasty.state::person).noneMatch(parent -> parent != null && playing.contains(parent.id))).toList();
        for (Person child : live) {
            if (child.adult || child.betrothed != null) {
                continue;
            }
            for (Person other : live) {
                if (other == child || other.betrothed != null || Faction.affinity(child, other) < KID_ENGAGE || Faction.affinity(other, child) < KID_ENGAGE) {
                    continue;
                }
                if (Courtship.canEngage(child, other, dynasty.state.direct(child, other)) && RANDOM.nextInt(CHANCE) == 0) {
                    dynasty.state.engage(child, other);
                    break;
                }
            }
        }
    }

    /** 접속한 플레이어에게 채팅으로 알린다. 누르면 받아들이거나 거절한다. */
    private static void notify(MinecraftServer server, UUID owner, Candidate option) {
        ServerPlayer online = Realm.online(server, owner);
        if (online == null) {
            return;
        }
        String ids = option.from().id + " " + option.to().id;
        online.sendSystemMessage(Whereabouts.link(DynastyData.get(server), null, Component.translatable("message.colonydynasty.suitor_" + option.kind(), option.from().name, option.to().name)
                .append(answer(ids, "yes")).append(answer(ids, "no"))));
    }

    private static Component answer(String ids, String yes) {
        boolean accept = yes.equals("yes");
        return Component.literal(" ").append(Component.translatable("message.colonydynasty.suitor_" + yes).withStyle(style -> style
                .withColor(accept ? ChatFormatting.GREEN : ChatFormatting.GRAY)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/dynasty offer " + ids + " " + yes))));
    }

    /** 제안에 답한다. 받아들이면 그사이 바뀐 것이 없는지 다시 본다. 거절하면 이웃의 마음이 조금 떨어진다. */
    public static Result answer(ServerPlayer player, UUID from, UUID to, boolean yes) {
        DynastyData dynasty = DynastyData.get(player.server);
        WorldData data = WorldData.get(player.server);
        WorldData.Offer offer = data.offers.stream().filter(o -> o.owner().equals(player.getUUID()) && o.from().equals(from) && o.to().equals(to))
                .findFirst().orElse(null);
        if (offer == null) {
            return Result.fail("not_now");
        }
        data.offers.remove(offer);
        data.setDirty();
        Person x = dynasty.state.person(from);
        Person t = dynasty.state.person(to);
        Person me = dynasty.played(player.getUUID());
        if (x == null || t == null || !x.alive || !t.alive) {
            return Result.fail("dead_one");
        }
        if (!yes) {
            if (me != null) {
                SocialService.bond(dynasty, me, x).change(-3, "reason.colonydynasty.suitor");
            }
            return Result.ok("done");
        }
        boolean direct = dynasty.state.direct(x, t);
        switch (offer.kind()) {
            case "date" -> {
                if (!Courtship.canDate(x, t, direct) || Courtship.dating(x, t)) {
                    return Result.fail("not_now");
                }
                dynasty.state.date(x, t);
            }
            case "engage" -> {
                if (!Courtship.canEngage(x, t, direct)) {
                    return Result.fail("not_now");
                }
                dynasty.state.engage(x, t);
            }
            default -> {
                if (!Courtship.canMarry(x, t, direct)) {
                    return Result.fail("not_now");
                }
                SocialService.wed(dynasty, t, x);
            }
        }
        dynasty.setDirty();
        return Result.ok(offer.kind() + "_done", x.name, t.name);
    }

    /** 제안 목록. 명령어 "/dynasty offers"로 본다. */
    public static List<Component> list(ServerPlayer player) {
        DynastyData dynasty = DynastyData.get(player.server);
        List<Component> lines = new ArrayList<>();
        for (WorldData.Offer offer : WorldData.get(player.server).offers) {
            if (!offer.owner().equals(player.getUUID())) {
                continue;
            }
            Person x = dynasty.state.person(offer.from());
            Person t = dynasty.state.person(offer.to());
            if (x == null || t == null) {
                continue;
            }
            lines.add(Component.translatable("message.colonydynasty.suitor_" + offer.kind(), x.name, t.name)
                    .append(answer(offer.from() + " " + offer.to(), "yes")).append(answer(offer.from() + " " + offer.to(), "no")));
        }
        return lines;
    }
}
