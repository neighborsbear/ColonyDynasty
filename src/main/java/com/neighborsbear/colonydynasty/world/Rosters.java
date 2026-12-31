package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Voyage;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Battle;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Party;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Squad;
import net.minecraft.server.MinecraftServer;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 사람 고르기 화면(RosterScreen)의 서버 쪽. 목록을 한 번에 보내고, 고른 결과를 한 번에 받아 자격을 다시 확인한다. 원정 팀과 분대와 전투 남김을 맡는다. */
public final class Rosters {
    /** 목록과 고른 결과의 최대 사람 수. */
    public static final int MAX_LIST = 2000;
    /** 원정 화면. 팀을 고르고 바로 보낸다. */
    public static final String VOYAGE = "voyage";
    /** 전투 화면. 데려갈 사람과 남길 사람을 고른다. */
    public static final String BATTLE = "battle";
    /** 분대 화면. 분대의 사람을 고른다. */
    public static final String SQUAD = "squad";

    private Rosters() {
    }

    /** 고를 수 있는 정착지: 원정은 첫 정착지만, 전투와 분대는 모든 정착지다. */
    private static List<IColony> colonies(ServerPlayer player, String purpose) {
        List<IColony> all = Nations.colonies(player.server, player.getUUID());
        return VOYAGE.equals(purpose) ? all.subList(0, Math.min(1, all.size())) : all;
    }

    /** 고를 수 있는 사람인지 자리의 종류로 본다. 원정은 어른 시민, 분대는 지금 제도로 부를 수 있는 어른, 전투는 오늘 부를 사람이다. */
    private static boolean inPool(MinecraftServer server, UUID player, String purpose, ICitizenData citizen, Person person) {
        if (VOYAGE.equals(purpose)) {
            return !citizen.isChild();
        }
        return BATTLE.equals(purpose) ? Battles.enlisted(server, player, citizen, person) != null : Battles.drillable(server, player, citizen, person);
    }

    /** 지금 갈 수 있는지: 아이, NPC 왕, 여행 중, 부상이 아니어야 한다. */
    private static String status(WorldData data, DynastyData dynasty, IColony colony, ICitizenData citizen, Person person, long today) {
        if (citizen.isChild()) {
            return "child";
        }
        if (colony.getTravellingManager().isTravelling(citizen.getId())) {
            return "travel";
        }
        if (!Trade.eligible(dynasty, colony, citizen)) {
            return "king";
        }
        if (data.wounded.getOrDefault(person.id, 0L) > today) {
            return "wounded";
        }
        return "ok";
    }

