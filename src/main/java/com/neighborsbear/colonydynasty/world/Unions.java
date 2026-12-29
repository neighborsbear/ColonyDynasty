package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.world.DynastyData.Pregnancy;
import com.neighborsbear.colonydynasty.world.DynastyData.Role;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 플레이어끼리의 혼인과 출산. 세계 화면에서 한다. 왕이 아니어도, 배우자가 있어도, 중혼도 된다. 혈연, 나이, 호감도로 막지 않는다. */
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
        return me.spouses.contains(them.id) ? "already_spouse" : null;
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
        // 어느 한쪽이라도 아이면 혼인 이야기는 나오지 않는다
        boolean adults = me.adult && them != null && them.adult;
        if (adults) {
            acts.add(Act.grave("marry", why == null ? null : Act.why(why)));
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

    static Result marry(ServerPlayer player, UUID other) {
        DynastyData dynasty = DynastyData.get(player.server);
        String why = obstacle(dynasty, player, other);
        if (why != null) {
            return new Result(false, Act.why(why).copy().withStyle(ChatFormatting.RED));
        }
        Person me = SocialService.personOf(dynasty, player);
        Person them = dynasty.played(other);
        me.spouses.add(them.id);
        them.spouses.add(me.id);
        dynasty.state.noteAgain(me, them);
        dynasty.state.noteAgain(them, me);
        dynasty.setDirty();
        // 배우자가 접속해 있으면 그 사람에게도 알린다
        ServerPlayer spouse = Realm.online(player.server, other);
        if (spouse != null) {
            spouse.sendSystemMessage(Component.translatable("message.colonydynasty.married", me.name, them.name).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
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
