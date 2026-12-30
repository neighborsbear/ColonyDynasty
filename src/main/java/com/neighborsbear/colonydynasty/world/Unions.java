package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Courtship;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.Person;

import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModItems;
import com.neighborsbear.colonydynasty.platform.StackData;
import com.neighborsbear.colonydynasty.world.DynastyData.Pregnancy;
import com.neighborsbear.colonydynasty.world.DynastyData.Role;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 플레이어끼리의 혼인과 출산. 세계 화면에서 한다. 한쪽이 청혼하고 다른 쪽이 받아들여야 한다. 왕이 아니어도, 배우자가 있어도 되고
 * 성별, 호감도, 어른끼리의 나이 차이로 막지 않는다. 아이와 직계의 혼인은 없다. */
public final class Unions {
    private Unions() {
    }

    /** 지금 혼인할 수 없는 이유의 키. 할 수 있으면 null. */
    static String obstacle(DynastyData dynasty, ServerPlayer player, UUID other) {
        Person me = SocialService.personOf(dynasty, player);
        Person them = dynasty.played(other);
        if (them == null) {
            return "no_person";
        }
        if (me == them || !me.alive || !them.alive) {
            return "dead_one";
        }
        if (!me.adult || !them.adult) {
            return "not_adults";
        }
        if (dynasty.state.direct(me, them)) {
            return "direct_kin";
        }
        return me.spouses.contains(them.id) ? "already_spouse" : null;
    }

    /** kind(wed, date, engage)를 지금 할 수 없는 이유의 키. 할 수 있으면 null. 사귀기와 약혼은 나이와 상관없다. */
    static String kindObstacle(DynastyData dynasty, ServerPlayer player, UUID other, String kind) {
        if (kind.equals("wed")) {
            return obstacle(dynasty, player, other);
        }
        Person me = SocialService.personOf(dynasty, player);
        Person them = dynasty.played(other);
        if (them == null) {
            return "no_person";
        }
        if (me == them || !me.alive || !them.alive) {
            return "dead_one";
        }
        if (dynasty.state.direct(me, them)) {
            return "direct_kin";
        }
        if (kind.equals("date")) {
            return Courtship.dating(me, them) ? "not_now" : Courtship.canDate(me, them, false) ? null : "already_spouse";
        }
        if (!Courtship.minors(me, them)) {
            return "need_minor";
        }
        return Courtship.canEngage(me, them, false) ? null : "not_now";
    }

    /** 배우자끼리 아이를 낳을 수 없는 이유의 키. 낳을 수 있으면 null. */
    static String childObstacle(ServerPlayer player, DynastyData dynasty, Person me, Person them) {
        if (!me.adult || !them.adult) {
            return "not_adults";
        }
        if (me.female == them.female) {
            return "same_sex";
        }
        // 같은 두 사람 사이의 임신만 막는다. 다른 배우자와의 임신은 따로 간다
        if (dynasty.pregnancies.stream().anyMatch(p -> p.player().equals(me.id) && p.spouse().equals(them.id)
                || p.player().equals(them.id) && p.spouse().equals(me.id))) {
            return "expecting";
        }
        Person mother = me.female ? me : them;
        Map.Entry<UUID, Role> role = dynasty.roleOf(mother);
        if (role != null && role.getValue().nextChild > player.server.overworld().getGameTime()) {
            return "too_soon";
        }
        return SocialService.infertile(dynasty, me) || SocialService.infertile(dynasty, them) ? "infertile" : null;
    }

