package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.platform.ModItems;
import com.neighborsbear.colonydynasty.platform.SignetItem;
import com.neighborsbear.colonydynasty.platform.StackData;
import com.neighborsbear.colonydynasty.platform.StackData;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Seal;
import com.neighborsbear.colonydynasty.core.Signet;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * 집단의 인장. 집단의 열쇠는 "colony/<정착지>", "land/<이웃 id>", "guild"다.
 * 수장만 무늬를 바꿀 수 있고, 아무도 수장이 아니면 아무도 바꿀 수 없다.
 */
public final class Signets {
    public static final String COLONY = "colony/";
    public static final String LAND = "land/";
    public static final String GUILD = "guild";
    /** 길드는 무늬가 고정이다. */
    private static final long GUILD_SEED = 0x6D5A5EEDL;

    /** 죽을 때 떨어지지 않게 빼 둔 인장을 담는 플레이어 자료의 칸. */
    private static final String KEPT = "colonydynasty_signets";

    private Signets() {
    }

    // ---- 열쇠 ----

    static String colonyKey(IColony colony) {
        return COLONY + Citizens.key(colony);
    }

    static String landKey(Land land) {
        return LAND + land.id;
    }

    /** 사람의 정착지 글을 열쇠로. 이웃에 사는 사람은 land:로 적혀 있다. */
    private static String fromColony(String colony) {
        return colony.startsWith("land:") ? LAND + colony.substring("land:".length()) : COLONY + colony;
    }

    /** 플레이어의 집단 열쇠. 다스리는 정착지, 다스리는 이웃, 사는 곳 순서로 본다. 없으면 null. */
    public static String groupOf(MinecraftServer server, ServerPlayer player) {
        return keyOf(server, player.getUUID());
    }

    /** 플레이어의 집단 열쇠. 접속해 있지 않아도 된다. 집단이 없으면 null. */
    public static String keyOf(MinecraftServer server, UUID id) {
        if (id == null) {
            return null;
        }
        List<IColony> owned = Nations.colonies(server, id);
        if (!owned.isEmpty()) {
            return colonyKey(owned.get(0));
        }
        for (Land land : WorldData.get(server).lands.values()) {
            if (id.equals(land.owner)) {
                return landKey(land);
            }
        }
        Person me = DynastyData.get(server).played(id);
        return me == null ? null : groupOf(me);
    }

    /** 사람이 사는 곳의 열쇠. 없으면 null. */
    public static String groupOf(Person person) {
        return person.colony == null ? null : fromColony(person.colony);
    }

    public static String groupOf(Land land) {
        return landKey(land);
    }

    public static String groupOf(IColony colony) {
        return colonyKey(colony);
    }

    /** 이웃의 열쇠가 가리키는 땅. 화면에서 온 글일 수도 있으니 틀리면 null이다. */
    private static Land land(MinecraftServer server, String key) {
        try {
            return WorldData.get(server).lands.get(UUID.fromString(key.substring(LAND.length())));
        } catch (IllegalArgumentException error) {
            return null;
        }
    }

    // ---- 수장과 이름 ----

    /** 지금의 수장. 없으면 null. 길드에는 따로 정해진 길드장이 없어 수장이 없다. */
    public static Person head(MinecraftServer server, String key) {
        DynastyData dynasty = DynastyData.get(server);
        if (key == null) {
            return null;
        }
        if (key.startsWith(COLONY)) {
            // 플레이어인 왕이 먼저다. 죽지 않는 시조가 다스리면 가문의 왕좌는 비어 있거나 자손의 것이다
            IColony colony = Citizens.byKey(key.substring(COLONY.length()));
            Person king = colony == null ? null : dynasty.played(colony.getPermissions().getOwner());
            if (king != null) {
                return king;
            }
            House throne = dynasty.state.houseOf(key.substring(COLONY.length()));
            return throne == null ? null : dynasty.state.person(throne.ruler);
        }
        if (key.startsWith(LAND)) {
            Land land = land(server, key);
            if (land == null) {
                return null;
            }
            return land.owner != null ? dynasty.played(land.owner) : dynasty.state.person(land.slot(0));
        }
        return null;
    }

