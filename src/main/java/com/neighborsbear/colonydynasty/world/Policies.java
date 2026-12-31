package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.core.Conscription;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Law;
import com.neighborsbear.colonydynasty.core.Levy;
import com.neighborsbear.colonydynasty.core.Policy;
import com.neighborsbear.colonydynasty.platform.Ids;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** 제도 탭: 병역, 세금, 계승법을 바꾼다. 다스리는 사람만 바꾸고, 바꾼 뒤 3일이 지나야 다시 바꾼다. */
public final class Policies {
    /** 병역 제도와 세금의 이름 앞에 붙는 말. 연대기와 글에서 보는 사람의 언어로 바뀐다. */
    static final String NAME = "conscript.colonydynasty.";
    /** 연구 효과의 이름. 모병제와 세금 장부. */
    static final String VOLUNTEERS = "volunteers";
    static final String LEDGERS = "ledgers";

    private Policies() {
    }

    /** 연구가 끝난 정착지가 하나라도 있는지. 다스리는 정착지마다 따로 본다. */
    static boolean researched(MinecraftServer server, UUID player, String name) {
        ResourceLocation effect = Ids.of("colonydynasty", "effects/" + name);
        return Nations.colonies(server, player).stream().map(IColony::getResearchManager)
                .anyMatch(manager -> manager.getResearchEffects().getEffectStrength(effect) > 0);
    }

    /** 이 플레이어가 이끄는 가문 가운데 첫 번째. 왕이면 왕조, 귀족이면 자기 가문이다. 없으면 null. */
    static House house(ServerPlayer player) {
        DynastyData data = DynastyData.get(player.server);
        for (IColony colony : Nations.colonies(player.server, player.getUUID())) {
            House house = Realm.led(data, player, colony);
            if (house != null) {
                return house;
            }
        }
        return null;
    }

    /** 병역을 지금 바꿀 수 없는 까닭. 바꿀 수 있으면 null. */
    static Component conscriptWhy(ServerPlayer player, Conscription next) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        UUID me = player.getUUID();
        Policy policy = data.policy(me);
        long today = Stories.day(server);
        if (next == policy.conscription()) {
            return Act.why("law_same");
        }
        if (Battles.busy(data, me)) {
            return Act.why("law_battle");
        }
        if (!Policy.ready(policy.conscriptDay(), today)) {
            return Act.why("law_wait", Policy.left(policy.conscriptDay(), today));
        }
        return next == Conscription.VOLUNTEER && !researched(server, me, VOLUNTEERS) ? Act.why("law_volunteers") : null;
    }

    /** 세금을 지금 바꿀 수 없는 까닭. 바꿀 수 있으면 null. */
    static Component taxWhy(ServerPlayer player, Levy next) {
        MinecraftServer server = player.server;
        UUID me = player.getUUID();
        Policy policy = WorldData.get(server).policy(me);
        long today = Stories.day(server);
        if (next == policy.tax()) {
            return Act.why("law_same");
        }
        if (!Policy.ready(policy.taxDay(), today)) {
            return Act.why("law_wait", Policy.left(policy.taxDay(), today));
        }
        return next != Levy.NORMAL && !researched(server, me, LEDGERS) ? Act.why("law_ledgers") : null;
    }

    /** 계승법을 지금 바꿀 수 없는 까닭. 바꿀 수 있으면 null. */
    static Component lawWhy(ServerPlayer player, House house, Law next) {
        MinecraftServer server = player.server;
        Policy policy = WorldData.get(server).policy(player.getUUID());
        long today = Stories.day(server);
        if (house == null) {
            return Act.why("law_house");
        }
        if (next == house.law) {
            return Act.why("law_same");
        }
        return Policy.ready(policy.lawDay(), today) ? null : Act.why("law_wait", Policy.left(policy.lawDay(), today));
    }

    /** 병역을 바꾼다. 바꾸면 연대기에 남긴다. */
    static Result conscript(ServerPlayer player, Conscription next) {
        Component why = conscriptWhy(player, next);
        if (why != null || !Nations.king(player.server, player.getUUID())) {
            return new Result(false, (why == null ? Component.translatable("message.colonydynasty.not_now") : why).copy().withStyle(ChatFormatting.RED));
        }
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        UUID me = player.getUUID();
        long today = Stories.day(server);
        data.policies.put(me, data.policy(me).withConscription(next, today));
        data.setDirty();
        Stories.tell(server, "conscription", PlayerService.nameOf(player), NAME + next.key());
        return Result.ok("law_conscript", Component.translatable(NAME + next.key()));
    }

    /** 세금의 세기를 바꾼다. */
    static Result tax(ServerPlayer player, Levy next) {
        Component why = taxWhy(player, next);
        if (why != null || !Nations.king(player.server, player.getUUID())) {
            return new Result(false, (why == null ? Component.translatable("message.colonydynasty.not_now") : why).copy().withStyle(ChatFormatting.RED));
        }
        WorldData data = WorldData.get(player.server);
        UUID me = player.getUUID();
        data.policies.put(me, data.policy(me).withTax(next, Stories.day(player.server)));
        data.setDirty();
        return Result.ok("law_tax", Component.translatable("levy.colonydynasty." + next.key()));
    }

    /** 가문의 계승법을 바꾼다. 가주나 왕인 집안의 것만 바꾼다. 규칙은 그대로 쓴다. */
    static Result inherit(ServerPlayer player, Law next) {
        House house = house(player);
        Component why = lawWhy(player, house, next);
        if (why != null) {
            return new Result(false, why.copy().withStyle(ChatFormatting.RED));
        }
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        UUID me = player.getUUID();
        house.law = next;
        data.policies.put(me, data.policy(me).withLaw(Stories.day(server)));
        data.setDirty();
        DynastyData.get(server).setDirty();
        return Result.ok("law_inherit", Component.translatable("law.colonydynasty." + next.key()));
    }

    /** 화면의 단추 하나. 이름은 conscript_, tax_, inherit_ 뒤에 제도의 키가 온다. */
    static Result act(ServerPlayer player, String act) {
        if (act.startsWith("conscript_")) {
            return conscript(player, Conscription.byKey(act.substring("conscript_".length())));
        }
        if (act.startsWith("tax_")) {
            return tax(player, Levy.byKey(act.substring("tax_".length())));
        }
        if (act.startsWith("inherit_")) {
            return inherit(player, Law.byKey(act.substring("inherit_".length())));
        }
        return Result.fail("not_now");
    }
}
