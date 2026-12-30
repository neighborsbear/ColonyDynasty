package com.neighborsbear.colonydynasty.world;

import java.util.Objects;
import java.util.EnumSet;
import com.neighborsbear.colonydynasty.core.Trait;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Youth;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.core.Personality;
import java.util.Arrays;
import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.Court;
import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.DynastyState;
import com.neighborsbear.colonydynasty.core.Genome;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Law;
import com.neighborsbear.colonydynasty.core.Office;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Petition;
import com.neighborsbear.colonydynasty.core.Rebellion;
import com.neighborsbear.colonydynasty.core.Servant;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

/** 가계도와 왕조를 월드에 저장한다. 모든 차원이 하나를 같이 쓴다. */
public class DynastyData extends SavedData {
    private static final String FILE = "colonydynasty";

    public final DynastyState state = new DynastyState();
    /** 사람마다 정해진 MCA 외형. */
    public final Map<UUID, CompoundTag> looks = new HashMap<>();
    /** 플레이어가 지금 맡고 있는 사람. */
    public final Map<UUID, Role> roles = new HashMap<>();
    /** 시민이 플레이어에게 품은 마음. 플레이어의 사람 id, 시민의 사람 id 순서다. */
    public final Map<UUID, Map<UUID, Bond>> bonds = new HashMap<>();
    /** 곧 태어날 플레이어의 아이. */
    public final List<Pregnancy> pregnancies = new ArrayList<>();
    /** 플레이어가 주민의 하소연에 "그럴게요!"라고 답한 약속. 조건이 풀리면 지운다. */
    public final List<Promise> promises = new ArrayList<>();

    /** 한 플레이어의 역할. */
    public static final class Role {
        public UUID person;
        /** 수명이 있는지. 없으면 죽지 않는 시조다. */
        public boolean mortal;
        /** 죽어서, 되살아날 때 다음 사람을 이어받는지. */
        public boolean dead;
        /** 이 시각 전에는 새 아이를 갖지 못한다. */
        public long nextChild;
        /** 이 시각 전에는 다시 반란을 일으키지 못한다. */
        public long truce;
        /** 발전과제 "우리가 남이가"를 접속할 때 줄 차례인지. */
        public boolean family;
    }

    /** 플레이어 player가 시민 citizen(정착지 colony 안의 번호)에게 한 약속. validator는 조건의 글, inquiry는 하소연의 글이다. */
    public record Promise(UUID player, String colony, int citizen, String validator, String inquiry) {
    }

    /** 플레이어 player와 시민 spouse의 아이가 due에 태어난다. */
    public record Pregnancy(UUID player, UUID spouse, long due) {
    }

    /** 플레이어가 맡은 사람. 아직 역할이 없으면 null. */
    public Person played(UUID player) {
        Role role = roles.get(player);
        return role == null ? null : state.person(role.person);
    }

    /** 이 사람을 맡은 플레이어의 역할. 없으면 null. */
    public Map.Entry<UUID, Role> roleOf(Person person) {
        return roles.entrySet().stream().filter(e -> e.getValue().person.equals(person.id)).findFirst().orElse(null);
    }

    public static DynastyData get(MinecraftServer server) {
        DynastyData data = server.overworld().getDataStorage().computeIfAbsent(new Factory<>(DynastyData::new, DynastyData::load), FILE);
        data.state.adoption = ModConfig.adoption();
        data.state.now = server.overworld().getGameTime();
        Bond.clock = data.state.now / Life.DAY;
        return data;
    }