    public static List<Act> acts(ServerPlayer player, UUID other) {
        DynastyData dynasty = DynastyData.get(player.server);
        String why = obstacle(dynasty, player, other);
        List<Act> acts = new ArrayList<>();
        Person me = SocialService.personOf(dynasty, player);
        Person them = dynasty.played(other);
        // 혼인은 어른끼리만 나온다. 사귀기와 약혼은 나이와 상관없고, 부모와 자식처럼 곧장 이어진 사이만 빼고 나온다
        boolean adults = me.adult && them != null && them.adult && !dynasty.state.direct(me, them);
        if (them != null && !dynasty.state.direct(me, them)) {
            WorldData data = WorldData.get(player.server);
            WorldData.Proposal incoming = proposal(data, them, me);
            if (incoming != null) {
                String kind = incoming.kind();
                String reason = kind.equals("wed") ? why : kindObstacle(dynasty, player, other, kind);
                Component no = reason == null ? null : Act.why(reason);
                acts.add(kind.equals("wed") ? Act.grave("wed_accept", no) : Act.of(kind + "_accept", no));
                acts.add(Act.of("wed_refuse", null));
            } else if (proposal(data, me, them) != null) {
                acts.add(Act.of("wed_withdraw", null));
            } else {
                if (adults) {
                    Component no = why == null ? null : Act.why(why);
                    acts.add(Act.of("wed_ask", no != null ? no : Act.need(!contractOf(player).isEmpty(), "contract")));
                }
                String dating = kindObstacle(dynasty, player, other, "date");
                acts.add(Act.of("date_ask", dating == null ? null : Act.why(dating)));
                String engaging = kindObstacle(dynasty, player, other, "engage");
                acts.add(Act.of("engage_ask", engaging == null ? null : Act.why(engaging)));
            }
        }
        ServerPlayer near = Realm.online(player.server, other);
        if (near != null && them != null && dynasty.state.raised(me, them) && Cradles.small(me)) {
            acts.add(Act.of("held", Cradles.reach(near, player)));
        }
        if (near != null && them != null && dynasty.state.raised(them, me) && Cradles.small(them)) {
            acts.add(Act.of("lift", Cradles.reach(player, near)));
        }
        if (adults && me.spouses.contains(them.id)) {
            String childWhy = childObstacle(player, dynasty, me, them);
            acts.add(Act.of("child", childWhy == null ? null : Act.why(childWhy)));
        }
        return acts;
    }

    /** 플레이어가 플레이어를 안는다. held면 내가 안기고, 아니면 내가 안는다. */
    static Result lift(ServerPlayer player, UUID other, boolean held) {
        ServerPlayer them = Realm.online(player.server, other);
        if (them == null) {
            return Result.fail("not_now");
        }
        Cradles.lift(held ? them : player, held ? player : them);
        return Result.ok("done");
    }

    /** 나에게 와 있는 제안의 종류(wed, date, engage). 없으면 빈 글. */
    static String incomingKind(ServerPlayer player, UUID other) {
        DynastyData dynasty = DynastyData.get(player.server);
        WorldData.Proposal proposal = proposal(WorldData.get(player.server), dynasty.played(other), dynasty.played(player.getUUID()));
        return proposal == null ? "" : proposal.kind();
    }

    /** from이 to에게 한 청혼이 답을 기다리는지. */
    static boolean asked(WorldData data, Person from, Person to) {
        return proposal(data, from, to) != null;
    }

    private static WorldData.Proposal proposal(WorldData data, Person from, Person to) {
        if (from == null || to == null) {
            return null;
        }
        return data.proposals.stream().filter(p -> p.from().equals(from.id) && p.to().equals(to.id)).findFirst().orElse(null);
    }

    /** 답을 기다리는 청혼이 이 플레이어에게 와 있는지. */
    static boolean waiting(ServerPlayer player, UUID other) {
        DynastyData dynasty = DynastyData.get(player.server);
        return asked(WorldData.get(player.server), dynasty.played(other), dynasty.played(player.getUUID()));
    }

