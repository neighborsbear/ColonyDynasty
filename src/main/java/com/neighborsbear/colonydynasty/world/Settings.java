package com.neighborsbear.colonydynasty.world;

import java.util.HashMap;
import java.util.Map;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** 설정 화면과 서버의 설정 파일을 잇는다. 값은 클라이언트가 보낸 글을 다시 읽어서만 쓴다. */
public final class Settings {
    private Settings() {
    }

    /** 이 플레이어가 서버의 설정을 바꿀 수 있는가. 운영자이거나 싱글플레이의 주인이다. */
    static boolean allowed(ServerPlayer player) {
        return player.hasPermissions(2) || player.server.isSingleplayerOwner(player.getGameProfile());
    }

    /** 현재 설정 값을 글로 보낸다. 바꿀 수 없는 플레이어에게는 허락 여부만 보낸다. */
    static void send(ServerPlayer player) {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "settings");
        boolean allowed = allowed(player);
        tag.putBoolean("allowed", allowed);
        if (allowed) {
            CompoundTag values = new CompoundTag();
            for (String path : ModConfig.paths()) {
                values.putString(path, ModConfig.text(ModConfig.value(path)));
            }
            tag.put("values", values);
        }
        Net.toPlayer(player, tag);
    }

    /** 바뀐 설정을 받아 쓴다. 읽을 수 없는 값은 버리고, 바뀐 개수만 알린다. */
    static void save(ServerPlayer player, CompoundTag tag) {
        if (!allowed(player)) {
            player.sendSystemMessage(Component.translatable("gui.colonydynasty.settings.denied"));
            return;
        }
        CompoundTag values = tag.getCompound("values");
        Map<String, String> changes = new HashMap<>();
        for (String path : values.getAllKeys()) {
            changes.put(path, values.getString(path));
        }
        int changed = ModConfig.put(changes);
        NameMigration.refresh(player.server);
        Goods.clear();
        player.sendSystemMessage(Component.translatable("gui.colonydynasty.settings.saved", changed));
        ColonyDynasty.LOGGER.info("{} changed {} server settings", player.getGameProfile().getName(), changed);
    }
}