    /** 화면을 연다. 목록, 분대, 팀 기억을 한 번에 보낸다. party가 0이 아니면 그 팀의 사람을 미리 고른다. */
    public static Result open(ServerPlayer player, String purpose, long squad, long party, String kind, UUID land) {
        WorldData data = WorldData.get(player.server);
        DynastyData dynasty = DynastyData.get(player.server);
        long today = Stories.day(player.server);
        Set<UUID> chosen = chosen(data, player, purpose, squad, party);
        CompoundTag out = new CompoundTag();
        out.putString("type", "roster");
        out.putString("purpose", purpose);
        out.putLong("squad", squad);
        out.putLong("party", party);
        out.putString("kind", kind == null ? "" : kind);
        if (land != null) {
            out.putUUID("land", land);
        }
        ListTag people = new ListTag();
        outer:
        for (IColony colony : colonies(player, purpose)) {
            for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
                Person person = Citizens.person(dynasty, citizen);
                if (!inPool(player.server, player.getUUID(), purpose, citizen, person)) {
                    continue;
                }
                CompoundTag t = new CompoundTag();
                t.putUUID("id", person.id);
                t.putString("name", Squad.clip(person.name));
                t.putString("colony", Squad.clip(colony.getName()));
                // 제도로 부를 사람은 징집이나 지원을 적고, 병종은 가진 무기로 정한다
                Battle.Origin origin = VOYAGE.equals(purpose) ? null : Battles.enlisted(player.server, player.getUUID(), citizen, person);
                t.putString("role", !VOYAGE.equals(purpose) || Battles.fighter(citizen) ? Battles.role(citizen).name() : "CIVIL");
                t.putString("draft", origin == Battle.Origin.LEVY || origin == Battle.Origin.VOLUNTEER ? origin.name() : "");
                t.putInt("might", person.effective(Aptitude.MIGHT));
                t.putInt("wit", person.effective(Aptitude.WIT));
                t.putInt("finesse", person.effective(Aptitude.FINESSE));
                t.putDouble("trek", Trade.skill(person, Voyage.Kind.TREK));
                t.putDouble("sail", Trade.skill(person, Voyage.Kind.SAIL));
                t.putString("status", status(data, dynasty, colony, citizen, person, today));
                t.putBoolean("chosen", chosen.contains(person.id));
                long in = data.squadOf(player.getUUID(), person.id);
                t.putLong("squad", in);
                people.add(t);
                if (people.size() >= MAX_LIST) {
                    break outer;
                }
            }
        }
        out.put("people", people);
        ListTag squads = new ListTag();
        for (Squad s : squads(data, player)) {
            CompoundTag t = new CompoundTag();
            t.putLong("id", s.id);
            t.putString("name", s.name);
            t.putInt("color", s.color);
            t.putInt("count", s.members.size());
            squads.add(t);
        }
        out.put("squads", squads);
        ListTag teams = new ListTag();
        if (VOYAGE.equals(purpose)) {
            for (Party p : parties(data, player)) {
                CompoundTag t = new CompoundTag();
                t.putLong("id", p.id);
                t.putString("name", p.name);
                t.putBoolean("favorite", p.favorite);
                t.put("people", WorldData.uuids(p.people));
                teams.add(t);
            }
        } else if (BATTLE.equals(purpose)) {
            out.put("last", WorldData.uuids(data.lastBattle.getOrDefault(player.getUUID(), List.of())));
        }
        out.put("parties", teams);
        Net.toPlayer(player, out);
        return Result.ok("done");
    }

    /** 화면을 열 때 미리 고른 사람. 원정은 지금 팀, 전투는 데려가기로 남긴 것을 뺀 사람, 분대는 그 분대, 팀 기억은 그 팀이다. */
    private static Set<UUID> chosen(WorldData data, ServerPlayer player, String purpose, long squad, long party) {
        Set<UUID> chosen = new LinkedHashSet<>();
        if (party != 0) {
            parties(data, player).stream().filter(p -> p.id == party).findFirst().ifPresent(p -> chosen.addAll(p.people));
        } else if (VOYAGE.equals(purpose)) {
            chosen.addAll(Trade.TEAMS.getOrDefault(player.getUUID(), Set.of()));
        } else if (SQUAD.equals(purpose)) {
            squads(data, player).stream().filter(s -> s.id == squad).findFirst().ifPresent(s -> chosen.addAll(s.members));
        } else if (BATTLE.equals(purpose)) {
            // 처음에는 모두 데려간다. 남김으로 기억한 사람만 뺀다
            for (IColony colony : colonies(player, purpose)) {
                for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
                    Person person = Citizens.person(DynastyData.get(player.server), citizen);
                    if (inPool(player.server, player.getUUID(), purpose, citizen, person)) {
                        chosen.add(person.id);
                    }
                }
            }
            chosen.removeAll(data.stays.getOrDefault(player.getUUID(), Set.of()));
        }
        return chosen;
    }

    private static List<Squad> squads(WorldData data, ServerPlayer player) {
        List<Squad> list = data.squads.computeIfAbsent(player.getUUID(), id -> new ArrayList<>());
        // 죽은 사람은 분대에서 빠진다
        DynastyData dynasty = DynastyData.get(player.server);
        list.forEach(squad -> squad.members.removeIf(id -> dynasty.state.person(id) == null || !dynasty.state.person(id).alive));
        return list;
    }

    /** 이 플레이어의 원정 팀 기억. 즐겨찾기가 위에 온다. */
    public static List<Party> parties(WorldData data, ServerPlayer player) {
        return data.parties.computeIfAbsent(player.getUUID(), id -> new ArrayList<>());
    }

    /** 고른 결과를 받는다. 사람마다 정착지에 있는지, 갈 수 있는지 다시 확인하고, 이름은 32자까지만 받는다. */
    public static Result pick(ServerPlayer player, CompoundTag tag) {
        String purpose = tag.getString("purpose");
        WorldData data = WorldData.get(player.server);
        DynastyData dynasty = DynastyData.get(player.server);
        long today = Stories.day(player.server);
        Map<UUID, ICitizenData> pool = new HashMap<>();
        Map<UUID, IColony> home = new HashMap<>();
        for (IColony colony : colonies(player, purpose)) {
            for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
                Person person = Citizens.person(dynasty, citizen);
                if (!inPool(player.server, player.getUUID(), purpose, citizen, person)) {
                    continue;
                }
                pool.put(person.id, citizen);
                home.put(person.id, colony);
            }
        }
        Set<UUID> picked = new LinkedHashSet<>();
        ListTag list = tag.getList("people", Tag.TAG_STRING);
        for (int i = 0; i < Math.min(list.size(), MAX_LIST); i++) {
            UUID id;
            try {
                id = UUID.fromString(list.getString(i));
            } catch (IllegalArgumentException bad) {
                continue;
            }
            ICitizenData citizen = pool.get(id);
            IColony colony = home.get(id);
            // 분대에는 다쳤거나 여행 중인 사람도 넣을 수 있다. 아이는 어디에도 넣지 않는다
            if (citizen != null && colony != null && !citizen.isChild() && (SQUAD.equals(purpose) || able(data, dynasty, colony, citizen, id, today))) {
                picked.add(id);
            }
        }
        String name = Squad.clip(tag.getString("name"));
        switch (purpose) {
            case VOYAGE -> {
                String asked = tag.getString("name").trim();
                Party named = parties(data, player).stream().filter(p -> p.id == tag.getLong("party")).findFirst().orElse(null);
                if (tag.getBoolean("keep") && !picked.isEmpty()) {
                    // 보내지 않고 팀만 기억한다. 직접 남긴 팀은 즐겨찾기다
                    if (named == null) {
                        named = new Party(data.memoryId++, title(player, List.copyOf(picked)));
                        parties(data, player).add(named);
                    }
                    named.favorite = true;
                    named.people.clear();
                    named.people.addAll(picked);
                }
                if (named != null && !asked.isEmpty()) {
                    named.name = Squad.clip(asked);
                }
                Trade.TEAMS.put(player.getUUID(), picked);
                data.setDirty();
                if (tag.contains("send")) {
                    IColony own = colonies(player, purpose).isEmpty() ? null : colonies(player, purpose).get(0);
                    return own == null ? Result.fail("not_now") : Trade.sendChecked(player, own, tag.getString("send"));
                }
                return Result.ok("team_saved");
            }
            case BATTLE -> {
                // 지금 갈 수 없는 사람은 고를 수 없었으니 전에 기억한 것을 그대로 둔다
                Set<UUID> stays = data.stays.computeIfAbsent(player.getUUID(), id -> new LinkedHashSet<>());
                pool.forEach((id, citizen) -> {
                    if (picked.contains(id)) {
                        stays.remove(id);
                    } else if (able(data, dynasty, home.get(id), citizen, id, today)) {
                        stays.add(id);
                    }
                });
                data.setDirty();
                if (tag.contains("land") && !tag.getString("kind").isEmpty()) {
                    Land land = data.lands.get(tag.getUUID("land"));
                    return land == null ? Result.fail("not_now") : Battles.begin(player, land, Battle.Kind.byKey(tag.getString("kind")));
                }
                return Result.ok("choice_saved");
            }
            case SQUAD -> {
                List<Squad> mine = squads(data, player);
                long id = tag.getLong("squad");
                Squad target = null;
                if (id == 0) {
                    target = new Squad(data.memoryId++, name, tag.getInt("color"));
                    mine.add(target);
                } else {
                    target = mine.stream().filter(s -> s.id == id).findFirst().orElse(null);
                    if (target == null) {
                        return Result.fail("not_now");
                    }
                }
                if (tag.getBoolean("delete")) {
                    mine.remove(target);
                    data.setDirty();
                    return Result.ok("done");
                }
                target.name = name;
                target.color = Math.floorMod(tag.getInt("color"), Squad.COLORS);
                // 한 사람은 한 분대에만 있다. 옮겨 오는 사람은 다른 분대에서 뺀다
                for (Squad other : mine) {
                    if (other != target) {
                        picked.forEach(other::remove);
                    }
                }
                target.members.clear();
                picked.forEach(target::add);
                data.setDirty();
                return Result.ok("squad_saved", target.name);
            }
            default -> {
                return Result.fail("not_now");
            }
        }
    }

    /** 원정 팀 기억에 보낸 팀을 남긴다. 같은 사람들이면 새로 만들지 않고 날짜와 곳만 바꾼다. 즐겨찾기가 아닌 것은 최근 20개만 남긴다. */
    public static void remember(WorldData data, ServerPlayer player, List<UUID> people, String to, long day) {
        List<Party> list = parties(data, player);
        Party same = list.stream().filter(p -> p.sameAs(people)).findFirst().orElse(null);
        if (same == null) {
            same = new Party(data.memoryId++, "");
            same.people.addAll(people);
            same.name = title(player, people);
            list.add(same);
        }
        same.day = day;
        same.to = to;
        data.parties.put(player.getUUID(), new ArrayList<>(Party.keep(list)));
    }

    /** 이름을 정하지 않은 팀의 이름: 앞의 세 사람. */
    private static String title(ServerPlayer player, List<UUID> people) {
        return Squad.clip(String.join(", ", people.stream().map(id -> names(player, id)).limit(3).toList()));
    }

    /** 지금 떠날 수 있는지. */
    private static boolean able(WorldData data, DynastyData dynasty, IColony colony, ICitizenData citizen, UUID person, long today) {
        return Trade.eligible(dynasty, colony, citizen) && data.wounded.getOrDefault(person, 0L) <= today;
    }

    /** 화면이 보낸 결과를 받아 답한다. 보내기나 싸움이 되지 않으면 화면을 그대로 두고 까닭만 알린다. */
    static void receive(ServerPlayer player, CompoundTag tag) {
        Result result = pick(player, tag);
        if (result.success() && (SQUAD.equals(tag.getString("purpose")) || tag.getBoolean("keep"))) {
            // 바뀐 목록으로 화면을 다시 채운다
            open(player, tag.getString("purpose"), 0, 0, null, null);
        }
        CompoundTag note = new CompoundTag();
        note.putString("type", "roster_note");
        note.putString("text", Net.write(result.message()));
        note.putBoolean("close", result.success() && (tag.contains("send") || tag.contains("land")));
        Net.toPlayer(player, note);
        if (note.getBoolean("close")) {
            player.sendSystemMessage(result.message());
        }
    }

    private static String names(ServerPlayer player, UUID person) {
        Person found = DynastyData.get(player.server).state.person(person);
        return found == null ? "?" : found.name;
    }

    /** 팀 기억의 버튼: 즐겨찾기 바꾸기, 지우기. 다시 보내기는 원정 화면이 맡는다. */
    public static Result partyAct(ServerPlayer player, long id, String act) {
        WorldData data = WorldData.get(player.server);
        List<Party> list = parties(data, player);
        Party party = list.stream().filter(p -> p.id == id).findFirst().orElse(null);
        if (party == null) {
            return Result.fail("not_now");
        }
        switch (act) {
            case "party_fav" -> party.favorite = !party.favorite;
            case "party_del" -> list.remove(party);
            default -> {
                return Result.fail("not_now");
            }
        }
        data.parties.put(player.getUUID(), new ArrayList<>(Party.keep(list)));
        data.setDirty();
        return Result.ok("done");
    }
}
