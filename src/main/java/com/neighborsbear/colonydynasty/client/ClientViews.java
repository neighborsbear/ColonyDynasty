package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.core.Deed;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 서버가 보낸 내용으로 화면을 열고, 화면의 요청을 서버에 보낸다. */
public final class ClientViews {
    /** 서버가 알려 준 지금의 방식. 아직 역할이 없으면 null. */
    static Boolean mortal;

    private ClientViews() {
    }

    public static void receive(CompoundTag tag) {
        Minecraft mc = Minecraft.getInstance();
        switch (tag.getString("type")) {
            case "look" -> Puppets.receive(tag);
            case "role" -> mortal = tag.getBoolean("known") ? tag.getBoolean("mortal") : null;
            case "citizen" -> {
                if (mc.screen instanceof CitizenScreen screen && screen.shows(tag)) {
                    screen.update(tag);
                } else {
                    mc.setScreen(new CitizenScreen(tag));
                }
            }
            case "tree" -> mc.setScreen(new FamilyTreeScreen(tag, mc.screen instanceof FamilyTreeScreen tree ? tree.parent : mc.screen));
            case "ancestors" -> {
                if (mc.screen instanceof FamilyTreeScreen tree) {
                    tree.addAncestors(tag);
                }
            }
            case "founding" -> mc.setScreen(new FoundingScreen(tag.getBoolean("female"), tag.getBoolean("mortal")));
            default -> {
            }
        }
    }

    static CompoundTag message(String type) {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", type);
        return tag;
    }

    public static void askCitizen(int colony, int citizen) {
        CompoundTag tag = message("citizen");
        tag.putInt("colony", colony);
        tag.putInt("citizen", citizen);
        Net.toServer(tag);
    }

    static void act(int colony, int citizen, Deed deed) {
        CompoundTag tag = message("deed");
        tag.putInt("colony", colony);
        tag.putInt("citizen", citizen);
        tag.putString("deed", deed.key());
        Net.toServer(tag);
    }

    static void askTree(UUID person) {
        CompoundTag tag = message("tree");
        tag.putUUID("person", person);
        Net.toServer(tag);
    }

    static void askAncestors(UUID person, int level) {
        CompoundTag tag = message("ancestors");
        tag.putUUID("person", person);
        tag.putInt("level", level);
        Net.toServer(tag);
    }

    static List<Component> lines(CompoundTag tag, String key) {
        List<Component> lines = new ArrayList<>();
        ListTag list = tag.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            lines.add(Net.read(list.getString(i)));
        }
        return lines;
    }
}