    /** 청혼하기, 거두기, 받아들이기, 거절하기. 청혼하는 쪽은 계약서를 맡기고, 혼인은 받아들일 때만 이루어진다. 거두거나 거절하면 계약서를 돌려준다. */
    static Result act(ServerPlayer player, UUID other, String act) {
        DynastyData dynasty = DynastyData.get(player.server);
        WorldData data = WorldData.get(player.server);
        Person me = SocialService.personOf(dynasty, player);
        Person them = dynasty.played(other);
        // 청혼할 때와 받아들일 때 모두 다시 본다. 그사이에 삶이 바뀌었을 수 있다
        String why = obstacle(dynasty, player, other);
        WorldData.Proposal mine = proposal(data, me, them);
        WorldData.Proposal theirs = proposal(data, them, me);
        switch (act) {
            case "date_ask", "engage_ask" -> {
                String kind = act.substring(0, act.indexOf('_'));
                if (mine != null || theirs != null) {
                    return Result.fail("not_now");
                }
                String reason = kindObstacle(dynasty, player, other, kind);
                if (reason != null) {
                    return new Result(false, Act.why(reason).copy().withStyle(ChatFormatting.RED));
                }
                data.proposals.add(new WorldData.Proposal(player.getUUID(), me.id, them.id, new CompoundTag(), kind));
                data.setDirty();
                tell(player.server, other, Component.translatable("message.colonydynasty.suitor_" + kind, me.name, them.name).withStyle(ChatFormatting.LIGHT_PURPLE));
                return Result.ok(kind + "_asked", them.name);
            }
            case "wed_ask" -> {
                if (why != null) {
                    return new Result(false, Act.why(why).copy().withStyle(ChatFormatting.RED));
                }
                if (mine != null || theirs != null) {
                    return Result.fail("not_now");
                }
                ItemStack paper = contractOf(player);
                if (paper.isEmpty()) {
                    return new Result(false, Act.why("contract").copy().withStyle(ChatFormatting.RED));
                }
                CompoundTag kept = StackData.save(player.server.registryAccess(), paper.split(1));
                data.proposals.add(new WorldData.Proposal(player.getUUID(), me.id, them.id, kept));
                data.setDirty();
                tell(player.server, other, ask(me));
                return Result.ok("wed_asked", them.name);
            }
            case "wed_withdraw" -> {
                if (mine == null) {
                    return Result.fail("not_now");
                }
                data.proposals.remove(mine);
                data.setDirty();
                refund(player.server, mine);
                return Result.ok("done");
            }
            case "wed_refuse" -> {
                if (theirs == null) {
                    return Result.fail("not_now");
                }
                data.proposals.remove(theirs);
                data.setDirty();
                refund(player.server, theirs);
                tell(player.server, other, Component.translatable("message.colonydynasty.wed_refused", me.name).withStyle(ChatFormatting.GRAY));
                return Result.ok("done");
            }
            default -> {
                if (theirs == null) {
                    return Result.fail("not_now");
                }
                String reason = kindObstacle(dynasty, player, other, theirs.kind());
                if (reason != null) {
                    return new Result(false, Act.why(reason).copy().withStyle(ChatFormatting.RED));
                }
                data.proposals.remove(theirs);
                data.setDirty();
                if (theirs.kind().equals("date")) {
                    dynasty.state.date(them, me);
                    dynasty.setDirty();
                    return Result.ok("date_done", them.name, me.name);
                }
                if (theirs.kind().equals("engage")) {
                    dynasty.state.engage(them, me);
                    dynasty.setDirty();
                    return Result.ok("engage_done", them.name, me.name);
                }
                return marry(player, other, dynasty, me, them);
            }
        }
    }