    /** 수장의 이름. 기록에 아직 없는 이웃의 영주도 이름은 있다. */
    public static String headName(MinecraftServer server, String key) {
        Person head = head(server, key);
        if (head != null) {
            return head.name;
        }
        Land land = key != null && key.startsWith(LAND) ? land(server, key) : null;
        return land == null || land.owner != null ? "" : Villages.nameOf(server, land, 0);
    }

    /** 집단의 이름. 화면에서 보는 사람의 언어로 나오도록 글로 돌려준다. */
    public static Component name(MinecraftServer server, String key) {
        if (key.startsWith(COLONY)) {
            IColony colony = Citizens.byKey(key.substring(COLONY.length()));
            return Component.literal(colony == null ? "" : colony.getName());
        }
        if (key.startsWith(LAND)) {
            Land land = land(server, key);
            return Component.literal(land == null ? "" : land.name);
        }
        return Component.translatable("signet.colonydynasty.guild");
    }

    public static boolean isHead(MinecraftServer server, ServerPlayer player, String key) {
        Person head = head(server, key);
        Person me = DynastyData.get(server).played(player.getUUID());
        return head != null && me != null && head.id.equals(me.id);
    }

    // ---- 무늬 ----

    /** 꾸민 무늬가 없으면 씨앗으로 정한 기본 무늬다. 같은 씨앗이면 언제나 같다. */
    public static Seal seal(MinecraftServer server, String key) {
        Signet signet = WorldData.get(server).seals.get(key);
        return signet != null && signet.seal != null ? signet.seal : Seal.wild(seed(server, key));
    }

    private static long seed(MinecraftServer server, String key) {
        if (key.startsWith(LAND)) {
            Land land = land(server, key);
            if (land != null) {
                return land.seed;
            }
        }
        return key.equals(GUILD) ? GUILD_SEED : key.hashCode();
    }

    /** 사람이 속한 집단의 인장 목록. 첫째가 사람의 정착지, 이름을 올린 모험가면 끝에 길드다. 없으면 빈 목록이다. */
    public static ListTag seals(MinecraftServer server, Person person) {
        ListTag list = new ListTag();
        if (person == null) {
            return list;
        }
        Map.Entry<UUID, DynastyData.Role> role = person.player ? DynastyData.get(server).roleOf(person) : null;
        String key = role == null ? groupOf(person) : keyOf(server, role.getKey());
        if (key != null) {
            list.add(view(server, key));
        }
        if (role != null && Guilds.of(server, role.getKey()).since >= 0) {
            list.add(view(server, GUILD));
        }
        return list;
    }

    /** 집단 하나의 인장 목록. 열쇠가 없으면 빈 목록이다. */
    public static ListTag viewList(MinecraftServer server, String key) {
        ListTag list = new ListTag();
        if (key != null) {
            list.add(view(server, key));
        }
        return list;
    }

    /** 화면에 보내는 글. key, name, head(수장의 이름, 없으면 빈 글), seal. */
    public static CompoundTag view(MinecraftServer server, String key) {
        CompoundTag tag = new CompoundTag();
        tag.putString("key", key);
        tag.putString("name", Net.write(name(server, key)));
        tag.putString("head", headName(server, key));
        tag.put("seal", Seals.write(seal(server, key), new CompoundTag()));
        return tag;
    }

    /** 수장에게 인장 꾸미기 화면을 연다. 열었으면 null, 못 열었으면 이유. */
    public static Component open(ServerPlayer player, String key) {
        if (!isHead(player.server, player, key)) {
            return Component.translatable("why.colonydynasty.seal_not_head").withStyle(ChatFormatting.DARK_RED);
        }
        CompoundTag tag = view(player.server, key);
        tag.putString("type", "open_seal");
        Net.toPlayer(player, tag);
        return null;
    }

