package com.neighborsbear.colonydynasty.client;

import net.minecraft.nbt.NbtUtils;
import com.neighborsbear.colonydynasty.core.Deed;
import com.neighborsbear.colonydynasty.core.Engine;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 서버가 보낸 내용으로 화면을 열고, 화면의 요청을 서버에 보낸다. */
public final class ClientViews {
    /** 서버가 알려 준 지금의 방식. 아직 역할이 없으면 null. */
    static Boolean mortal;
    /** 서버가 알려 준 플레이어들의 지금 이름. 자기 이름 그대로면 빈 글이다. */
    private static final Map<UUID, String> NAMES = new HashMap<>();

    private ClientViews() {
    }

    public static void receive(CompoundTag tag) {
        Minecraft mc = Minecraft.getInstance();
        switch (tag.getString("type")) {
            case "look" -> Puppets.receive(tag);
            case "name" -> {
                NAMES.put(tag.getUUID("player"), tag.getString("name"));
                Player player = mc.level == null ? null : mc.level.getPlayerByUUID(tag.getUUID("player"));
                if (player != null) {
                    player.refreshDisplayName();
                }
            }
            case "role" -> mortal = tag.getBoolean("known") ? tag.getBoolean("mortal") : null;
            case "settings" -> {
                if (mc.screen instanceof SettingsScreen screen) {
                    screen.receive(tag);
                }
            }
            case "citizen" -> {
                if (mc.screen instanceof CitizenScreen screen && screen.shows(tag)) {
                    screen.update(tag);
                } else {
                    mc.setScreen(new CitizenScreen(tag));
                }
            }
            case "citizen_seals" -> {
                sealColony = tag.getInt("colony");
                sealCitizen = tag.getInt("citizen");
                seals = tag.getList("seals", Tag.TAG_COMPOUND);
            }
            case "tree" -> mc.setScreen(new FamilyTreeScreen(tag, mc.screen));
            case "roster" -> mc.setScreen(new RosterScreen(tag, mc.screen));
            case "peace" -> mc.setScreen(new PeaceScreen(tag, mc.screen));
            case "peace_note" -> {
                if (mc.screen instanceof PeaceScreen peace) {
                    peace.answer(Net.read(tag.getString("text")), tag.getBoolean("close"));
                }
            }
            case "roster_note" -> {
                if (mc.screen instanceof RosterScreen roster) {
                    roster.answer(Net.read(tag.getString("text")), tag.getBoolean("close"));
                }
            }
            case "faces" -> {
                if (mc.screen instanceof FamilyTreeScreen tree) {
                    tree.addFaces(tag);
                } else if (mc.screen instanceof RosterScreen roster) {
                    roster.addFaces(tag);
                }
            }
            case "court" -> mc.setScreen(new CourtScreen(tag));
            case "open_seal" -> mc.setScreen(new SealScreen(tag, mc.screen));
            case "board" -> {
                if (mc.screen instanceof BoardScreen screen) {
                    screen.update(tag);
                } else {
                    mc.setScreen(new BoardScreen(tag));
                }
            }
            case "shop" -> {
                if (mc.screen instanceof ShopScreen screen) {
                    screen.update(tag);
                } else {
                    mc.setScreen(new ShopScreen(tag));
                }
            }
            case "exchange" -> {
                if (mc.screen instanceof ExchangeScreen screen) {
                    screen.update(tag);
                } else {
                    mc.setScreen(new ExchangeScreen(tag));
                }
            }
            case "close" -> {
                if (mc.screen instanceof BoardScreen) {
                    mc.setScreen(null);
                }
            }
            case "founding" -> mc.setScreen(new FoundingScreen(tag.getBoolean("female"), tag.getBoolean("mortal"), tag.getBoolean("noble")));
            case "command" -> {
                if (mc.screen instanceof CommandScreen screen) {
                    screen.update(tag);
                } else if (tag.getBoolean("open")) {
                    mc.setScreen(new CommandScreen(tag));
                }
            }
            case "command_close" -> {
                if (mc.screen instanceof CommandScreen) {
                    mc.setScreen(null);
                }
            }
            default -> {
            }
        }
    }

    /** 이 플레이어가 맡은 사람의 이름. 자기 이름 그대로면 null. */
    public static String nameOf(UUID player) {
        String name = NAMES.getOrDefault(player, "");
        return name.isEmpty() ? null : name;
    }

