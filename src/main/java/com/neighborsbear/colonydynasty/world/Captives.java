package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.War;
import com.neighborsbear.colonydynasty.core.Captive;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/** 전투에서 잡힌 이웃의 병사와 통치자. 이웃에게 몸값을 받고 돌려보내거나 그냥 풀어 준다. */
public final class Captives {
    /** 병사 한 명의 몸값과 통치자의 몸값(금). 사람마다 이웃의 돈에 따라 더한다. */
    static final int SOLDIER = 6;
    static final int RULER = 40;
    /** 그냥 풀어 줄 때 이웃의 호감이 오르는 만큼. */
    static final int MOOD_SOLDIER = 5;
    static final int MOOD_RULER = 20;

    private Captives() {
    }

    /** 포박된 적을 포로로 잡는다. 통치자면 전쟁 점수를 더 얻고 연대기에 남긴다. */
    static void seize(MinecraftServer server, Land land, UUID captor, Soldier foe) {
        WorldData data = WorldData.get(server);
        Person ruler = foe.ruler == null ? null : DynastyData.get(server).state.person(foe.ruler);
        String name = foe.getName().getString();
        data.captives.add(new Captive(land.id, name, foe.ruler, ruler != null && ruler.female, captor, Stories.day(server), foe.ruler != null));
        if (foe.ruler != null) {
            War war = land.relation(captor).war;
            if (war != null) {
                war.score = Math.min(War.END, war.score + 25);
            }
            Stories.tell(server, "battle_captured", land.name, name);
        }
        data.setDirty();
    }

    /** 이 플레이어가 잡은 이 이웃 출신 포로. */
    static List<Captive> of(WorldData data, UUID land, UUID captor) {
        return data.captives.stream().filter(captive -> captive.land().equals(land) && captive.captor().equals(captor)).toList();
    }

    /** 몸값의 합. 병사는 6, 통치자는 40이고, 이웃의 돈이 많을수록 사람마다 더한다. */
    static int price(List<Captive> captives, Land land) {
        int sum = 0;
        for (Captive captive : captives) {
            sum += (captive.ruler() ? RULER : SOLDIER) + (int) (land.wealth / 60);
        }
        return sum;
    }

    /** 이웃이 몸값을 내고 이 이웃 출신 포로를 모두 돌려보낸다. 플레이어가 금을 받고, 이웃의 돈이 그만큼 줄어든다. */
    static Result ransom(ServerPlayer player, Land land) {
        WorldData data = WorldData.get(player.server);
        List<Captive> held = of(data, land.id, player.getUUID());
        if (held.isEmpty()) {
            return Result.fail("not_now");
        }
        int gold = price(held, land);
        Wars.gold(player, gold);
        land.wealth = Math.max(0, land.wealth - gold * 30.0);
        return release(player, land, held);
    }

    /** 몸값 없이 이 이웃 출신 포로를 모두 풀어 준다. 호감이 오른다. */
    static Result free(ServerPlayer player, Land land) {
        List<Captive> held = of(WorldData.get(player.server), land.id, player.getUUID());
        if (held.isEmpty()) {
            return Result.fail("not_now");
        }
        return release(player, land, held);
    }

    /** 포로를 돌려보낸다. 병사만 이웃의 병사 수에 다시 더한다. */
    private static Result release(ServerPlayer player, Land land, List<Captive> held) {
        WorldData data = WorldData.get(player.server);
        int mood = 0;
        int soldiers = 0;
        for (Captive captive : held) {
            if (captive.ruler()) {
                mood += MOOD_RULER;
            } else {
                mood += MOOD_SOLDIER;
                soldiers++;
            }
        }
        data.captives.removeAll(held);
        land.army += soldiers;
        land.relation(player.getUUID()).change(mood);
        data.setDirty();
        return Result.ok("captives_back", land.name, held.size());
    }
}