    /** 화면에서 보낸 무늬를 저장한다. 지금의 수장이 아니면 무시한다. */
    public static void save(ServerPlayer player, CompoundTag tag) {
        String key = tag.getString("key");
        if (!isHead(player.server, player, key)) {
            player.sendSystemMessage(Component.translatable("message.colonydynasty.seal_denied").withStyle(ChatFormatting.DARK_RED));
            return;
        }
        WorldData data = WorldData.get(player.server);
        data.seals.computeIfAbsent(key, k -> new Signet()).seal = Seals.read(tag.getCompound("seal"));
        data.setDirty();
        refresh(player.server, player);
        player.sendSystemMessage(Component.translatable("message.colonydynasty.seal_saved").withStyle(ChatFormatting.GOLD));
    }

    /** 이웃이 정착지로 바뀔 때 인장을 옮긴다. 기본 무늬였으면 그 무늬를 굳혀서 옮긴다. */
    static void turn(MinecraftServer server, Land land, IColony colony) {
        WorldData data = WorldData.get(server);
        Signet signet = data.seals.remove(landKey(land));
        if (signet == null) {
            signet = new Signet();
        }
        if (signet.seal == null) {
            signet.seal = Seal.wild(land.seed);
        }
        // 열쇠가 바뀌므로 새 정착지의 수장은 인장을 새로 받는다
        signet.holder = null;
        data.seals.put(colonyKey(colony), signet);
        data.setDirty();
    }

    // ---- 수장이 받는 인장 ----

    /** 인장이 있을 수 있는 집단의 열쇠 모두. */
    static List<String> keys(MinecraftServer server) {
        WorldData world = WorldData.get(server);
        Set<String> keys = new LinkedHashSet<>();
        for (House house : DynastyData.get(server).state.houses()) {
            if (!house.noble) {
                keys.add(COLONY + house.colony);
            }
        }
        for (Land land : world.lands.values()) {
            keys.add(landKey(land));
        }
        world.seals.forEach((key, signet) -> {
            if (signet.holder != null) {
                keys.add(key);
            }
        });
        return List.copyOf(keys);
    }

    /** 집단마다 지금의 수장과 기록을 맞춘다. 수장이 바뀌면 번호를 올려 옛 인장을 지난 인장으로 만든다. */
    public static void sync(MinecraftServer server) {
        WorldData world = WorldData.get(server);
        DynastyData dynasty = DynastyData.get(server);
        long today = Stories.day(server);
        for (String key : keys(server)) {
            Person head = head(server, key);
            Signet signet = world.seals.get(key);
            if (signet == null) {
                if (head == null) {
                    continue;
                }
                signet = new Signet();
                world.seals.put(key, signet);
            }
            UUID holder = head == null ? null : head.id;
            if (Objects.equals(signet.holder, holder)) {
                continue;
            }
            signet.engraving++;
            signet.holder = holder;
            signet.day = today;
            // 플레이어가 맡은 사람이면 접속해 있을 때 건넨다
            signet.pending = head != null && dynasty.roleOf(head) != null;
            world.setDirty();
        }
    }

    /** 인장 한 개를 만든다. */
    static ItemStack stack(MinecraftServer server, String key, Signet signet) {
        Person head = head(server, key);
        return SignetItem.make(new SignetItem.Data(key, Net.write(name(server, key)), headName(server, key),
                signet.holder, signet.engraving, signet.day, false, seal(server, key)));
    }

