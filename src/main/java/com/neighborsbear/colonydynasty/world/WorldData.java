package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Captive;
import com.neighborsbear.colonydynasty.core.Adventurer;
import com.neighborsbear.colonydynasty.core.Errand;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Lodger;
import com.neighborsbear.colonydynasty.core.Spot;
import com.neighborsbear.colonydynasty.core.Nation;
import com.neighborsbear.colonydynasty.core.Party;
import com.neighborsbear.colonydynasty.core.Conscription;
import com.neighborsbear.colonydynasty.core.Levy;
import com.neighborsbear.colonydynasty.core.Policy;
import com.neighborsbear.colonydynasty.core.Squad;
import com.neighborsbear.colonydynasty.core.Reform;
import com.neighborsbear.colonydynasty.core.Omen;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.Residence;
import com.neighborsbear.colonydynasty.core.Rivalry;
import com.neighborsbear.colonydynasty.core.Route;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.core.Signet;
import com.neighborsbear.colonydynasty.core.Secret;
import com.neighborsbear.colonydynasty.core.Story;
import com.neighborsbear.colonydynasty.core.Voyage;
import com.neighborsbear.colonydynasty.core.Wanderer;
import com.neighborsbear.colonydynasty.core.War;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/** 정착지 바깥의 세계: 이웃, 국가, 주민 생활, 원정, 교역로, 연대기. */
public class WorldData extends SavedData {
    private static final String FILE = "colonydynasty_world";
    /** 연대기에 남기는 최대 줄 수. */
    private static final int STORIES = 500;

    public final Map<UUID, Land> lands = new LinkedHashMap<>();
    /** 정착지가 된 이웃의 id. 이 id의 이웃은 청크를 다시 읽어도 올라오지 않는다. */
    public final Set<UUID> turned = new HashSet<>();
    /** 국가를 세운 플레이어 계정마다 하나. */
    public final Map<UUID, Nation> nations = new HashMap<>();
    /** 왕마다 마지막으로 한 화폐 개혁. */
    public final Map<UUID, Reform> reforms = new HashMap<>();
    /** 이웃에서 주민으로 사는 플레이어. */
    public final Map<UUID, Residence> homes = new HashMap<>();
    public final List<Voyage> voyages = new ArrayList<>();
    public final List<Route> routes = new ArrayList<>();
    public final List<Story> stories = new ArrayList<>();
    public final List<Omen> omens = new ArrayList<>();
    /** 플레이어끼리의 전쟁과, 신청하거나 막 끝낸 것. */
    public final List<Rivalry> rivalries = new ArrayList<>();
    /** 플레이어마다의 여행. */
    public final Map<UUID, CompoundTag> journeys = new HashMap<>();
    /** 플레이어마다의 모험가 기록. */
    public final Map<UUID, Adventurer> adventurers = new HashMap<>();
    /** 마을을 떠도는 NPC 모험가. */
    public final List<Wanderer> wanderers = new ArrayList<>();
    /** 플레이어마다의 비밀 의뢰. */
    public final Map<UUID, Secret> secrets = new HashMap<>();
    /** 몸을 숨긴 이웃 사람과 돌아오는 날. */
    public final Map<UUID, Long> hiding = new HashMap<>();
    /** 전투에서 다친 우리 병사와, 다시 부를 수 있는 날. */
    public final Map<UUID, Long> wounded = new HashMap<>();
    /** 전투에서 잡힌 이웃의 병사와 통치자. */
    public final List<Captive> captives = new ArrayList<>();
    /** 쓰러지거나 붙잡힌 플레이어. */
    public final Map<UUID, Jail> jailed = new HashMap<>();
    /** 명령어로 더한 특산품과, 이 세계에서 뺀 특산품. */
    public final List<CompoundTag> goods = new ArrayList<>();
    public final Set<String> goodsOff = new HashSet<>();
    /** 마구간의 칸마다 서 있는 말, 팔렸으면 다시 차는 날. */
    public final Map<String, CompoundTag> stalls = new HashMap<>();
    /** 정착지마다의 보육원 자리. */
    public final Map<String, Long> nurseries = new HashMap<>();
    /** 플레이어가 정한 집. */
    public final Map<UUID, Spot> hearths = new HashMap<>();
    /** 정착지 없이 사는 사람. */
    public final Map<UUID, Lodger> lodgers = new HashMap<>();
    /** 집단마다의 인장. 열쇠는 Signets 참고. */
    public final Map<String, Signet> seals = new HashMap<>();
    /** 살아 있는 조약. 키는 두 집단 열쇠와 종류, 값은 조약서의 id다. */
    public final Map<String, UUID> treaties = new HashMap<>();
    /** 접속하지 않은 수장에게 건널 조약서. 사람 id와 조약서 스택(StackData.save)이다. */
    public record DuePaper(UUID person, CompoundTag item) {
    }

