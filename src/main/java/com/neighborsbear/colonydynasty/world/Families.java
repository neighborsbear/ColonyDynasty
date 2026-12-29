package com.neighborsbear.colonydynasty.world;

import java.util.Map;
import java.util.UUID;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.platform.Ids;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** 발전과제 "우리가 남이가". 주민이 모두 가족인 정착지에서 위신이 떨어질 일의 당사자가 플레이어면 그 플레이어만 받는다. */
public final class Families {
    private static final ResourceLocation ADVANCEMENT = Ids.of(ColonyDynasty.MOD_ID, "all_family");

    private Families() {
    }

    /** 당사자 party가 플레이어의 사람이면 그 플레이어에게 준다. NPC면 아무도 받지 않는다. */
    public static void grantFor(MinecraftServer server, DynastyData data, Person party) {
        Map.Entry<UUID, DynastyData.Role> entry = party == null ? null : data.roleOf(party);
        if (entry != null) {
            grant(server, data, entry.getKey());
        }
    }

    /** 플레이어 player에게 준다. 접속해 있으면 바로 주고, 아니면 다음 접속 때 준다. */
    public static void grant(MinecraftServer server, DynastyData data, UUID player) {
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        if (online != null) {
            award(online);
            return;
        }
        DynastyData.Role role = data.roles.get(player);
        if (role != null) {
            role.family = true;
            data.setDirty();
        }
    }

    /** 접속할 때 미뤄 둔 발전과제를 준다. */
    public static void onLogin(ServerPlayer player) {
        DynastyData data = DynastyData.get(player.server);
        DynastyData.Role role = data.roles.get(player.getUUID());
        if (role != null && role.family) {
            role.family = false;
            data.setDirty();
            award(player);
        }
    }

    private static void award(ServerPlayer player) {
        AdvancementHolder advancement = player.server.getAdvancements().get(ADVANCEMENT);
        if (advancement != null) {
            player.getAdvancements().award(advancement, "impossible");
        }
    }
}
