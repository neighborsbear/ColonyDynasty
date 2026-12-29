package com.neighborsbear.colonydynasty.client;

import java.util.HashMap;
import java.util.Map;

import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

/** 설정 화면에서 고치는 값. 저장하기 전까지는 원래 값과 따로 든다. */
public final class SettingsDraft {
    /** 열 때의 값. */
    private final Map<String, String> values;
    /** 고친 값만. 원래 값으로 되돌리면 빠진다. */
    private final Map<String, String> changed = new HashMap<>();

    private SettingsDraft(Map<String, String> values) {
        this.values = values;
    }

    /** 이 컴퓨터의 설정으로 만든다. */
    public static SettingsDraft local() {
        Map<String, String> values = new HashMap<>();
        for (String path : ModConfig.paths()) {
            values.put(path, ModConfig.text(ModConfig.value(path)));
        }
        return new SettingsDraft(values);
    }

    /** 서버가 보낸 값으로 만든다. */
    public static SettingsDraft server(CompoundTag tag) {
        Map<String, String> values = new HashMap<>();
        for (String path : tag.getAllKeys()) {
            values.put(path, tag.getString(path));
        }
        return new SettingsDraft(values);
    }

    public String get(String path) {
        return changed.containsKey(path) ? changed.get(path) : values.get(path);
    }

    public void set(String path, String text) {
        if (text.equals(values.get(path))) {
            changed.remove(path);
        } else {
            changed.put(path, text);
        }
    }

    /** 한 갈래의 설정을 기본값으로 되돌린다. */
    public void reset(String section) {
        for (String path : ModConfig.paths()) {
            if (path.startsWith(section + ".")) {
                set(path, ModConfig.text(ModConfig.fallback(path)));
            }
        }
    }

    /** 고친 값이 모두 읽을 수 있는 것인가. */
    public boolean valid() {
        return changed.entrySet().stream().allMatch(entry -> ModConfig.parse(entry.getKey(), entry.getValue()) != null);
    }

    /** 고친 값을 저장한다. 월드 안이면 서버에 보내고, 밖이면 이 컴퓨터의 설정 파일에 쓴다. */
    public void save() {
        if (changed.isEmpty()) {
            return;
        }
        if (Minecraft.getInstance().level != null) {
            CompoundTag tag = ClientViews.message("settings_save");
            CompoundTag edits = new CompoundTag();
            changed.forEach(edits::putString);
            tag.put("values", edits);
            Net.toServer(tag);
        } else {
            ModConfig.put(changed);
        }
        values.putAll(changed);
        changed.clear();
    }
}