    public final List<DuePaper> papers = new ArrayList<>();
    /** 플레이어가 다른 플레이어에게 한 청혼. 신청한 플레이어(owner)의 계약서를 맡아 둔다. from과 to는 사람의 id라서 다른 삶으로 옮기면 이어지지 않는다. */
    /** 플레이어끼리의 청혼(wed), 사귀자(date), 약혼(engage). contract는 wed일 때만 계약서를 맡긴다. */
    public record Proposal(UUID owner, UUID from, UUID to, CompoundTag contract, String kind) {
        public Proposal(UUID owner, UUID from, UUID to, CompoundTag contract) {
            this(owner, from, to, contract, "wed");
        }
    }

    public final List<Proposal> proposals = new ArrayList<>();

    /** 이웃이 플레이어와 그 아이에게 건네는 제안. 답하지 않으면 사라진다. */
    public record Offer(UUID owner, UUID from, UUID to, String kind, long day) {
    }

    public final List<Offer> offers = new ArrayList<>();
    /** 플레이어마다의 분대. 한 사람은 한 분대에만 있다. */
    public final Map<UUID, List<Squad>> squads = new HashMap<>();
    /** 플레이어마다 싸움에 데려가지 않기로 기억한 사람("남김"). 여기 없는 사람은 데려간다. */
    public final Map<UUID, Set<UUID>> stays = new HashMap<>();
    /** 플레이어마다의 원정 팀 기억. */
    public final Map<UUID, List<Party>> parties = new HashMap<>();
    /** 플레이어마다 지난 전투에 데려갔던 사람("지난 구성"). */
    public final Map<UUID, List<UUID>> lastBattle = new HashMap<>();
    /** 플레이어마다의 제도(병역, 세금, 계승법을 바꾼 날). 없으면 Policy.DEFAULT다. */
    public final Map<UUID, Policy> policies = new HashMap<>();
    /** 싸움에 나가 징집되었거나 지원한 사람과, 행복이 떨어지는 날. 지난 것은 지운다. */
    public final Map<UUID, Policy.Draft> drafted = new HashMap<>();
    /** 총동원제로 싸움에 나갔을 때, 그 정착지의 나머지 어른에게 행복이 떨어지는 날. 집단 열쇠마다 하나다. */
    public final Map<String, Long> drafting = new HashMap<>();

    /** 이 플레이어의 제도. 저장하지 않았으면 기본값이다. */
    public Policy policy(UUID player) {
        return policies.getOrDefault(player, Policy.DEFAULT);
    }
    /** 분대와 팀에 붙일 다음 번호. */
    public long memoryId = 1;

    /** 이 사람이 속한 분대의 번호. 없으면 0이다. */
    public long squadOf(UUID player, UUID person) {
        if (person == null) {
            return 0;
        }
        for (Squad squad : squads.getOrDefault(player, List.of())) {
            if (squad.has(person)) {
                return squad.id;
            }
        }
        return 0;
    }

    /** 시작 왕국의 자리. 없으면 비어 있다. */
    public CompoundTag kingdom = new CompoundTag();

