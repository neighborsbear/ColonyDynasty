package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.platform.StackData;
import com.neighborsbear.colonydynasty.platform.TreatyItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 집단끼리 맺은 조약. 살아 있는 조약의 id만 WorldData에 적힌다. */
public final class Treaties {
    public enum Kind {
        /** 동맹 */
        ALLY,
        /** 혼인 동맹 */
        MARRIAGE,
        /** 화친 */
        PEACE,
        /** 교역 약속 */
        TRADE
    }

    private Treaties() {
    }

    /** 살아 있는 조약의 열쇠. 두 집단 열쇠를 정렬해 잇고 종류를 붙인다. */
    static String tie(Kind kind, String a, String b) {
        return a.compareTo(b) <= 0 ? a + "|" + b + "|" + kind.name() : b + "|" + a + "|" + kind.name();
    }

    /** 합의가 이루어졌다. 살아 있는 조약으로 적고, 두 열쇠의 수장이 플레이어이면 그 사람들에게 조약서를 준다. 열쇠가 없으면 아무것도 하지 않는다. */
    public static void sign(MinecraftServer server, Kind kind, String keyA, String keyB) {
        if (keyA == null || keyB == null) {
            return;
        }
        WorldData world = WorldData.get(server);
        String key = tie(kind, keyA, keyB);
        if (world.treaties.containsKey(key)) {
            return;
        }
        UUID id = UUID.randomUUID();
        world.treaties.put(key, id);
        world.setDirty();
        for (String side : List.of(keyA, keyB)) {
            Person head = Signets.head(server, side);
            Map.Entry<UUID, DynastyData.Role> role = head == null || !head.player ? null : DynastyData.get(server).roleOf(head);
            if (role == null) {
                continue;
            }
            ItemStack stack = TreatyItem.make(server, id, kind, keyA, keyB);
            ServerPlayer online = server.getPlayerList().getPlayer(role.getKey());
            if (online != null) {
                give(online, stack);
            } else {
                // 접속하지 않은 수장의 몫은 남겨 두었다가 접속할 때 건넨다
                world.papers.add(new WorldData.DuePaper(head.id, StackData.save(server.registryAccess(), stack)));
                world.setDirty();
            }
        }
    }

    /** 조약서를 손에 준다. 가득 차면 발밑에 떨어진다. */
    static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    /** 조약을 깬다. 살아 있는 조약 표에서 지운다. 가진 조약서는 인벤토리를 살필 때 깨진 것이 된다. */
    public static void breakOff(MinecraftServer server, Kind kind, String keyA, String keyB) {
        if (keyA == null || keyB == null) {
            return;
        }
        WorldData world = WorldData.get(server);
        if (world.treaties.remove(tie(kind, keyA, keyB)) != null) {
            world.setDirty();
        }
    }

    /** 플레이어의 조약서를 살핀다. 살아 있지 않은 것은 깨진 것으로 적는다. */
    public static void refresh(MinecraftServer server, ServerPlayer player) {
        WorldData world = WorldData.get(server);
        for (ItemStack stack : player.getInventory().items) {
            if (TreatyItem.is(stack) && TreatyItem.read(stack).id() != null) {
                TreatyItem.Data data = TreatyItem.read(stack);
                if (!data.id().equals(world.treaties.get(tie(data.kind(), data.keyA(), data.keyB())))) {
                    TreatyItem.markBroken(stack);
                }
            }
        }
    }

    /** 동맹인데 이웃과의 관계에서 동맹이 풀렸으면 조약을 깬다. 정기적으로 부른다. */
    public static void check(MinecraftServer server) {
        WorldData world = WorldData.get(server);
        DynastyData dynasty = DynastyData.get(server);
        for (Map.Entry<String, UUID> entry : List.copyOf(world.treaties.entrySet())) {
            String[] parts = entry.getKey().split("\\|");
            if (parts.length != 3 || !parts[2].equals(Kind.ALLY.name()) || !parts[1].startsWith(Signets.LAND)) {
                continue;
            }
            UUID landId = uuidOf(parts[1].substring(Signets.LAND.length()));
            Land land = landId == null ? null : world.lands.get(landId);
            Person head = Signets.head(server, parts[0]);
            Map.Entry<UUID, DynastyData.Role> ruler = head == null ? null : dynasty.roleOf(head);
            if (land != null && ruler != null && !land.relation(ruler.getKey()).allied) {
                breakOff(server, Kind.ALLY, parts[0], parts[1]);
            }
        }
    }

    /** 글을 id로 읽는다. 틀린 글이면 null이다. */
    static UUID uuidOf(String text) {
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException | NullPointerException wrong) {
            return null;
        }
    }
}