    /** 인장을 손에 준다. 가득 차면 발밑에 떨어진다. */
    static void give(ServerPlayer player, String key, Signet signet) {
        ItemStack stack = stack(player.server, key, signet);
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    /** 지금의 것인지: 번호와 가진 사람이 기록과 같다. */
    private static boolean current(WorldData world, SignetItem.Data data) {
        Signet signet = world.seals.get(data.key());
        return signet != null && signet.holder != null && signet.engraving == data.engraving() && signet.holder.equals(data.holder());
    }

    /** 가진 인장을 살핀다. 지금 것이면 무늬와 이름을 맞추고, 아니면 지난 인장으로 적는다. 바뀔 때만 쓴다. */
    public static void refresh(MinecraftServer server, ServerPlayer player) {
        WorldData world = WorldData.get(server);
        Inventory inventory = player.getInventory();
        for (List<ItemStack> part : List.of(inventory.items, inventory.offhand)) {
            for (ItemStack stack : part) {
                if (SignetItem.is(stack)) {
                    refreshOne(server, world, stack);
                }
            }
        }
    }

    private static void refreshOne(MinecraftServer server, WorldData world, ItemStack stack) {
        SignetItem.Data data = SignetItem.read(stack);
        if (!current(world, data)) {
            SignetItem.markPast(stack);
            return;
        }
        Seal seal = seal(server, data.key());
        String name = Net.write(name(server, data.key()));
        String headName = headName(server, data.key());
        if (!seal.equals(data.seal()) || !name.equals(data.name()) || !headName.equals(data.head())) {
            SignetItem.write(stack, new SignetItem.Data(data.key(), name, headName, data.holder(), data.engraving(), data.day(), false, seal));
        }
    }

    /** 플레이어마다 도는 정기 처리. 건넬 인장을 건네고 가진 인장을 살핀다. */
    public static void tickPlayer(MinecraftServer server, ServerPlayer player) {
        // 답을 들을 수 없게 된 청혼의 계약서가 아래의 남겨 둔 것과 함께 돌아간다
        Unions.tidy(player);
        WorldData world = WorldData.get(server);
        Person mine = DynastyData.get(server).played(player.getUUID());
        if (mine != null) {
            for (Map.Entry<String, Signet> entry : List.copyOf(world.seals.entrySet())) {
                Signet signet = entry.getValue();
                if (signet.pending && mine.id.equals(signet.holder)) {
                    give(player, entry.getKey(), signet);
                    signet.pending = false;
                    world.setDirty();
                }
            }
        }
        if (mine != null) {
            // 접속하지 않은 동안 남겨 둔 조약서와 돌려받을 계약서를 건넨다
            for (WorldData.DuePaper paper : List.copyOf(world.papers)) {
                if (paper.person().equals(mine.id)) {
                    ItemStack stack = StackData.load(server.registryAccess(), paper.item());
                    if (stack.is(ModItems.CONTRACT.get())) {
                        player.sendSystemMessage(Component.translatable("message.colonydynasty.contract_back").withStyle(ChatFormatting.GRAY));
                    }
                    Treaties.give(player, stack);
                    world.papers.remove(paper);
                    world.setDirty();
                }
            }
        }
        refresh(server, player);
        Treaties.refresh(server, player);
    }

    /** 다시 새기기. 번호를 올리고 새 인장을 준다. 앞의 것은 지난 인장이 된다. 수장만 한다. */
    public static Component reengrave(ServerPlayer player, String key) {
        if (!isHead(player.server, player, key)) {
            return Component.translatable("why.colonydynasty.seal_not_head").withStyle(ChatFormatting.DARK_RED);
        }
        WorldData world = WorldData.get(player.server);
        Signet signet = world.seals.computeIfAbsent(key, k -> new Signet());
        signet.holder = head(player.server, key).id;
        signet.engraving++;
        signet.day = Stories.day(player.server);
        signet.pending = false;
        world.setDirty();
        give(player, key, signet);
        refresh(player.server, player);
        return Component.translatable("message.colonydynasty.signet_engraved").withStyle(ChatFormatting.GOLD);
    }

    // ---- 죽음 ----

    /** 죽을 때 지금의 인장은 떨어지지 않게 빼 두고, 지난 인장은 그냥 떨어진다. keepInventory면 아무것도 하지 않는다. */
    public static void keepForDeath(ServerPlayer player, Collection<ItemEntity> drops) {
        if (player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            return;
        }
        WorldData world = WorldData.get(player.server);
        ListTag kept = new ListTag();
        drops.removeIf(drop -> {
            ItemStack stack = drop.getItem();
            if (SignetItem.is(stack) && current(world, SignetItem.read(stack))) {
                kept.add(StackData.save(player.server.registryAccess(), stack));
                return true;
            }
            return false;
        });
        if (!kept.isEmpty()) {
            CompoundTag data = player.getPersistentData();
            ListTag saved = data.getList(KEPT, Tag.TAG_COMPOUND);
            kept.forEach(saved::add);
            data.put(KEPT, saved);
        }
    }

    /** 죽은 사람의 빼 둔 인장을 새 몸으로 옮긴다. 다시 살아날 때 한 번 한다. */
    public static void carry(ServerPlayer original, ServerPlayer player) {
        if (original.getPersistentData().contains(KEPT, Tag.TAG_LIST)) {
            player.getPersistentData().put(KEPT, original.getPersistentData().getList(KEPT, Tag.TAG_COMPOUND).copy());
        }
    }

    /** 되살아나거나 접속하면 빼 둔 인장을 돌려준다. 한 번만 준다. */
    public static void returnAfterDeath(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(KEPT, Tag.TAG_LIST)) {
            return;
        }
        ListTag saved = data.getList(KEPT, Tag.TAG_COMPOUND);
        data.remove(KEPT);
        for (Tag tag : saved) {
            ItemStack stack = StackData.load(player.server.registryAccess(), (CompoundTag) tag);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
        }
    }

