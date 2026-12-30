package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Names;
import com.neighborsbear.colonydynasty.core.Omen;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.List;
import java.util.Random;

/** 지난 선택이 나중에 돌아온다. 그 플레이어가 접속해 있을 때만 일어난다. */
final class Omens {
    private Omens() {
    }

    /** PlayerService.INTERVAL마다 부른다. */
    static void tick(MinecraftServer server) {
        WorldData data = WorldData.get(server);
        long today = Stories.day(server);
        for (Omen omen : List.copyOf(data.omens)) {
            ServerPlayer player = today < omen.day() ? null : Realm.online(server, omen.player());
            Land land = data.lands.get(omen.land());
            if (land == null || player != null && player.isAlive() && happen(player, land, omen)) {
                data.omens.remove(omen);
                data.setDirty();
            }
        }
    }

    /** 일어났으면 true. 아직 자리가 아니면 다음에 다시 본다. */
    static boolean happen(ServerPlayer player, Land land, Omen omen) {
        Random random = new Random(omen.seed());
        boolean female = random.nextBoolean();
        String name = Names.person(omen.seed(), female, land.family());
        switch (omen.kind()) {
            case AVENGER -> {
                double angle = random.nextDouble() * Math.PI * 2;
                BlockPos pos = Villages.open(player.serverLevel(), player.getBlockX() + (int) (Math.cos(angle) * 18), player.getBlockZ() + (int) (Math.sin(angle) * 18));
                if (pos == null) {
                    return false;
                }
                Soldier avenger = Wars.spawn(player, land, pos, player.blockPosition(), 200);
                avenger.stay = 24000;
                avenger.setCustomName(Component.translatable("folk.colonydynasty.avenger", name));
                avenger.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
                avenger.setHealth(60);
                avenger.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(6);
                Stories.tell(player.server, "avenger", land.name, name, PlayerService.nameOf(player));
                player.sendSystemMessage(Whereabouts.link(DynastyData.get(player.server), null, Component.translatable("story.colonydynasty.avenger", land.name, name, PlayerService.nameOf(player)).withStyle(ChatFormatting.DARK_RED)));
                return true;
            }
            case GRATEFUL -> {
                Wars.gold(player, 10 + random.nextInt(10));
                land.relation(player.getUUID()).change(20);
                Stories.tell(player.server, "grateful", land.name, name, PlayerService.nameOf(player));
                player.sendSystemMessage(Whereabouts.link(DynastyData.get(player.server), null, Component.translatable("story.colonydynasty.grateful", land.name, name, PlayerService.nameOf(player)).withStyle(ChatFormatting.GOLD)));
                return true;
            }
            case REFUGEE -> {
                for (IColony colony : Nations.colonies(player.server, player.getUUID())) {
                    DynastyData data = DynastyData.get(player.server);
                    House throne = data.state.houseOf(Citizens.key(colony));
                    if (throne != null) {
                        return throne.court == null && CourtService.open(data, colony, throne, CourtEvent.REFUGEE);
                    }
                }
                return true;
            }
        }
        return true;
    }
}