    public static DynastyData load(CompoundTag tag, HolderLookup.Provider registries) {
        DynastyData data = new DynastyData();
        int known = tag.contains("personalities") ? tag.getInt("personalities") : Personality.FIRST;
        for (Tag entry : tag.getList("people", Tag.TAG_COMPOUND)) {
            Person person = readPerson((CompoundTag) entry);
            if (person.nature == null && known != Personality.values().length) {
                // 성격의 종류가 늘어도 이미 있던 사람의 성격은 바뀌지 않는다
                person.nature = Personality.of(person.id, known);
            }
            data.state.load(person);
        }
        for (Tag entry : tag.getList("houses", Tag.TAG_COMPOUND)) {
            data.state.load(readHouse((CompoundTag) entry));
        }
        data.state.migrate();
        readMap(tag.getCompound("looks"), data.looks);
        for (Tag entry : tag.getList("roles", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            Role role = new Role();
            role.person = saved.getUUID("person");
            role.mortal = saved.getBoolean("mortal");
            role.dead = saved.getBoolean("dead");
            role.nextChild = saved.getLong("nextChild");
            role.truce = saved.getLong("truce");
            role.family = saved.getBoolean("family");
            data.roles.put(saved.getUUID("player"), role);
        }
        for (Tag entry : tag.getList("bonds", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            Bond bond = new Bond(saved.getInt("opinion"));
            bond.day = saved.getLong("day");
            bond.talks = saved.getInt("talks");
            bond.gifted = saved.getBoolean("gifted");
            bond.blessed = saved.getBoolean("blessed");
            if (saved.contains("photoDay")) {
                bond.photos = saved.getInt("photos");
                bond.excuses = saved.getInt("excuses");
                bond.photoDay = saved.getLong("photoDay");
                bond.photoLeave = saved.getLong("photoLeave");
                bond.photoTurn = saved.getLong("photoTurn");
            }
            for (Tag note : saved.getList("notes", Tag.TAG_COMPOUND)) {
                CompoundTag n = (CompoundTag) note;
                bond.notes.add(new Bond.Note(n.getLong("day"), n.getInt("amount"), n.getInt("after"), n.getString("why"), n.getInt("times")));
            }
            data.bonds.computeIfAbsent(saved.getUUID("player"), k -> new HashMap<>()).put(saved.getUUID("person"), bond);
        }
        for (Tag entry : tag.getList("promises", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            data.promises.add(new Promise(saved.getUUID("player"), saved.getString("colony"), saved.getInt("citizen"), saved.getString("validator"), saved.getString("inquiry")));
        }
        for (Tag entry : tag.getList("pregnancies", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            data.pregnancies.add(new Pregnancy(saved.getUUID("player"), saved.getUUID("spouse"), saved.getLong("due")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("personalities", Personality.values().length);
        ListTag people = new ListTag();
        state.people().forEach(p -> people.add(writePerson(p)));
        tag.put("people", people);
        ListTag houses = new ListTag();
        state.houses().forEach(h -> houses.add(writeHouse(h)));
        tag.put("houses", houses);
        // 영입되지 않고 떠난 방문자의 외형은 남기지 않는다
        CompoundTag savedLooks = new CompoundTag();
        looks.forEach((id, look) -> {
            if (state.person(id) != null) {
                savedLooks.put(id.toString(), look);
            }
        });
        tag.put("looks", savedLooks);
        ListTag savedRoles = new ListTag();
        roles.forEach((player, role) -> {
            CompoundTag saved = new CompoundTag();
            saved.putUUID("player", player);
            saved.putUUID("person", role.person);
            saved.putBoolean("mortal", role.mortal);
            saved.putBoolean("dead", role.dead);
            saved.putLong("nextChild", role.nextChild);
            saved.putLong("truce", role.truce);
        saved.putBoolean("family", role.family);
            savedRoles.add(saved);
        });
        tag.put("roles", savedRoles);
        ListTag savedBonds = new ListTag();
        bonds.forEach((player, map) -> map.forEach((person, bond) -> {
            CompoundTag saved = new CompoundTag();
            saved.putUUID("player", player);
            saved.putUUID("person", person);
            saved.putInt("opinion", bond.opinion);
            saved.putLong("day", bond.day);
            saved.putInt("talks", bond.talks);
            saved.putBoolean("gifted", bond.gifted);
            saved.putBoolean("blessed", bond.blessed);
            ListTag notes = new ListTag();
            for (Bond.Note note : bond.notes) {
                CompoundTag n = new CompoundTag();
                n.putLong("day", note.day());
                n.putInt("amount", note.amount());
                n.putInt("after", note.after());
                n.putString("why", note.why());
                n.putInt("times", note.times());
                notes.add(n);
            }
            saved.put("notes", notes);

            if (bond.photoDay >= 0 || bond.photoLeave >= 0) {
                saved.putInt("photos", bond.photos);
                saved.putInt("excuses", bond.excuses);
                saved.putLong("photoDay", bond.photoDay);
                saved.putLong("photoLeave", bond.photoLeave);
                saved.putLong("photoTurn", bond.photoTurn);
            }
            savedBonds.add(saved);
        }));
        tag.put("bonds", savedBonds);
        ListTag savedPregnancies = new ListTag();
        pregnancies.forEach(p -> {
            CompoundTag saved = new CompoundTag();
            saved.putUUID("player", p.player());
            saved.putUUID("spouse", p.spouse());
            saved.putLong("due", p.due());
            savedPregnancies.add(saved);
        });
        tag.put("pregnancies", savedPregnancies);
        ListTag savedPromises = new ListTag();
        promises.forEach(p -> {
            CompoundTag saved = new CompoundTag();
            saved.putUUID("player", p.player());
            saved.putString("colony", p.colony());
            saved.putInt("citizen", p.citizen());
            saved.putString("validator", p.validator());
            saved.putString("inquiry", p.inquiry());
            savedPromises.add(saved);
        });
        tag.put("promises", savedPromises);
        return tag;
    }

    /** 줄인 기록. 이름이 한 글자인 항목에 기본값과 다른 것만 적는다. */
    private static CompoundTag writeArchived(Person p) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("i", p.id);
        tag.putLong("o", p.order);
        tag.putString("n", p.name);
        tag.putLong("g", p.genome.pack());
        tag.putInt("d", p.depth);
        tag.putLong("t", p.died);
        if (p.born != Person.UNKNOWN) {
            tag.putLong("w", p.born);
        }
        if (p.age != 0) {
            tag.putLong("l", p.age);
        }
        if (p.female) {
            tag.putBoolean("f", true);
        }
        if (!p.adult) {
            tag.putBoolean("c", true);
        }
        if (p.epithet != null) {
            tag.putString("e", p.epithet);
        }
        putLearned(tag, "k", p);
        putId(tag, "a", p.parentA);
        putId(tag, "b", p.parentB);
        putId(tag, "p", p.partner);
        putId(tag, "x", p.guardianA);
        putId(tag, "y", p.guardianB);
        if (p.house != null) {
            putId(tag, "h", p.house);
            tag.putInt("r", p.houseGeneration);
        }
        return tag;
    }

    private static Person readArchived(CompoundTag tag) {
        Person p = new Person(tag.getUUID("i"), tag.getLong("o"), tag.getString("n"), tag.getBoolean("f"), false,
                Genome.unpack(tag.getLong("g")), tag.getInt("d"), getId(tag, "a"), getId(tag, "b"));
        p.alive = false;
        p.archived = true;
        p.adult = !tag.getBoolean("c");
        p.died = tag.getLong("t");
        p.born = tag.contains("w") ? tag.getLong("w") : Person.UNKNOWN;
        p.age = tag.getLong("l");
        p.epithet = tag.contains("e") ? tag.getString("e") : null;
        getLearned(tag, "k", p);
        p.partner = getId(tag, "p");
        p.guardianA = getId(tag, "x");
        p.guardianB = getId(tag, "y");
        p.house = getId(tag, "h");
        p.houseGeneration = tag.getInt("r");
        return p;
    }

    /** 배운 재능을 100배 한 정수로 적는다. 배운 것이 없으면 적지 않는다. */
    private static void putLearned(CompoundTag tag, String key, Person p) {
        if (Arrays.stream(p.learned).anyMatch(value -> value != 0)) {
            tag.putIntArray(key, Arrays.stream(p.learned).mapToInt(value -> (int) Math.round(value * 100)).toArray());
        }
    }

    private static void getLearned(CompoundTag tag, String key, Person p) {
        int[] values = tag.getIntArray(key);
        for (int i = 0; i < Math.min(values.length, p.learned.length); i++) {
            p.learned[i] = values[i] / 100.0;
        }
    }

    private static CompoundTag writePerson(Person p) {
        if (p.archived && !p.alive && !p.player) {
            return writeArchived(p);
        }
        CompoundTag tag = new CompoundTag();
        tag.putUUID("id", p.id);
        tag.putLong("order", p.order);
        tag.putString("name", p.name);
        tag.putBoolean("female", p.female);
        tag.putBoolean("player", p.player);
        tag.putBoolean("alive", p.alive);
        tag.putBoolean("adult", p.adult);
        if (p.cured) {
            tag.putBoolean("cured", true);
        }
        tag.putLong("age", p.age);
        tag.putLong("died", p.died);
        if (p.born != Person.UNKNOWN) {
            tag.putLong("born", p.born);
        }
        tag.putInt("depth", p.depth);
        tag.putIntArray("base", p.genome.baseArray());
        tag.putIntArray("grades", p.genome.gradeArray());
        if (p.genome.lineage() > 0) {
            tag.putInt("lineage", p.genome.lineage());
        }
        putLearned(tag, "learned", p);
        if (p.nature != null) {
            tag.putString("nature", p.nature.key());
        }
        if (p.epithet != null) {
            tag.putString("epithet", p.epithet);
        }
        if (p.own != null) {
            tag.putString("traits", String.join(",", p.own.stream().map(Trait::key).toList()));
        }
        if (!p.habits.isEmpty()) {
            CompoundTag habits = new CompoundTag();
            p.habits.forEach((trait, value) -> habits.putDouble(trait.key(), value));
            tag.put("habits", habits);
        }
        if (!p.skills.isEmpty()) {
            CompoundTag skills = new CompoundTag();
            p.skills.forEach(skills::putDouble);
            tag.put("skills", skills);
        }
        if (p.charm != 0) {
            tag.putInt("charm", p.charm);
        }
        if (p.influence != 0) {
            tag.putDouble("influence", p.influence);
        }
        if (!p.feelings.isEmpty()) {
            CompoundTag feelings = new CompoundTag();
            p.feelings.forEach((id, amount) -> feelings.putInt(id.toString(), amount));
            tag.put("feelings", feelings);
        }
        if (p.youth != null) {
            CompoundTag youth = new CompoundTag();
            youth.putLong("time", p.youth.time);
            youth.putInt("events", p.youth.events);
            putId(youth, "tutor", p.youth.tutor);
            if (p.youth.lesson != null) {
                youth.putString("lesson", p.youth.lesson.key());
            }
            youth.putLong("together", p.youth.together);
            if (p.youth.aim != null) {
                youth.putString("aim", p.youth.aim.key());
            }
            tag.put("youth", youth);
        }
        putId(tag, "parentA", p.parentA);
        putId(tag, "parentB", p.parentB);
        putId(tag, "partner", p.partner);
        if (!p.spouses.isEmpty()) {
            ListTag spouses = new ListTag();
            for (UUID spouse : p.spouses) {
                CompoundTag entry = new CompoundTag();
                entry.putUUID("s", spouse);
                spouses.add(entry);
            }
            tag.put("spouses", spouses);
        }
        if (!p.dating.isEmpty()) {
            ListTag dating = new ListTag();
            for (UUID id : p.dating) {
                CompoundTag entry = new CompoundTag();
                entry.putUUID("s", id);
                dating.add(entry);
            }
            tag.put("dating", dating);
        }
        if (!p.past.isEmpty()) {
            ListTag past = new ListTag();
            for (Person.Past entry : p.past) {
                CompoundTag saved = new CompoundTag();
                saved.putUUID("id", entry.id());
                saved.putString("name", entry.name());
                saved.putBoolean("widowed", entry.widowed());
                saved.putBoolean("inherited", entry.inherited());
                past.add(saved);
            }
            tag.put("past", past);
        }
        if (!p.again.isEmpty()) {
            ListTag again = new ListTag();
            for (UUID id : p.again) {
                CompoundTag entry = new CompoundTag();
                entry.putUUID("s", id);
                again.add(entry);
            }
            tag.put("again", again);
        }
        putId(tag, "betrothed", p.betrothed);
        putId(tag, "guardianA", p.guardianA);
        if (p.nursed) {
            tag.putBoolean("nursed", true);
        }
        putId(tag, "guardianB", p.guardianB);
        if (p.service != null) {
            tag.putString("service", p.service.key());
            putId(tag, "master", p.master);
            tag.putInt("unpaid", p.unpaid);
        }
        putId(tag, "house", p.house);
        tag.putInt("houseGeneration", p.houseGeneration);
        if (p.grave != null) {
            tag.putLong("grave", p.grave);
        }
        if (p.colony != null) {
            tag.putString("colony", p.colony);
        }
        return tag;
    }

    private static Person readPerson(CompoundTag tag) {
        if (tag.hasUUID("i")) {
            return readArchived(tag);
        }
        Genome genome = new Genome(tag.getIntArray("base"), tag.getIntArray("grades"), tag.getInt("lineage"));
        Person p = new Person(tag.getUUID("id"), tag.getLong("order"), tag.getString("name"), tag.getBoolean("female"),
                tag.getBoolean("player"), genome, tag.getInt("depth"), getId(tag, "parentA"), getId(tag, "parentB"));
        p.alive = tag.getBoolean("alive");
        p.adult = !tag.contains("adult") || tag.getBoolean("adult");
        p.cured = tag.getBoolean("cured");
        p.age = tag.getLong("age");
        p.died = tag.getLong("died");
        p.born = tag.contains("born") ? tag.getLong("born") : Person.UNKNOWN;
        getLearned(tag, "learned", p);
        p.nature = Personality.byKey(tag.getString("nature"));
        p.epithet = tag.contains("epithet") ? tag.getString("epithet") : null;
        if (tag.contains("traits")) {
            p.own = EnumSet.noneOf(Trait.class);
            Arrays.stream(tag.getString("traits").split(",")).map(Trait::byKey).filter(Objects::nonNull).forEach(p.own::add);
        }
        CompoundTag habits = tag.getCompound("habits");
        habits.getAllKeys().stream().filter(key -> Trait.byKey(key) != null).forEach(key -> p.habits.put(Trait.byKey(key), habits.getDouble(key)));
        CompoundTag skills = tag.getCompound("skills");
        skills.getAllKeys().forEach(key -> p.skills.put(key, skills.getDouble(key)));
        p.charm = tag.getInt("charm");
        p.influence = tag.getDouble("influence");
        CompoundTag feelings = tag.getCompound("feelings");
        feelings.getAllKeys().forEach(key -> p.feelings.put(UUID.fromString(key), feelings.getInt(key)));
        if (tag.contains("youth")) {
            CompoundTag youth = tag.getCompound("youth");
            p.youth = new Youth();
            p.youth.time = youth.getLong("time");
            p.youth.events = youth.getInt("events");
            p.youth.tutor = getId(youth, "tutor");
            p.youth.lesson = Aptitude.byKey(youth.getString("lesson"));
            p.youth.together = youth.getLong("together");
            p.youth.aim = Trait.byKey(youth.getString("aim"));
        }
        p.partner = getId(tag, "partner");
        for (Tag entry : tag.getList("spouses", Tag.TAG_COMPOUND)) {
            p.spouses.add(((CompoundTag) entry).getUUID("s"));
        }
        for (Tag entry : tag.getList("past", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            p.past.add(new Person.Past(saved.getUUID("id"), saved.getString("name"), saved.getBoolean("widowed"), saved.getBoolean("inherited")));
        }
        for (Tag entry : tag.getList("again", Tag.TAG_COMPOUND)) {
            p.again.add(((CompoundTag) entry).getUUID("s"));
        }
        for (Tag entry : tag.getList("dating", Tag.TAG_COMPOUND)) {
            p.dating.add(((CompoundTag) entry).getUUID("s"));
        }
        p.betrothed = getId(tag, "betrothed");
        p.guardianA = getId(tag, "guardianA");
        p.nursed = tag.getBoolean("nursed");
        p.guardianB = getId(tag, "guardianB");
        p.service = Servant.byKey(tag.getString("service"));
        p.master = getId(tag, "master");
        p.unpaid = tag.getInt("unpaid");
        p.house = getId(tag, "house");
        p.houseGeneration = tag.getInt("houseGeneration");
        p.grave = tag.contains("grave") ? tag.getLong("grave") : null;
        p.colony = tag.contains("colony") ? tag.getString("colony") : null;
        return p;
    }

    private static CompoundTag writeHouse(House h) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("id", h.id);
        tag.putString("colony", h.colony);
        tag.putUUID("founder", h.founder);
        tag.putString("name", h.name);
        putId(tag, "ruler", h.ruler);
        putId(tag, "chosenHeir", h.chosenHeir);
        tag.putString("law", h.law.key());
        tag.putInt("prestige", h.prestige);
        tag.putInt("reigns", h.reigns);
        tag.putLong("courtTicks", h.courtTicks);
        if (h.lastCourt != null) {
            tag.putString("lastCourt", h.lastCourt.key());
        }
        if (h.court != null) {
            CompoundTag court = new CompoundTag();
            court.putUUID("id", h.court.id());
            court.putString("event", h.court.event().key());
            for (int i = 0; i < h.court.people().size(); i++) {
                court.putUUID("person" + i, h.court.people().get(i));
            }
            tag.put("court", court);
        }
        tag.putBoolean("noble", h.noble);
        putId(tag, "lord", h.lord);
        putId(tag, "successor", h.successor);
        ListTag petitions = new ListTag();
        for (Petition petition : h.petitions) {
            CompoundTag saved = new CompoundTag();
            saved.putUUID("player", petition.player());
            saved.putString("kind", petition.kind().key());
            putId(saved, "subject", petition.subject());
            petitions.add(saved);
        }
        tag.put("petitions", petitions);
        h.offices.forEach((office, person) -> tag.putUUID("office_" + office.key(), person));
        putId(tag, "anointed", h.anointed);
        if (h.rebellion != null) {
            tag.putUUID("rebel", h.rebellion.player);
            tag.putLong("rebelTicks", h.rebellion.ticks);
        }
        return tag;
    }

    private static House readHouse(CompoundTag tag) {
        House h = new House(tag.getUUID("id"), tag.getString("colony"), tag.getUUID("founder"), tag.getString("name"));
        h.ruler = getId(tag, "ruler");
        h.chosenHeir = getId(tag, "chosenHeir");
        h.law = Law.byKey(tag.getString("law"));
        h.prestige = tag.getInt("prestige");
        h.reigns = tag.getInt("reigns");
        h.courtTicks = tag.getLong("courtTicks");
        h.lastCourt = CourtEvent.byKey(tag.getString("lastCourt"));
        CompoundTag court = tag.getCompound("court");
        CourtEvent event = CourtEvent.byKey(court.getString("event"));
        if (event != null) {
            h.court = new Court(court.getUUID("id"), event, IntStream.range(0, event.people).mapToObj(i -> court.getUUID("person" + i)).toList());
        }
        h.noble = tag.getBoolean("noble");
        h.lord = getId(tag, "lord");
        h.successor = getId(tag, "successor");
        for (Tag entry : tag.getList("petitions", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            Petition.Kind kind = Petition.Kind.byKey(saved.getString("kind"));
            if (kind != null) {
                h.petitions.add(new Petition(saved.getUUID("player"), kind, getId(saved, "subject")));
            }
        }
        for (Office office : Office.values()) {
            UUID person = getId(tag, "office_" + office.key());
            if (person != null) {
                h.offices.put(office, person);
            }
        }
        h.anointed = getId(tag, "anointed");
        if (tag.hasUUID("rebel")) {
            h.rebellion = new Rebellion(tag.getUUID("rebel"), tag.getLong("rebelTicks"));
        }
        return h;
    }

    private static void putId(CompoundTag tag, String key, UUID id) {
        if (id != null) {
            tag.putUUID(key, id);
        }
    }

    private static UUID getId(CompoundTag tag, String key) {
        return tag.hasUUID(key) ? tag.getUUID(key) : null;
    }

    private static void readMap(CompoundTag tag, Map<UUID, CompoundTag> map) {
        tag.getAllKeys().forEach(key -> map.put(UUID.fromString(key), tag.getCompound(key)));
    }
}