    public static WorldData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(WorldData::new, WorldData::load), FILE);
    }

    public void tell(Story story) {
        stories.add(story);
        if (stories.size() > STORIES) {
            stories.remove(0);
        }
        setDirty();
    }

    // ---- 읽기 ----

    public static WorldData load(CompoundTag tag, HolderLookup.Provider registries) {
        WorldData data = new WorldData();
        each(tag, "lands", t -> {
            Land land = readLand(t);
            data.lands.put(land.id, land);
        });
        for (Tag id : tag.getList("turned", Tag.TAG_STRING)) {
            data.turned.add(UUID.fromString(id.getAsString()));
        }
        CompoundTag nurseries = tag.getCompound("nurseries");
        nurseries.getAllKeys().forEach(key -> data.nurseries.put(key, nurseries.getLong(key)));
        each(tag, "nations", t -> {
            Nation nation = new Nation(t.getUUID("owner"), t.getString("name"), t.getLong("founded"));
            strings(t, "vassals", nation.vassals::add);
            data.nations.put(nation.owner, nation);
        });
        each(tag, "reforms", t -> data.reforms.put(t.getUUID("king"), new Reform(t.getString("coin"), t.getLong("day"))));
        each(tag, "homes", t -> {
            Residence home = new Residence(t.getUUID("land"), t.getLong("since"));
            home.standing = t.getInt("standing");
            home.worked = t.getLong("worked");
            home.progress = t.getInt("progress");
            Errand.Kind kind = Errand.Kind.byKey(t.getString("errand"));
            if (kind != null) {
                home.errand = new Errand(kind, t.getString("item"), t.getInt("count"), t.hasUUID("target") ? t.getUUID("target") : null, t.getLong("day"));
            }
            data.homes.put(t.getUUID("player"), home);
        });
        each(tag, "voyages", t -> data.voyages.add(new Voyage(t.getUUID("id"), t.getUUID("player"), t.getString("colony"), Voyage.Kind.byKey(t.getString("kind")),
                t.getInt("reach"), ids(t, "people"), t.getLong("start"), t.getLong("end"), t.getLong("seed"))));
        each(tag, "routes", t -> {
            Route route = new Route(t.getUUID("id"), t.getUUID("player"), t.getString("home"), ids(t, "stops"));
            route.due = t.getLong("due");
            route.trips = t.getInt("trips");
            data.routes.add(route);
        });
        each(tag, "stories", t -> {
            List<String> args = new ArrayList<>();
            strings(t, "args", args::add);
            data.stories.add(new Story(t.getLong("day"), t.getString("key"), t.getString("place"), args));
        });
        each(tag, "omens", t -> {
            Omen.Kind kind = Omen.Kind.byKey(t.getString("kind"));
            if (kind != null) {
                data.omens.add(new Omen(kind, t.getLong("day"), t.getUUID("player"), t.getUUID("land"), t.getLong("seed")));
            }
        });
        each(tag, "rivalries", t -> {
            Rivalry rivalry = new Rivalry(t.getUUID("attacker"), t.getUUID("defender"), Rivalry.Stake.byKey(t.getString("stake")));
            rivalry.state = Rivalry.State.valueOf(t.getString("state"));
            rivalry.war.score = t.getInt("score");
            rivalry.war.battles = t.getInt("battles");
            rivalry.war.ticks = t.getLong("ticks");
            rivalry.until = t.getLong("until");
            rivalry.peace = t.hasUUID("peace") ? t.getUUID("peace") : null;
            if (t.contains("home")) {
                CompoundTag h = t.getCompound("home");
                rivalry.home = new Rivalry.Home(h.getUUID("player"), h.getString("dimension"), h.getInt("x"), h.getInt("y"), h.getInt("z"));
            }
            // 싸움이 있었다면 다시 연다. 짝이 없는 싸움은 Rivals가 치운다
            if (t.contains("attackerBattle")) {
                rivalry.attackerBattle = Battles.read(t.getCompound("attackerBattle"));
            }
            if (t.contains("defenderBattle")) {
                rivalry.defenderBattle = Battles.read(t.getCompound("defenderBattle"));
            }
            Rivals.link(rivalry);
            data.rivalries.add(rivalry);
        });
        each(tag, "stalls", t -> {
            String key = t.getString("key");
            t.remove("key");
            data.stalls.put(key, t);
        });
        each(tag, "adventurers", t -> {
            Adventurer one = new Adventurer();
            one.since = t.getLong("since");
            one.fame = t.getInt("fame");
            one.deeds = t.getInt("deeds");
            strings(t, "seen", one.seen::add);
            strings(t, "untold", one.untold::add);
            data.adventurers.put(t.getUUID("player"), one);
        });
        each(tag, "wanderers", t -> {
            Wanderer one = new Wanderer(t.getInt("index"));
            one.turn = t.getInt("turn");
            one.person = t.hasUUID("person") ? t.getUUID("person") : null;
            one.from = t.hasUUID("from") ? t.getUUID("from") : null;
            one.to = t.getUUID("to");
            one.depart = t.getLong("depart");
            one.arrive = t.getLong("arrive");
            one.leave = t.getLong("leave");
            data.wanderers.add(one);
        });
        each(tag, "secrets", t -> data.secrets.put(t.getUUID("player"), Secrets.read(t)));
        CompoundTag hiding = tag.getCompound("hiding");
        hiding.getAllKeys().forEach(key -> data.hiding.put(UUID.fromString(key), hiding.getLong(key)));
        CompoundTag wounded = tag.getCompound("wounded");
        wounded.getAllKeys().forEach(key -> data.wounded.put(UUID.fromString(key), wounded.getLong(key)));
        each(tag, "squads", t -> {
            Squad squad = new Squad(t.getLong("id"), t.getString("name"), t.getInt("color"));
            readUuids(t.getList("members", Tag.TAG_STRING)).forEach(squad::add);
            data.squads.computeIfAbsent(t.getUUID("owner"), key -> new ArrayList<>()).add(squad);
        });
        each(tag, "stays", t -> data.stays.put(t.getUUID("owner"), new HashSet<>(readUuids(t.getList("people", Tag.TAG_STRING)))));
        each(tag, "parties", t -> {
            Party party = new Party(t.getLong("id"), t.getString("name"));
            party.favorite = t.getBoolean("favorite");
            party.day = t.getLong("day");
            party.to = t.getString("to");
            party.people.addAll(readUuids(t.getList("people", Tag.TAG_STRING)));
            data.parties.computeIfAbsent(t.getUUID("owner"), key -> new ArrayList<>()).add(party);
        });
        each(tag, "lastBattle", t -> data.lastBattle.put(t.getUUID("owner"), readUuids(t.getList("people", Tag.TAG_STRING))));
        each(tag, "policies", t -> data.policies.put(t.getUUID("owner"), new Policy(Conscription.byKey(t.getString("conscription")), Levy.byKey(t.getString("tax")),
                t.getLong("conscriptDay"), t.getLong("taxDay"), t.getLong("lawDay"))));
        each(tag, "drafted", t -> data.drafted.put(t.getUUID("person"), new Policy.Draft(t.getLong("until"), t.getBoolean("whole"))));
        each(tag, "drafting", t -> data.drafting.put(t.getString("colony"), t.getLong("until")));
        data.memoryId = Math.max(1, tag.getLong("memoryId"));
        each(tag, "captives", t -> data.captives.add(new Captive(t.getUUID("land"), t.getString("name"), t.hasUUID("person") ? t.getUUID("person") : null,
                t.getBoolean("female"), t.getUUID("captor"), t.getLong("day"), t.getBoolean("ruler"))));
        each(tag, "jailed", t -> data.jailed.put(t.getUUID("player"), Jail.read(t)));
        each(tag, "goods", data.goods::add);
        strings(tag, "goodsOff", data.goodsOff::add);
        each(tag, "seals", t -> {
            Signet signet = new Signet();
            signet.seal = t.contains("seal") ? Seals.read(t.getCompound("seal")) : null;
            signet.engraving = t.getInt("engraving");
            signet.holder = t.hasUUID("holder") ? t.getUUID("holder") : null;
            data.seals.put(t.getString("key"), signet);
        });
        each(tag, "treaties", t -> data.treaties.put(t.getString("key"), t.getUUID("id")));
        each(tag, "papers", t -> data.papers.add(new DuePaper(t.getUUID("person"), t.getCompound("item"))));
        each(tag, "proposals", t -> data.proposals.add(new Proposal(t.getUUID("owner"), t.getUUID("from"), t.getUUID("to"), t.getCompound("contract"),
                t.contains("kind") ? t.getString("kind") : "wed")));
        each(tag, "offers", t -> data.offers.add(new Offer(t.getUUID("owner"), t.getUUID("from"), t.getUUID("to"), t.getString("kind"), t.getLong("day"))));
        data.kingdom = tag.getCompound("kingdom");
        each(tag, "hearths", t -> data.hearths.put(t.getUUID("player"), readSpot(t)));
        each(tag, "lodgers", t -> {
            Lodger lodger = new Lodger(t.getUUID("person"), t.getUUID("land"), t.hasUUID("keeper") ? t.getUUID("keeper") : null, readSpot(t.getCompound("home")),
                    readSpot(t.getCompound("origin")), t.getString("job"));
            lodger.mode = t.getInt("mode");
            lodger.wait = t.contains("wait") ? readSpot(t.getCompound("wait")) : null;
            data.lodgers.put(lodger.person, lodger);
        });
        CompoundTag journeys = tag.getCompound("journeys");
        journeys.getAllKeys().forEach(key -> data.journeys.put(UUID.fromString(key), journeys.getCompound(key)));
        return data;
    }

    public static Land.Plot readPlot(CompoundTag p) {
        Land.Plot plot = new Land.Plot(p.getString("kind"), p.getInt("x"), p.getInt("y"), p.getInt("z"), p.getInt("width"), p.getInt("depth"), p.getInt("rotation"));
        plot.level = p.getInt("level");
        plot.touched = p.getBoolean("touched");
        return plot;
    }

    public static CompoundTag writePlot(Land.Plot plot, CompoundTag p) {
        p.putString("kind", plot.kind);
        p.putInt("x", plot.x);
        p.putInt("y", plot.y);
        p.putInt("z", plot.z);
        p.putInt("width", plot.width);
        p.putInt("depth", plot.depth);
        p.putInt("rotation", plot.rotation);
        p.putInt("level", plot.level);
        p.putBoolean("touched", plot.touched);
        return p;
    }

    private static void readFavor(Relation.Favor favor, CompoundTag t) {
        favor.turn = t.contains("wish") ? t.getLong("wish") : -1;
        favor.seen = t.getBoolean("wishSeen");
        favor.last = t.contains("wished") ? t.getLong("wished") : -1;
    }

    private static Land readLand(CompoundTag t) {
        Land land = new Land(t.getUUID("id"), t.getString("dimension"), t.getInt("x"), t.getInt("z"), t.getLong("seed"), Scale.byKey(t.getString("scale")));
        land.name = t.getString("name");
        land.style = t.getString("style");
        land.y = t.getInt("y");
        land.people = t.getDouble("people");
        land.growth = t.getDouble("growth");
        land.army = t.getDouble("army");
        land.wealth = t.getDouble("wealth");
        land.day = t.getLong("day");
        land.reign = t.getInt("reign");
        land.owner = t.hasUUID("owner") ? t.getUUID("owner") : null;
        land.taxed = t.getLong("taxed");
        land.tributary = t.getBoolean("tributary");
        land.liege = t.hasUUID("liege") ? t.getUUID("liege") : null;
        land.vassal = t.getBoolean("vassal");
        land.loyalty = t.contains("loyalty") ? t.getInt("loyalty") : 50;
        land.former = t.hasUUID("former") ? t.getUUID("former") : null;
        land.ruined = t.getBoolean("ruined");
        land.razed = t.getBoolean("razed");
        land.known = t.getBoolean("known");
        land.crowned = t.hasUUID("crowned") ? t.getUUID("crowned") : null;
        strings(t, "goods", land.goods::add);
        strings(t, "wants", land.wants::add);
        land.settledGoods = !t.contains("settledGoods") || t.getBoolean("settledGoods");
        land.goodsEdition = t.getInt("goodsEdition");
        if (t.contains("sold")) {
            CompoundTag sold = t.getCompound("sold");
            sold.getAllKeys().forEach(slot -> land.sold.put(Integer.parseInt(slot), sold.getIntArray(slot)));
            land.soldDay = t.getLong("soldDay");
        }
        land.start = t.getBoolean("start");
        land.hush = t.getLong("hush");
        land.searched = t.getInt("searched");
        land.guild = t.contains("guild") ? readPlot(t.getCompound("guild")) : null;
        land.guildSearched = t.getInt("guildSearched");
        land.stable = t.contains("stable") ? readPlot(t.getCompound("stable")) : null;
        land.stableSearched = t.getInt("stableSearched");
        land.exchange = t.contains("exchange") ? readPlot(t.getCompound("exchange")) : null;
        land.exchangeSearched = t.getInt("exchangeSearched");
        land.wharf = t.contains("wharf") ? readPlot(t.getCompound("wharf")) : null;
        land.wharfSearched = t.getInt("wharfSearched");
        each(t, "relations", r -> {
            Relation relation = new Relation(r.getInt("opinion"));
            relation.allied = r.getBoolean("allied");
            relation.kin = r.getBoolean("kin");
            relation.homage = r.getBoolean("homage");
            relation.homageDay = r.getLong("homageDay");
            relation.truce = r.getLong("truce");
            relation.envoy = r.getLong("envoy");
            each(r, "favors", f -> readFavor(relation.favor(relation.favors.size()), f));
            if (r.contains("wish")) {
                // 바라는 것이 하나뿐이던 때의 저장
                readFavor(relation.favor(0), r);
            }
            relation.helped = r.getInt("helped");
            strings(r, "memories", key -> {
                Relation.Memory memory = Relation.Memory.byKey(key);
                if (memory != null) {
                    relation.remember(memory);
                }
            });
            if (r.contains("cause")) {
                relation.war = new War(War.Cause.byKey(r.getString("cause")), r.getBoolean("defending"));
                relation.war.score = r.getInt("score");
                relation.war.battles = r.getInt("battles");
                relation.war.ticks = r.getLong("ticks");
                relation.war.fallen = r.getBoolean("fallen");
                if (r.contains("battle")) {
                    relation.war.battle = Battles.read(r.getCompound("battle"));
                }
            }
            land.relations.put(r.getUUID("player"), relation);
        });
        each(t, "plots", p -> {
            land.plots.add(readPlot(p));
        });
        each(t, "met", m -> land.met.put(m.getUUID("person"), m.getInt("slot")));
        for (long chunk : t.getLongArray("claimed")) {
            land.claimed.add(chunk);
        }
        int[] turns = t.getIntArray("turns");
        for (int i = 0; i + 1 < turns.length; i += 2) {
            land.turns.put(turns[i], turns[i + 1]);
        }
        return land;
    }

    // ---- 쓰기 ----

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("lands", list(lands.values(), WorldData::writeLand));
        ListTag turnedTags = new ListTag();
        turned.forEach(id -> turnedTags.add(StringTag.valueOf(id.toString())));
        tag.put("turned", turnedTags);
        CompoundTag places = new CompoundTag();
        nurseries.forEach(places::putLong);
        tag.put("nurseries", places);
        tag.put("hearths", list(hearths.entrySet(), (entry, t) -> {
            t.putUUID("player", entry.getKey());
            return writeSpot(entry.getValue(), t);
        }));
        tag.put("lodgers", list(lodgers.values(), (lodger, t) -> {
            t.putUUID("person", lodger.person);
            t.putUUID("land", lodger.land);
            if (lodger.keeper != null) {
                t.putUUID("keeper", lodger.keeper);
            }
            t.put("home", writeSpot(lodger.home, new CompoundTag()));
            t.put("origin", writeSpot(lodger.origin, new CompoundTag()));
            t.putString("job", lodger.job);
            t.putInt("mode", lodger.mode);
            if (lodger.wait != null) {
                t.put("wait", writeSpot(lodger.wait, new CompoundTag()));
            }
            return t;
        }));
        tag.put("nations", list(nations.values(), (nation, t) -> {
            t.putUUID("owner", nation.owner);
            t.putString("name", nation.name);
            t.putLong("founded", nation.founded);
            t.put("vassals", strings(nation.vassals));
            return t;
        }));
        tag.put("reforms", list(reforms.entrySet(), (entry, t) -> {
            t.putUUID("king", entry.getKey());
            t.putString("coin", entry.getValue().coin());
            t.putLong("day", entry.getValue().day());
            return t;
        }));
        tag.put("homes", list(homes.entrySet(), (entry, t) -> {
            Residence home = entry.getValue();
            t.putUUID("player", entry.getKey());
            t.putUUID("land", home.land);
            t.putLong("since", home.since);
            t.putInt("standing", home.standing);
            t.putLong("worked", home.worked);
            t.putInt("progress", home.progress);
            if (home.errand != null) {
                t.putString("errand", home.errand.kind().key());
                t.putString("item", home.errand.item());
                t.putInt("count", home.errand.count());
                t.putLong("day", home.errand.day());
                if (home.errand.target() != null) {
                    t.putUUID("target", home.errand.target());
                }
            }
            return t;
        }));
        tag.put("voyages", list(voyages, (v, t) -> {
            t.putUUID("id", v.id());
            t.putUUID("player", v.player());
            t.putString("colony", v.colony());
            t.putString("kind", v.kind().key());
            t.putInt("reach", v.reach());
            t.put("people", ids(v.people()));
            t.putLong("start", v.start());
            t.putLong("end", v.end());
            t.putLong("seed", v.seed());
            return t;
        }));
        tag.put("routes", list(routes, (r, t) -> {
            t.putUUID("id", r.id);
            t.putUUID("player", r.player);
            t.putString("home", r.home);
            t.put("stops", ids(r.stops));
            t.putLong("due", r.due);
            t.putInt("trips", r.trips);
            return t;
        }));
        tag.put("stories", list(stories, (s, t) -> {
            t.putLong("day", s.day());
            t.putString("key", s.key());
            t.putString("place", s.place());
            t.put("args", strings(s.args()));
            return t;
        }));
        tag.put("omens", list(omens, (o, t) -> {
            t.putString("kind", o.kind().key());
            t.putLong("day", o.day());
            t.putUUID("player", o.player());
            t.putUUID("land", o.land());
            t.putLong("seed", o.seed());
            return t;
        }));
        tag.put("rivalries", list(rivalries, (r, t) -> {
            t.putUUID("attacker", r.attacker);
            t.putUUID("defender", r.defender);
            t.putString("stake", r.stake.key());
            t.putString("state", r.state.name());
            t.putInt("score", r.war.score);
            t.putInt("battles", r.war.battles);
            t.putLong("ticks", r.war.ticks);
            t.putLong("until", r.until);
            if (r.peace != null) {
                t.putUUID("peace", r.peace);
            }
            if (r.home != null) {
                CompoundTag h = new CompoundTag();
                h.putUUID("player", r.home.player());
                h.putString("dimension", r.home.dimension());
                h.putInt("x", r.home.x());
                h.putInt("y", r.home.y());
                h.putInt("z", r.home.z());
                t.put("home", h);
            }
            if (r.attackerBattle != null) {
                t.put("attackerBattle", Battles.write(r.attackerBattle));
            }
            if (r.defenderBattle != null) {
                t.put("defenderBattle", Battles.write(r.defenderBattle));
            }
            return t;
        }));
        tag.put("stalls", list(stalls.entrySet(), (entry, t) -> {
            t.merge(entry.getValue().copy());
            t.putString("key", entry.getKey());
            return t;
        }));
        tag.put("adventurers", list(adventurers.entrySet(), (entry, t) -> {
            Adventurer one = entry.getValue();
            t.putUUID("player", entry.getKey());
            t.putLong("since", one.since);
            t.putInt("fame", one.fame);
            t.putInt("deeds", one.deeds);
            t.put("seen", strings(one.seen));
            t.put("untold", strings(one.untold));
            return t;
        }));
        tag.put("wanderers", list(wanderers, (one, t) -> {
            t.putInt("index", one.index);
            t.putInt("turn", one.turn);
            if (one.person != null) {
                t.putUUID("person", one.person);
            }
            if (one.from != null) {
                t.putUUID("from", one.from);
            }
            t.putUUID("to", one.to);
            t.putLong("depart", one.depart);
            t.putLong("arrive", one.arrive);
            t.putLong("leave", one.leave);
            return t;
        }));
        CompoundTag saved = new CompoundTag();
        journeys.forEach((player, journey) -> saved.put(player.toString(), journey));
        tag.put("journeys", saved);
        tag.put("secrets", list(secrets.entrySet(), (entry, t) -> Secrets.write(entry.getKey(), entry.getValue(), t)));
        tag.put("hiding", Secrets.days(hiding));
        tag.put("wounded", Secrets.days(wounded));
        tag.put("squads", list(flat(squads), (entry, t) -> {
            Squad squad = entry.getValue();
            t.putUUID("owner", entry.getKey());
            t.putLong("id", squad.id);
            t.putString("name", squad.name);
            t.putInt("color", squad.color);
            t.put("members", uuids(squad.members));
            return t;
        }));
        tag.put("stays", list(stays.entrySet(), (entry, t) -> {
            t.putUUID("owner", entry.getKey());
            t.put("people", uuids(entry.getValue()));
            return t;
        }));
        tag.put("parties", list(flat(parties), (entry, t) -> {
            Party party = entry.getValue();
            t.putUUID("owner", entry.getKey());
            t.putLong("id", party.id);
            t.putString("name", party.name);
            t.putBoolean("favorite", party.favorite);
            t.putLong("day", party.day);
            t.putString("to", party.to);
            t.put("people", uuids(party.people));
            return t;
        }));
        tag.put("policies", list(policies.entrySet(), (entry, t) -> {
            Policy policy = entry.getValue();
            t.putUUID("owner", entry.getKey());
            t.putString("conscription", policy.conscription().key());
            t.putString("tax", policy.tax().key());
            t.putLong("conscriptDay", policy.conscriptDay());
            t.putLong("taxDay", policy.taxDay());
            t.putLong("lawDay", policy.lawDay());
            return t;
        }));
        tag.put("drafted", list(drafted.entrySet(), (entry, t) -> {
            t.putUUID("person", entry.getKey());
            t.putLong("until", entry.getValue().until());
            t.putBoolean("whole", entry.getValue().whole());
            return t;
        }));
        tag.put("drafting", list(drafting.entrySet(), (entry, t) -> {
            t.putString("colony", entry.getKey());
            t.putLong("until", entry.getValue());
            return t;
        }));
        tag.put("lastBattle", list(lastBattle.entrySet(), (entry, t) -> {
            t.putUUID("owner", entry.getKey());
            t.put("people", uuids(entry.getValue()));
            return t;
        }));
        tag.putLong("memoryId", memoryId);
        tag.put("captives", list(captives, (captive, t) -> {
            t.putUUID("land", captive.land());
            t.putString("name", captive.name());
            if (captive.person() != null) {
                t.putUUID("person", captive.person());
            }
            t.putBoolean("female", captive.female());
            t.putUUID("captor", captive.captor());
            t.putLong("day", captive.day());
            t.putBoolean("ruler", captive.ruler());
            return t;
        }));
        tag.put("jailed", list(jailed.entrySet(), (entry, t) -> entry.getValue().write(entry.getKey())));
        tag.put("goods", list(goods, (good, t) -> good.copy()));
        tag.put("goodsOff", strings(goodsOff));
        tag.put("seals", list(seals.entrySet(), (entry, t) -> {
            Signet signet = entry.getValue();
            t.putString("key", entry.getKey());
            if (signet.seal != null) {
                t.put("seal", Seals.write(signet.seal, new CompoundTag()));
            }
            t.putInt("engraving", signet.engraving);
            if (signet.holder != null) {
                t.putUUID("holder", signet.holder);
            }
            return t;
        }));
        tag.put("proposals", list(proposals, (proposal, t) -> {
            t.putUUID("owner", proposal.owner());
            t.putUUID("from", proposal.from());
            t.putUUID("to", proposal.to());
            t.put("contract", proposal.contract());
            t.putString("kind", proposal.kind());
            return t;
        }));
        tag.put("offers", list(offers, (offer, t) -> {
            t.putUUID("owner", offer.owner());
            t.putUUID("from", offer.from());
            t.putUUID("to", offer.to());
            t.putString("kind", offer.kind());
            t.putLong("day", offer.day());
            return t;
        }));
        tag.put("papers", list(papers, (paper, t) -> {
            t.putUUID("person", paper.person());
            t.put("item", paper.item());
            return t;
        }));
        tag.put("treaties", list(treaties.entrySet(), (entry, t) -> {
            t.putString("key", entry.getKey());
            t.putUUID("id", entry.getValue());
            return t;
        }));
        tag.put("kingdom", kingdom);
        return tag;
    }

    private static CompoundTag writeLand(Land land, CompoundTag t) {
        t.putUUID("id", land.id);
        t.putString("dimension", land.dimension);
        t.putInt("x", land.x);
        t.putInt("z", land.z);
        t.putLong("seed", land.seed);
        t.putString("scale", land.scale.key());
        t.putString("name", land.name);
        t.putString("style", land.style);
        t.putInt("y", land.y);
        t.putDouble("people", land.people);
        t.putDouble("growth", land.growth);
        t.putDouble("army", land.army);
        t.putDouble("wealth", land.wealth);
        t.putLong("day", land.day);
        t.putInt("reign", land.reign);
        if (land.owner != null) {
            t.putUUID("owner", land.owner);
        }
        t.putLong("taxed", land.taxed);
        t.putBoolean("tributary", land.tributary);
        if (land.liege != null) {
            t.putUUID("liege", land.liege);
        }
        t.putBoolean("vassal", land.vassal);
        t.putInt("loyalty", land.loyalty);
        if (land.former != null) {
            t.putUUID("former", land.former);
        }
        t.putBoolean("ruined", land.ruined);
        t.putBoolean("razed", land.razed);
        t.putBoolean("known", land.known);
        if (land.crowned != null) {
            t.putUUID("crowned", land.crowned);
        }
        t.put("goods", strings(land.goods));
        t.put("wants", strings(land.wants));
        t.putBoolean("settledGoods", land.settledGoods);
        t.putInt("goodsEdition", land.goodsEdition);
        if (!land.sold.isEmpty()) {
            CompoundTag sold = new CompoundTag();
            land.sold.forEach((slot, counts) -> sold.putIntArray(String.valueOf(slot), counts));
            t.put("sold", sold);
            t.putLong("soldDay", land.soldDay);
        }
        t.putBoolean("start", land.start);
        t.putLong("hush", land.hush);
        t.putInt("searched", land.searched);
        if (land.guild != null) {
            t.put("guild", writePlot(land.guild, new CompoundTag()));
        }
        t.putInt("guildSearched", land.guildSearched);
        if (land.stable != null) {
            t.put("stable", writePlot(land.stable, new CompoundTag()));
        }
        t.putInt("stableSearched", land.stableSearched);
        if (land.exchange != null) {
            t.put("exchange", writePlot(land.exchange, new CompoundTag()));
        }
        t.putInt("exchangeSearched", land.exchangeSearched);
        if (land.wharf != null) {
            t.put("wharf", writePlot(land.wharf, new CompoundTag()));
        }
        t.putInt("wharfSearched", land.wharfSearched);
        t.put("relations", list(land.relations.entrySet(), (entry, r) -> {
            Relation relation = entry.getValue();
            r.putUUID("player", entry.getKey());
            r.putInt("opinion", relation.opinion);
            r.putBoolean("allied", relation.allied);
            r.putBoolean("kin", relation.kin);
            r.putBoolean("homage", relation.homage);
            r.putLong("homageDay", relation.homageDay);
            r.putLong("truce", relation.truce);
            r.putLong("envoy", relation.envoy);
            r.put("favors", list(relation.favors, (favor, f) -> {
                f.putLong("wish", favor.turn);
                f.putBoolean("wishSeen", favor.seen);
                f.putLong("wished", favor.last);
                return f;
            }));
            r.putInt("helped", relation.helped);
            r.put("memories", strings(relation.memories.stream().map(Relation.Memory::key).toList()));
            if (relation.war != null) {
                r.putString("cause", relation.war.cause.key());
                r.putBoolean("defending", relation.war.defending);
                r.putInt("score", relation.war.score);
                r.putInt("battles", relation.war.battles);
                r.putLong("ticks", relation.war.ticks);
                r.putBoolean("fallen", relation.war.fallen);
                if (relation.war.battle != null) {
                    r.put("battle", Battles.write(relation.war.battle));
                }
            }
            return r;
        }));
        t.put("plots", list(land.plots, WorldData::writePlot));
        t.put("met", list(land.met.entrySet(), (entry, m) -> {
            m.putUUID("person", entry.getKey());
            m.putInt("slot", entry.getValue());
            return m;
        }));
        t.putLongArray("claimed", land.claimed.stream().mapToLong(Long::longValue).toArray());
        t.putIntArray("turns", land.turns.entrySet().stream().flatMapToInt(e -> java.util.stream.IntStream.of(e.getKey(), e.getValue())).toArray());
        return t;
    }

    // ---- 도우미 ----

    static Spot readSpot(CompoundTag t) {
        return new Spot(t.getString("dimension"), BlockPos.of(t.getLong("pos")));
    }

    static CompoundTag writeSpot(Spot spot, CompoundTag t) {
        t.putString("dimension", spot.dimension());
        t.putLong("pos", spot.pos().asLong());
        return t;
    }

    static void each(CompoundTag tag, String key, Consumer<CompoundTag> reader) {
        for (Tag entry : tag.getList(key, Tag.TAG_COMPOUND)) {
            reader.accept((CompoundTag) entry);
        }
    }

    /** 플레이어마다 묶인 목록을 (플레이어, 항목) 쌍으로 펼친다. */
    static <T> List<Map.Entry<UUID, T>> flat(Map<UUID, List<T>> map) {
        List<Map.Entry<UUID, T>> out = new ArrayList<>();
        map.forEach((owner, items) -> items.forEach(item -> out.add(Map.entry(owner, item))));
        return out;
    }

    static ListTag uuids(Collection<UUID> ids) {
        ListTag list = new ListTag();
        ids.forEach(id -> list.add(StringTag.valueOf(id.toString())));
        return list;
    }

    static List<UUID> readUuids(ListTag list) {
        List<UUID> ids = new ArrayList<>();
        for (Tag entry : list) {
            ids.add(UUID.fromString(entry.getAsString()));
        }
        return ids;
    }

    static <T> ListTag list(Collection<T> values, BiFunction<T, CompoundTag, CompoundTag> writer) {
        ListTag list = new ListTag();
        values.forEach(value -> list.add(writer.apply(value, new CompoundTag())));
        return list;
    }

    private static void strings(CompoundTag tag, String key, Consumer<String> reader) {
        for (Tag entry : tag.getList(key, Tag.TAG_STRING)) {
            reader.accept(entry.getAsString());
        }
    }

    private static ListTag strings(Collection<String> values) {
        ListTag list = new ListTag();
        values.forEach(value -> list.add(StringTag.valueOf(value)));
        return list;
    }

    private static List<UUID> ids(CompoundTag tag, String key) {
        List<UUID> ids = new ArrayList<>();
        strings(tag, key, id -> ids.add(UUID.fromString(id)));
        return ids;
    }

    private static ListTag ids(Collection<UUID> ids) {
        return strings(ids.stream().map(UUID::toString).toList());
    }
}