    static CompoundTag message(String type) {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", type);
        return tag;
    }

    /** 시민 창이 마지막으로 받은 인장. 정착지와 시민 id가 맞을 때만 쓴다. */
    private static int sealColony = -1;
    private static int sealCitizen = -1;
    private static ListTag seals = new ListTag();

    public static void askSeal(int colony, int citizen) {
        CompoundTag tag = message("citizen_seal");
        tag.putInt("colony", colony);
        tag.putInt("citizen", citizen);
        Net.toServer(tag);
    }

    /** 시민 창이 그릴 인장. 다른 시민의 것이면 빈 목록이다. */
    public static ListTag sealsOf(int colony, int citizen) {
        return colony == sealColony && citizen == sealCitizen ? seals : new ListTag();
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

    /** 왕국 화면을 연다. */
    public static void askBoard(String tab) {
        CompoundTag tag = message("board");
        tag.putString("tab", tab);
        Net.toServer(tag);
    }

    /** 지휘 화면을 열어 달라고 서버에 알린다. 싸움이 없으면 서버가 까닭을 알린다. */
    public static void askCommand() {
        Net.toServer(message("command_open"));
    }

    /** 지휘 화면을 닫았다고 서버에 알린다. 서버는 상태를 더 보내지 않는다. */
    static void askCommandClose() {
        // 접속이 끊기며 닫힐 때는 보낼 곳이 없다
        if (Minecraft.getInstance().getConnection() != null) {
            Net.toServer(message("command_close"));
        }
    }

    /** 고른 병사에게 명령을 보낸다. squad가 0보다 크면 그 분대 전체, spot이 있으면 자리, foe가 0 이상이면 찍은 적이다. */
    static void commandOrder(String order, int[] ids, long squad, int[] spot, int foe) {
        CompoundTag tag = message("command_order");
        tag.putString("order", order);
        tag.putIntArray("ids", ids);
        if (squad > 0) {
            tag.putLong("squad", squad);
        }
        if (spot != null) {
            tag.putIntArray("spot", spot);
        }
        if (foe >= 0) {
            tag.putInt("foe", foe);
        }
        Net.toServer(tag);
    }

    /** 공성 무기를 자리에 예약한다. 자리와 방향은 서버가 다시 확인한다. */
    static void enginePlace(Engine kind, int[] spot, int facing) {
        CompoundTag tag = message("engine_place");
        tag.putString("kind", kind.key());
        tag.putIntArray("spot", spot);
        tag.putInt("facing", facing);
        Net.toServer(tag);
    }

    /** 예약을 거두거나 나와 있는 무기를 돌려보낸다. */
    static void engineCancel(int id) {
        CompoundTag tag = message("engine_cancel");
        tag.putInt("id", id);
        Net.toServer(tag);
    }

    /** 투석기의 목표를 정한다. foe가 0 이상이면 그 적이고, 아니면 spot 자리다. */
    static void engineAim(int id, int[] spot, int foe) {
        CompoundTag tag = message("engine_aim");
        tag.putInt("id", id);
        if (spot != null) {
            tag.putIntArray("spot", spot);
        }
        if (foe >= 0) {
            tag.putInt("foe", foe);
        }
        Net.toServer(tag);
    }

    /** 무기를 다른 자리와 방향으로 옮긴다. */
    static void engineMove(int id, int[] spot, int facing) {
        CompoundTag tag = message("engine_move");
        tag.putInt("id", id);
        tag.putIntArray("spot", spot);
        tag.putInt("facing", facing);
        Net.toServer(tag);
    }

    /** 내 능력치를 연다. */
    static void askSelf() {
        CompoundTag tag = message("board");
        tag.putString("tab", "life");
        tag.putString("id", "ability");
        Net.toServer(tag);
    }

    static void askTree(UUID person) {
        CompoundTag tag = message("tree");
        tag.putUUID("person", person);
        Net.toServer(tag);
    }

    static void askFaces(List<UUID> people) {
        CompoundTag tag = message("faces");
        ListTag list = new ListTag();
        people.forEach(id -> list.add(NbtUtils.createUUID(id)));
        tag.put("people", list);
        Net.toServer(tag);
    }

    /** 시민의 가계도를 연다. */
    public static void askFamily(int colony, int citizen) {
        act(colony, citizen, Deed.TREE);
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
