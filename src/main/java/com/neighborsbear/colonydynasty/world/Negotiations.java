package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Captive;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Peace;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.War;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 평화 협상. 화면을 열 자료를 보내고, 화면이 보낸 조건을 서버가 모두 다시 확인한 뒤에만 적용한다.
 * 거절되면 아무것도 바뀌지 않는다.
 */
public final class Negotiations {
    /** 한 번에 주고받는 땅의 최대 수. */
    static final int MAX_LIST = 64;
    /** 고를 수 있는 휴전 날수. */
    private static final int[] TRUCES = {10, 20, 40};
    /** 금 한 개가 땅의 부(wealth)에서 빠지거나 더해지는 양. 몸값과 같다. */
    private static final double GOLD_WEALTH = 30.0;

    private Negotiations() {
    }

    /** 화면을 연다. 전쟁 중이고 함락 전이며 싸움 중이 아닐 때만 열린다. */
    public static Result open(ServerPlayer player, Land land) {
        Result refused = check(player, land);
        if (refused != null) {
            return refused;
        }
        WorldData data = WorldData.get(player.server);
        Relation relation = land.relation(player.getUUID());
        War war = relation.war;
        int soldiers = 0;
        int rulers = 0;
        for (Captive captive : Captives.of(data, land.id, player.getUUID())) {
            if (captive.ruler()) {
                rulers++;
            } else {
                soldiers++;
            }
        }
        CompoundTag out = new CompoundTag();
        out.putString("type", "peace");
        out.putUUID("land", land.id);
        out.putString("name", land.name);
        out.putInt("score", war.score);
        out.putDouble("own", Wars.strength(player));
        out.putDouble("enemy", Wars.strength(data, land));
        out.putInt("maxGold", Peace.ransomCap(land.wealth));
        out.putInt("gold", Math.min(9999, CourtService.gold(player)));
        out.put("theirs", sized(data.lands.values().stream().filter(l -> land.id.equals(l.liege) && l.owner == null && !l.ruined && !l.start).toList()));
        out.put("ours", sized(data.lands.values().stream().filter(l -> player.getUUID().equals(l.owner) && !l.ruined && !l.start).toList()));
        out.putInt("soldiers", soldiers);
        out.putInt("rulers", rulers);
        out.putBoolean("vassal", ModConfig.playerKings());
        out.putBoolean("homage", !relation.homage);
        out.putBoolean("marriage", marriageOk(player, land));
        out.putIntArray("truces", TRUCES);
        Net.toPlayer(player, out);
        return Result.ok("done");
    }

    /** 화면이 보낸 조건을 받는다. 받아들이면 화면을 닫고, 아니면 글만 남긴다. */
    public static void offer(ServerPlayer player, CompoundTag tag) {
        Result result = propose(player, tag);
        CompoundTag note = new CompoundTag();
        note.putString("type", "peace_note");
        note.putString("text", Net.write(result.message()));
        note.putBoolean("close", result.success());
        Net.toPlayer(player, note);
        if (result.success()) {
            player.sendSystemMessage(result.message());
        }
    }

    /** 이 화면을 열 수 있는지. 아니면 까닭. */
    private static Result check(ServerPlayer player, Land land) {
        War war = land.relation(player.getUUID()).war;
        if (war == null || war.fallen || land.ruined || land.owner != null) {
            return Result.fail("not_now");
        }
        if (war.battle != null) {
            return Result.fail("peace_battle");
        }
        return null;
    }

