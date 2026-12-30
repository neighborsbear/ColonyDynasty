package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Nation;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Reform;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** 화폐 개혁. 왕이 다스리는 정착지와 이웃이 모두 왕이 고른 화폐를 쓴다. 사람들은 지닌 돈을 바꿔야 해서 싫어한다. */
public final class Reforms {
    /** 시민과 이웃이 왕을 싫어하게 되는 정도. */
    private static final int ANGER = -4;

    /** 연대기에 적는 화폐의 이름 앞에 붙는 말. */
    static final String CURRENCY = "currency.colonydynasty.";

    private Reforms() {
    }

    /** 이 왕이 정한 화폐. 정하지 않았거나 이제 없는 화폐면 null. */
    static Money.Currency coin(MinecraftServer server, UUID king) {
        Reform reform = king == null || !ModConfig.reforms() ? null : WorldData.get(server).reforms.get(king);
        return reform == null || reform.coin().isEmpty() ? null : Money.coins().stream().filter(money -> money.name().equals(reform.coin())).findFirst().orElse(null);
    }

    static Money.Currency coin(MinecraftServer server, Land land) {
        return land.tributary || land.ruined ? null : coin(server, land.owner);
    }

    /** 정착지의 화폐. 왕이 정하지 않았으면 그 정착지가 따르는 국가의 화폐다. */
    static Money.Currency coin(MinecraftServer server, IColony colony) {
        Money.Currency own = coin(server, Realm.king(colony));
        Nation nation = own == null ? Nations.of(WorldData.get(server), colony) : null;
        return nation == null ? own : coin(server, nation.owner);
    }

    /** 아이템의 이름. */
    static String key(Money.Kind kind) {
        return BuiltInRegistries.ITEM.getKey(kind.item()).toString();
    }

    static int cost(ServerPlayer player) {
        return Reform.cost(Nations.holdings(player.server, player.getUUID()));
    }

    /** 지금 개혁할 수 없는 이유. 할 수 있으면 null. */
    static Component why(ServerPlayer player) {
        Reform last = WorldData.get(player.server).reforms.get(player.getUUID());
        long wait = last == null ? 0 : last.day() + Reform.WAIT - Stories.day(player.server);
        return wait > 0 ? Act.why("reform_wait", wait) : CourtService.gold(player) < cost(player) ? Act.why("gold", Money.gold(cost(player))) : null;
    }

    /** @param money 새 화폐. null이면 지역의 화폐로 돌아간다 */
    static Result reform(ServerPlayer player, Money.Currency money) {
        MinecraftServer server = player.server;
        UUID me = player.getUUID();
        Money.Currency now = coin(server, me);
        if (!ModConfig.reforms() || !Nations.king(server, me) || why(player) != null || (money == null ? now == null : money.equals(now))) {
            return Result.fail("not_now");
        }
        WorldData data = WorldData.get(server);
        CourtService.pay(player, cost(player));
        data.reforms.put(me, new Reform(money == null ? "" : money.name(), Stories.day(server)));
        DynastyData dynasty = DynastyData.get(server);
        Person king = SocialService.personOf(dynasty, player);
        for (IColony colony : Nations.colonies(server, me)) {
            colony.getCitizenManager().getCitizens().stream().filter(c -> !c.isChild()).map(c -> Citizens.person(dynasty, c)).filter(p -> !p.id.equals(king.id))
                    .forEach(p -> SocialService.bond(dynasty, king, p).change(ANGER, "reason.colonydynasty.reform"));
        }
        Nations.lands(data, me).forEach(land -> land.relation(me).change(ANGER));
        dynasty.setDirty();
        data.setDirty();
        String name = PlayerService.nameOf(player);
        String story = money == null ? "reform_end" : "reform";
        Stories.tell(server, story, name, money == null ? "" : CURRENCY + money.name());
        Component news = Component.translatable("story.colonydynasty." + story, name, money == null ? "" : money.label()).withStyle(ChatFormatting.GOLD);
        server.getPlayerList().getPlayers().forEach(p -> p.sendSystemMessage(news));
        return Result.ok("done");
    }
}