    /** 신청한 쪽의 계약서. 있으면 그 스택을 돌려주고 없으면 빈 스택이다. 시험용 창조 모드는 새 계약서를 준다. */
    private static ItemStack contractOf(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.CONTRACT.get())) {
                return stack;
            }
        }
        return player.getAbilities().instabuild ? new ItemStack(ModItems.CONTRACT.get()) : ItemStack.EMPTY;
    }

    /** 계약서를 신청한 사람에게 돌려준다. 접속해 있으면 손에 주고, 아니면 다음 접속 때 건넨다. */
    private static void refund(MinecraftServer server, WorldData.Proposal proposal) {
        // 사귀기와 약혼은 계약서를 맡기지 않는다
        if (!proposal.kind().equals("wed")) {
            return;
        }
        ServerPlayer online = Realm.online(server, proposal.owner());
        if (online != null) {
            Treaties.give(online, StackData.load(server.registryAccess(), proposal.contract()));
            return;
        }
        Person now = DynastyData.get(server).played(proposal.owner());
        WorldData data = WorldData.get(server);
        data.papers.add(new WorldData.DuePaper(now == null ? proposal.from() : now.id, proposal.contract()));
        data.setDirty();
    }

    /** 내가 한 청혼 가운데 어느 한쪽이 죽거나 다른 삶으로 옮겨 답을 들을 수 없게 된 것을 거두고 계약서를 돌려준다. */
    static void tidy(ServerPlayer player) {
        WorldData data = WorldData.get(player.server);
        DynastyData dynasty = DynastyData.get(player.server);
        for (WorldData.Proposal proposal : List.copyOf(data.proposals)) {
            if (proposal.owner().equals(player.getUUID()) && !(living(dynasty, proposal.from()) && living(dynasty, proposal.to()))) {
                data.proposals.remove(proposal);
                data.setDirty();
                refund(player.server, proposal);
            }
        }
    }

    private static boolean living(DynastyData dynasty, UUID id) {
        Person person = dynasty.state.person(id);
        return person != null && person.alive && dynasty.roleOf(person) != null;
    }

    /** 접속한 플레이어에게 답하지 않은 청혼을 알린다. */
    public static void remind(ServerPlayer player) {
        DynastyData dynasty = DynastyData.get(player.server);
        Person me = dynasty.played(player.getUUID());
        if (me == null) {
            return;
        }
        WorldData.get(player.server).proposals.stream().filter(p -> p.to().equals(me.id)).forEach(p -> {
            Person from = dynasty.state.person(p.from());
            if (from != null && from.alive) {
                player.sendSystemMessage(p.kind().equals("wed") ? ask(from)
                        : Rivals.link(Component.translatable("message.colonydynasty.suitor_" + p.kind(), from.name, me.name)));
            }
        });
    }

    private static Component ask(Person from) {
        return Rivals.link(Component.translatable("message.colonydynasty.wed_ask", from.name));
    }

    private static void tell(MinecraftServer server, UUID player, Component message) {
        ServerPlayer online = Realm.online(server, player);
        if (online != null) {
            online.sendSystemMessage(Whereabouts.link(DynastyData.get(server), null, message));
        }
    }

    private static Result marry(ServerPlayer player, UUID other, DynastyData dynasty, Person me, Person them) {
        me.spouses.add(them.id);
        them.spouses.add(me.id);
        dynasty.state.noteAgain(me, them);
        dynasty.state.noteAgain(them, me);
        dynasty.setDirty();
        // 청혼한 사람이 접속해 있으면 그 사람에게도 알린다
        tell(player.server, other, Component.translatable("message.colonydynasty.married", me.name, them.name).withStyle(ChatFormatting.LIGHT_PURPLE));
        CourtService.happened(dynasty, Citizens.home(player), CourtEvent.WEDDING, me, them);
        return Result.ok("married", me.name, them.name);
    }

    /** 배우자와 아이를 가진다. 임신 기간이 지나면 정착지 없이 태어난다. */
    static Result child(ServerPlayer player, UUID other) {
        DynastyData dynasty = DynastyData.get(player.server);
        Person me = SocialService.personOf(dynasty, player);
        Person them = dynasty.played(other);
        if (them == null || !me.spouses.contains(them.id)) {
            return new Result(false, Act.why("not_spouse").copy().withStyle(ChatFormatting.RED));
        }
        String why = childObstacle(player, dynasty, me, them);
        if (why != null) {
            return new Result(false, Act.why(why).copy().withStyle(ChatFormatting.RED));
        }
        Person mother = me.female ? me : them;
        Person father = mother == me ? them : me;
        long due = player.server.overworld().getGameTime() + ModConfig.pregnancyDays() * Life.DAY;
        dynasty.pregnancies.add(new Pregnancy(mother.id, father.id, due));
        dynasty.setDirty();
        return Result.ok("child_expected", mother.name, father.name);
    }
}