    // ---- 이웃의 영주와 시민 통치자의 왼손 ----

    /** 영주와 시민 통치자의 왼손에 인장을 든다. 지금의 통치자가 아니면 거둔다. */
    public static void dress(MinecraftServer server) {
        WorldData world = WorldData.get(server);
        DynastyData dynasty = DynastyData.get(server);
        for (Land land : world.lands.values()) {
            for (Townsman townsman : Villages.folk(land)) {
                if (townsman.slot != 0) {
                    continue;
                }
                // 플레이어가 다스리는 이웃에는 영주가 없다. 아직 만나지 않은 영주도 인장을 든다
                if (land.owner != null) {
                    undress(townsman);
                } else if (!SignetItem.is(townsman.getItemBySlot(EquipmentSlot.OFFHAND))) {
                    hold(server, townsman, landKey(land), world.seals.getOrDefault(landKey(land), new Signet()));
                }
            }
        }
        for (House house : dynasty.state.houses()) {
            IColony colony = house.noble ? null : Citizens.byKey(house.colony);
            Person ruler = colony == null ? null : dynasty.state.person(house.ruler);
            if (colony == null) {
                continue;
            }
            ICitizenData citizen = ruler == null ? null : Citizens.find(colony, ruler.id);
            for (ICitizenData each : colony.getCitizenManager().getCitizens()) {
                AbstractEntityCitizen body = each.getEntity().orElse(null);
                if (body != null) {
                    dress(server, body, COLONY + house.colony, each == citizen && dynasty.roleOf(ruler) == null ? ruler : null);
                }
            }
        }
    }

    /** 시민인 통치자의 왼손이 비어 있으면 인장을 든다. 지금의 통치자가 아니면 거둔다. */
    private static void dress(MinecraftServer server, Mob body, String key, Person rightful) {
        ItemStack held = body.getItemBySlot(EquipmentSlot.OFFHAND);
        Signet signet = WorldData.get(server).seals.get(key);
        if (rightful == null || signet == null || !rightful.id.equals(signet.holder)) {
            undress(body);
        } else if (held.isEmpty() || SignetItem.is(held) && SignetItem.read(held).engraving() != signet.engraving) {
            hold(server, body, key, signet);
        }
    }

    private static void undress(Mob body) {
        if (SignetItem.is(body.getItemBySlot(EquipmentSlot.OFFHAND))) {
            body.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
    }

    private static void hold(MinecraftServer server, Mob body, String key, Signet signet) {
        body.setItemSlot(EquipmentSlot.OFFHAND, stack(server, key, signet));
        body.setDropChance(EquipmentSlot.OFFHAND, 0F);
    }
}