    private static Result propose(ServerPlayer player, CompoundTag tag) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        UUID id = player.getUUID();
        Land land = tag.hasUUID("land") ? data.lands.get(tag.getUUID("land")) : null;
        if (land == null) {
            return Result.fail("not_now");
        }
        Result refused = check(player, land);
        if (refused != null) {
            return refused;
        }
        Relation relation = land.relation(id);
        War war = relation.war;
        int gold = tag.getInt("gold");
        int giveGold = tag.getInt("giveGold");
        int truce = tag.getInt("truce");
        boolean vassal = tag.getBoolean("vassal");
        boolean captives = tag.getBoolean("captives");
        boolean homage = tag.getBoolean("homage");
        boolean marriage = tag.getBoolean("marriage");
        // 금은 음수가 아니고, 상대가 줄 수 있는 만큼이며, 우리가 가진 만큼이어야 한다
        if (gold < 0 || giveGold < 0 || !contains(TRUCES, truce)) {
            return Result.fail("not_now");
        }
        if (gold > Peace.ransomCap(land.wealth)) {
            return Result.fail("peace_cap", Peace.ransomCap(land.wealth));
        }
        if (giveGold > CourtService.gold(player)) {
            return Result.fail("court_gold", Money.gold(giveGold));
        }
        if (vassal && !ModConfig.playerKings()) {
            return Result.fail("not_now");
        }
        List<Land> receive = lands(tag, "receive", data);
        if (receive == null || receive.stream().anyMatch(l -> !land.id.equals(l.liege) || l.owner != null || l.ruined || l.start)) {
            return Result.fail("peace_land");
        }
        List<Land> give = lands(tag, "give", data);
        if (give == null || give.stream().anyMatch(l -> !id.equals(l.owner) || l.ruined || l.start)) {
            return Result.fail("peace_land");
        }
        List<Captive> held = Captives.of(data, land.id, id);
        if (captives && held.isEmpty()) {
            return Result.fail("not_now");
        }
        int soldiers = (int) held.stream().filter(c -> !c.ruler()).count();
        int rulers = held.size() - soldiers;
        // 속국으로 삼으면서 그 나라를 섬길 수는 없다
        if (homage && (relation.homage || vassal)) {
            return Result.fail("not_now");
        }
        if (marriage && !marriageOk(player, land)) {
            return Result.fail("peace_marriage");
        }
        Peace.Terms terms = new Peace.Terms(gold, receive.stream().map(Negotiations::size).toList(), vassal, giveGold,
                give.stream().map(Negotiations::size).toList(), captives, captives ? soldiers : 0, captives ? rulers : 0, homage, marriage, truce);
        double balance = Peace.balance(terms, war.score, Wars.strength(player), Wars.strength(data, land));
        if (balance < 0) {
            return Result.fail("peace_short", Peace.shortGold(balance));
        }
        apply(player, land, terms, receive, give, truce);
        return Result.ok("peace", land.name, truce);
    }

    /** 조건을 모두 적용하고 싸움을 끝낸다. 여기 들어오기 전에 모두 확인해야 한다. */
    private static void apply(ServerPlayer player, Land land, Peace.Terms terms, List<Land> receive, List<Land> give, int truce) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        UUID id = player.getUUID();
        Relation relation = land.relation(id);
        long today = Stories.day(server);
        if (terms.receiveGold() > 0) {
            Wars.gold(player, terms.receiveGold());
            land.wealth = Math.max(0, land.wealth - terms.receiveGold() * GOLD_WEALTH);
        }
        if (terms.giveGold() > 0) {
            CourtService.pay(player, terms.giveGold());
            land.wealth += terms.giveGold() * GOLD_WEALTH;
        }
        for (Land ours : give) {
            ours.owner = null;
            ours.tributary = false;
            ours.vassal = false;
            ours.liege = land.id;
            ours.former = id;
        }
        for (Land theirs : receive) {
            Wars.take(server, theirs, id);
        }
        if (terms.vassal()) {
            land.owner = id;
            land.tributary = true;
            land.vassal = true;
            land.liege = null;
            land.former = null;
            land.taxed = today;
            land.loyalty = 40;
            Wars.unhomage(land);
        }
        if (terms.captives()) {
            Captives.free(player, land);
        }
        if (terms.homage()) {
            relation.homage = true;
            relation.homageDay = today;
        }
        if (terms.marriage()) {
            Diplomacy.marry(player, land, relation);
        }
        Wars.end(server, relation, truce);
        Treaties.sign(server, Treaties.Kind.PEACE, Signets.groupOf(server, player), Signets.groupOf(land));
        // 받은 것이 있으면 이웃의 마음이 그만큼 낮아진다
        relation.change(10 - (int) Peace.received(terms) / 6);
        data.setDirty();
        Stories.tell(server, "peace", land.name, PlayerService.nameOf(player), summary(terms, truce).getString());
    }

    /** 이야기에 남길 조건의 글. */
    private static Component summary(Peace.Terms terms, int truce) {
        List<Component> parts = new ArrayList<>();
        if (terms.receiveGold() > 0) {
            parts.add(Component.translatable("text.colonydynasty.peace_in_gold", terms.receiveGold()));
        }
        if (!terms.receiveLands().isEmpty()) {
            parts.add(Component.translatable("text.colonydynasty.peace_in_lands", terms.receiveLands().size()));
        }
        if (terms.vassal()) {
            parts.add(Component.translatable("text.colonydynasty.peace_in_vassal"));
        }
        if (terms.giveGold() > 0) {
            parts.add(Component.translatable("text.colonydynasty.peace_out_gold", terms.giveGold()));
        }
        if (!terms.giveLands().isEmpty()) {
            parts.add(Component.translatable("text.colonydynasty.peace_out_lands", terms.giveLands().size()));
        }
        if (terms.captives()) {
            parts.add(Component.translatable("text.colonydynasty.peace_out_captives", terms.soldiers() + terms.rulers()));
        }
        if (terms.homage()) {
            parts.add(Component.translatable("text.colonydynasty.peace_homage"));
        }
        if (terms.marriage()) {
            parts.add(Component.translatable("text.colonydynasty.peace_marriage"));
        }
        parts.add(Component.translatable("text.colonydynasty.peace_truce", truce));
        Component all = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            all = all.copy().append(i == 0 ? Component.empty() : Component.literal(", ")).append(parts.get(i));
        }
        return all;
    }

    /** 혼인 동맹을 낼 수 있는지. 우리 어른 짝이 있고, 그 사이에 가까운 핏줄이 없어야 한다. */
    static boolean marriageOk(ServerPlayer player, Land land) {
        if (land.relation(player.getUUID()).kin) {
            return false;
        }
        IColony colony = Residents.colony(player);
        if (colony == null || !Realm.isKing(player, colony)) {
            return false;
        }
        ICitizenData ours = Diplomacy.single(player, colony);
        if (ours == null) {
            return false;
        }
        DynastyData data = DynastyData.get(player.server);
        Person mine = Citizens.person(data, ours);
        Person ruler = Lands.ruler(player.server, land);
        return !data.state.direct(mine, ruler) && !data.state.siblings(mine, ruler) && data.state.closeness(mine, ruler) < ModConfig.kinLimit();
    }

    /** 화면에 보낼 땅 목록: 이름과 규모. */
    private static ListTag sized(Collection<Land> lands) {
        ListTag list = new ListTag();
        for (Land land : lands.stream().limit(MAX_LIST).toList()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", land.id);
            t.putString("name", land.name);
            t.putInt("size", size(land));
            list.add(t);
        }
        return list;
    }

    /** 땅의 규모. 값을 셀 때 쓴다. */
    static int size(Land land) {
        return land.scale.ordinal();
    }

    /** 화면이 보낸 땅 목록을 찾는다. 같은 땅이 두 번 있거나 없는 땅이면 null이다. */
    private static List<Land> lands(CompoundTag tag, String key, WorldData data) {
        ListTag list = tag.getList(key, Tag.TAG_STRING);
        if (list.size() > MAX_LIST) {
            return null;
        }
        Set<UUID> seen = new HashSet<>();
        List<Land> found = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            UUID uuid;
            try {
                uuid = UUID.fromString(list.getString(i));
            } catch (IllegalArgumentException e) {
                return null;
            }
            Land land = data.lands.get(uuid);
            if (land == null || !seen.add(uuid)) {
                return null;
            }
            found.add(land);
        }
        return found;
    }

    private static boolean contains(int[] values, int value) {
        for (int each : values) {
            if (each == value) {
                return true;
            }
        }
        return false;
    }
}
