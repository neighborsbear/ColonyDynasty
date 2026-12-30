package com.neighborsbear.colonydynasty.core;

import java.util.Random;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/** 모든 사람과 왕조, 그리고 그 규칙. 마인크래프트와 무관하다. */
public final class DynastyState {
    /** 근친계수를 계산할 때 거슬러 올라가는 최대 횟수. */
    private static final int KINSHIP_STEPS = 12;

    private final Map<UUID, Person> people = new LinkedHashMap<>();
    private final Map<UUID, List<UUID>> children = new HashMap<>();
    /** 입양한 아이. */
    private final Map<UUID, List<UUID>> wards = new HashMap<>();
    private final Map<UUID, House> houses = new LinkedHashMap<>();
    private long nextOrder;
    /** 입양한 아이가 가문을 이을 수 있는지. 설정에서 가져온다. */
    public Adoption adoption = Adoption.LAST;

    // ---- 조회 ----

    public Person person(UUID id) {
        return id == null ? null : people.get(id);
    }

    public Collection<Person> people() {
        return Collections.unmodifiableCollection(people.values());
    }

    public Collection<House> houses() {
        return Collections.unmodifiableCollection(houses.values());
    }

    public House house(UUID id) {
        return id == null ? null : houses.get(id);
    }

    /** 정착지를 다스리는 왕조. */
    public House houseOf(String colony) {
        for (House house : houses.values()) {
            if (!house.noble && house.colony.equals(colony)) {
                return house;
            }
        }
        return null;
    }

    public List<Person> childrenOf(UUID id) {
        return children.getOrDefault(id, List.of()).stream()
                .map(people::get)
                .sorted(Comparator.comparingLong(p -> p.order))
                .toList();
    }

    /** 입양한 아이. 자기가 낳은 아이를 다시 데려온 경우는 뺀다. */
    public List<Person> wardsOf(UUID id) {
        return wards.getOrDefault(id, List.of()).stream()
                .map(people::get)
                .filter(p -> p != null && p.parents().noneMatch(id::equals))
                .sorted(Comparator.comparingLong(p -> p.order))
                .toList();
    }

    /** 낳은 아이와 입양한 아이. */
    public List<Person> raisedBy(UUID id) {
        return Stream.concat(childrenOf(id).stream(), wardsOf(id).stream()).toList();
    }

    public List<Person> members(House house) {
        return people.values().stream()
                .filter(p -> house.id.equals(p.house))
                .sorted(Comparator.<Person>comparingInt(p -> p.houseGeneration).thenComparingLong(p -> p.order))
                .toList();
    }

    /** 혈연, 혼인, 입양으로 이어진 모두. center와 가까운 사람부터 limit명까지 찾고, 태어난 차례로 돌려준다. */
    public List<Person> kinfolk(Person center, int limit) {
        Set<Person> found = new LinkedHashSet<>(List.of(center));
        Deque<Person> queue = new ArrayDeque<>(found);
        while (!queue.isEmpty()) {
            Person at = queue.poll();
            for (Person next : Stream.of(at.family().map(people::get), raisedBy(at.id).stream(), spouses(at).stream()).flatMap(s -> s).filter(Objects::nonNull).toList()) {
                if (found.size() >= limit) {
                    return found.stream().sorted(Comparator.comparingLong(p -> p.order)).toList();
                }
                if (found.add(next)) {
                    queue.add(next);
                }
            }
        }
        return found.stream().sorted(Comparator.comparingLong(p -> p.order)).toList();
    }

    public long nextOrder() {
        return nextOrder;
    }

    // ---- 사람 ----

    /** 저장 파일에서 읽은 사람을 넣는다. */
    public void load(Person person) {
        people.put(person.id, person);
        person.parents().forEach(parent -> children.computeIfAbsent(parent, k -> new ArrayList<>()).add(person.id));
        person.guardians().forEach(parent -> wards.computeIfAbsent(parent, k -> new ArrayList<>()).add(person.id));
        nextOrder = Math.max(nextOrder, person.order + 1);
    }

    public void load(House house) {
        houses.put(house.id, house);
    }

    /** 지금의 게임 시각. */
    public long now;

    public Person addWild(UUID id, String name, boolean female, boolean player, Genome genome) {
        Person person = new Person(id, nextOrder, name, female, player, genome, 0, null, null);
        load(person);
        return person;
    }

    /** 둘의 혼인을 끊는다. 혼인이 끊기는 방식은 예전과 같고, 두 사람 모두에게 이혼으로 적는다. */
    public void part(Person a, Person b) {
        a.spouses.remove(b.id);
        b.spouses.remove(a.id);
        if (b.id.equals(a.partner)) {
            a.partner = a.spouses.stream().findFirst().orElse(null);
        }
        if (a.id.equals(b.partner)) {
            b.partner = b.spouses.stream().findFirst().orElse(null);
        }
        a.again.remove(b.id);
        b.again.remove(a.id);
        a.past.add(new Person.Past(b.id, b.name, false, false));
        b.past.add(new Person.Past(a.id, a.name, false, false));
    }

    /** 산 사람에게 배우자가 죽었다고 적는다. 같은 사람을 두 번 적지 않는다. inherited면 예전 월드에서 이어받은 기록이다. */
    private static void widow(Person living, Person dead, boolean inherited) {
        living.again.remove(dead.id);
        if (living.past.stream().noneMatch(p -> p.id().equals(dead.id) && p.widowed())) {
            living.past.add(new Person.Past(dead.id, dead.name, true, inherited));
        }
    }

    /** 예전 월드를 불러올 때 한 번 돈다. 죽은 사람의 partner가 산 사람이면 그 사람에게 사별을 적는다. */
    public void migrate() {
        for (Person dead : people.values()) {
            Person living = dead.alive || dead.partner == null ? null : person(dead.partner);
            if (living != null && living.alive) {
                widow(living, dead, true);
            }
        }
    }

    /** 아무와도 얽히지 않은 사람의 기록을 지운다. 자녀나 배우자가 있으면 그대로 둔다. */
    public void forget(Person person) {
        if (person.partner == null && !children.containsKey(person.id) && !wards.containsKey(person.id)) {
            people.remove(person.id);
            person.parents().map(children::get).filter(Objects::nonNull).forEach(list -> list.remove(person.id));
            person.guardians().map(wards::get).filter(Objects::nonNull).forEach(list -> list.remove(person.id));
        }
    }

    /** 부모를 아는 사람을 넣는다. 부모 중 하나는 null이어도 된다. */
    public Person addChild(UUID id, String name, boolean female, Genome genome, Person a, Person b) {
        int depth = Math.max(a == null ? 0 : a.depth, b == null ? 0 : b.depth) + 1;
        Person child = new Person(id, nextOrder, name, female, false, genome, depth,
                a == null ? null : a.id, b == null ? null : b.id);
        child.born = now;
        Random random = new Random(id.getMostSignificantBits());
        child.own = Habits.inherit(a, b, random);
        child.inheritCharm(a, b, random);
        load(child);
        // 두 부모의 가문이 다르면 첫 번째 부모를 따른다. 통치 왕조를 우선하는 것은 joinHouse가 한다
        Person housed = a != null && a.house != null ? a : b != null && b.house != null ? b : null;
        if (housed != null) {
            child.house = housed.house;
            child.houseGeneration = housed.houseGeneration + 1;
        }
        return child;
    }

    /** 부모 중 한 명이 이 왕조 사람이면 왕조에 넣는다. */
    public void joinHouse(Person child, House house) {
        if (house == null || house.id.equals(child.house)) {
            return;
        }
        child.parents().map(people::get).filter(p -> p != null && house.id.equals(p.house)).findFirst().ifPresent(p -> {
            child.house = house.id;
            child.houseGeneration = p.houseGeneration + 1;
        });
    }

    /** 아이를 입양한다. b는 a의 배우자이고 null이어도 된다. 양부모에게 가문이 있으면 그 가문 사람이 된다. */
    public void adopt(Person child, Person a, Person b) {
        child.guardians().map(wards::get).filter(Objects::nonNull).forEach(list -> list.remove(child.id));
        child.guardianA = a.id;
        child.guardianB = b == null ? null : b.id;
        child.guardians().forEach(parent -> wards.computeIfAbsent(parent, k -> new ArrayList<>()).add(child.id));
        Person housed = a.house != null ? a : b != null && b.house != null ? b : null;
        if (housed != null && !housed.house.equals(child.house)) {
            child.house = housed.house;
            child.houseGeneration = housed.houseGeneration + 1;
        }
    }

    /** 핏줄이 아니라 입양으로 이 가문 사람이 되었는지. */
    public boolean fostered(House house, Person person) {
        return house.id.equals(person.house) && person.guardianA != null && !person.id.equals(house.founder)
                && person.parents().map(people::get).noneMatch(p -> p != null && house.id.equals(p.house));
    }

    /** 기록에 살아 있는 가족이 하나도 없는 아이인지. */
    public boolean orphan(Person child) {
        return child.alive && !child.adult && !child.player && child.family().map(people::get).noneMatch(p -> p != null && p.alive);
    }

    public void marry(Person a, Person b) {
        for (Person one : List.of(a, b)) {
            // 다른 사람과 한 약혼은 깨진다
            Person old = person(one.betrothed);
            if (old != null && one.id.equals(old.betrothed)) {
                old.betrothed = null;
            }
            one.betrothed = null;
        }
        endDating(a, b);
        a.partner = b.id;
        b.partner = a.id;
        noteAgain(a, b);
        noteAgain(b, a);
    }

    /** 사귄다. 나이와 성별은 보지 않고, 기록도 남기지 않는다. */
    public void date(Person a, Person b) {
        a.dating.add(b.id);
        b.dating.add(a.id);
    }

    /** 사귀기를 그만둔다. 헤어져도 기록은 남지 않는다. */
    public void endDating(Person a, Person b) {
        a.dating.remove(b.id);
        b.dating.remove(a.id);
    }

    /** 약혼한다. 사귀던 사이는 약혼으로 바뀌고, 각자 다른 사람과 한 약혼은 깨진다. 기록은 남기지 않는다. */
    public void engage(Person a, Person b) {
        for (Person one : List.of(a, b)) {
            Person old = person(one.betrothed);
            if (old != null && one.id.equals(old.betrothed)) {
                old.betrothed = null;
            }
            one.betrothed = null;
        }
        endDating(a, b);
        a.betrothed = b.id;
        b.betrothed = a.id;
    }

    /** 약혼을 깬다. 혼인이 아니라서 이혼으로 적지 않고, 기록도 남기지 않는다. */
    public void breakOff(Person a, Person b) {
        if (b.id.equals(a.betrothed)) {
            a.betrothed = null;
        }
        if (a.id.equals(b.betrothed)) {
            b.betrothed = null;
        }
    }

    /** one이 끝난 혼인이 있는 사람이면 two를 다시 맺은 배우자로 적는다. 예전 월드에서 이어받은 기록은 세지 않는다. */
    public void noteAgain(Person one, Person two) {
        if (one.past.stream().anyMatch(p -> !p.inherited())) {
            one.again.add(two.id);
        }
    }

    /** 배우자 모두. 여럿과 혼인한 사람은 먼저 혼인한 차례로 나온다. 죽은 배우자도 들어 있다. */
    public List<Person> spouses(Person person) {
        Set<Person> found = new LinkedHashSet<>();
        Stream.concat(Stream.ofNullable(person.partner), person.spouses.stream()).map(people::get).filter(Objects::nonNull).forEach(found::add);
        found.remove(person);
        return List.copyOf(found);
    }

    // ---- 가족 ----

    /** 정착지 주민 가운데 of의 가족. 혈연이 있거나 형제자매이거나 부모와 자식(입양 포함)인 사람과, 이들의 살아 있는 배우자와 of의 살아 있는 배우자다. of는 들지 않는다. */
    public Set<Person> family(Person of, Collection<Person> among) {
        Set<Person> pool = new HashSet<>(among);
        pool.remove(of);
        Set<Person> family = new HashSet<>();
        for (Person other : pool) {
            if (kinship(other, of) > 0 || siblings(other, of) || direct(other, of)) {
                family.add(other);
            }
        }
        Set<Person> anchors = new HashSet<>(family);
        anchors.add(of);
        for (Person anchor : anchors) {
            for (Person spouse : spouses(anchor)) {
                if (spouse.alive && pool.contains(spouse)) {
                    family.add(spouse);
                }
            }
        }
        return family;
    }

    /** 정착지에서 of의 가족이 차지하는 몫. 주민이 of뿐이면 0이다. */
    public double familyShare(Person of, Collection<Person> among) {
        Set<Person> pool = new HashSet<>(among);
        pool.remove(of);
        return pool.isEmpty() ? 0 : (double) family(of, pool).size() / pool.size();
    }

    /** of와 같은 정착지에 사는 산 사람. 플레이어의 사람도 든다. of는 들지 않는다. */
    public List<Person> residents(Person of) {
        if (of.colony == null) {
            return List.of();
        }
        return people.values().stream().filter(p -> p != of && p.alive && of.colony.equals(p.colony)).toList();
    }

    /** of가 속한 정착지에서 가족이 차지하는 몫. */
    public double familyShare(Person of) {
        return familyShare(of, residents(of));
    }

    /** 가족 몫과 방패만큼 덜 깎인 위신. 몫이 1이고 방패가 1이면 0이다. */
    public static int familyReduce(int loss, double share, double shield) {
        return loss <= 0 ? loss : (int) Math.round(loss * (1 - share * shield));
    }

    // ---- 혈연 ----

    /** 두 사람 사이에서 태어날 아이의 근친계수. */
    public double kinship(Person a, Person b) {
        return kinship(a, b, KINSHIP_STEPS, new HashMap<>());
    }

    private double kinship(Person a, Person b, int steps, Map<String, Double> memo) {
        if (a == null || b == null || steps <= 0) {
            return 0;
        }
        if (a == b) {
            return 0.5 * (1 + kinship(person(a.parentA), person(a.parentB), steps - 1, memo));
        }
        // 깊이가 더 큰 쪽은 상대의 조상일 수 없으므로 그쪽을 부모로 펼친다
        Person younger = a.depth >= b.depth ? a : b;
        Person older = younger == a ? b : a;
        String key = younger.id + "/" + older.id + "/" + steps;
        Double known = memo.get(key);
        if (known != null) {
            return known;
        }
        double result = 0.5 * (kinship(person(younger.parentA), older, steps - 1, memo)
                + kinship(person(younger.parentB), older, steps - 1, memo));
        memo.put(key, result);
        return result;
    }

    public Genome conceive(Person a, Person b, double[] trainingA, double[] trainingB, Rules rules, RandomGenerator random) {
        return Heredity.child(a.genome, b.genome, trainingA, trainingB, kinship(a, b), rules, random);
    }

    // ---- 왕조 ----

    /** 플레이어가 직접 왕조를 연다. 수명이 있으면 초대 통치자가 되고, 없으면 자손이 다스릴 때까지 섭정한다. */
    public House foundAsPlayer(UUID id, String colony, Person player, String name, boolean mortal) {
        House old = houseOf(colony);
        if (old != null) {
            removeHouse(old);
        }
        House house = new House(id, colony, player.id, name);
        if (mortal) {
            house.ruler = player.id;
            house.reigns = 1;
        }
        houses.put(id, house);
        spreadHouse(player, house, 1);
        return house;
    }

    /** 시민 플레이어가 자기 가문을 연다. 왕조는 그대로 있다. lord는 그 플레이어의 계정이다. */
    public House foundNoble(UUID id, String colony, Person player, String name, boolean mortal, UUID lord) {
        House house = new House(id, colony, player.id, name);
        house.noble = true;
        house.lord = lord;
        if (mortal) {
            house.ruler = player.id;
            house.reigns = 1;
        }
        houses.put(id, house);
        spreadHouse(player, house, 1);
        return house;
    }

    /** 왕가와 혈통이나 혼인으로 이어져 있는지. */
    public boolean royal(House ruling, Person person) {
        Person partner = person(person.partner);
        return ruling != null && (ruling.id.equals(person.house) || partner != null && ruling.id.equals(partner.house));
    }

    /** 플레이어 rising이 왕위에 오른다. 다른 가문 사람이면 그 가문이 왕조가 되고 옛 왕조는 oldLord가 이끄는 귀족으로 남는다.
     * 위신은 왕좌를 따라간다. 가문이 없으면 배우자의 왕가에 들어간다. 이제 다스리는 왕조를 돌려준다. */
    public House enthrone(House ruling, Person rising, boolean mortal, Person oldKing, UUID oldLord) {
        House own = house(rising.house);
        House throne = ruling;
        if (own != null && own != ruling) {
            ruling.noble = true;
            ruling.lord = oldLord;
            own.noble = false;
            own.lord = null;
            int prestige = own.prestige;
            own.prestige = ruling.prestige;
            ruling.prestige = prestige;
            throne = own;
        } else {
            if (own == null) {
                Person partner = person(rising.partner);
                rising.house = ruling.id;
                rising.houseGeneration = partner == null ? 1 : partner.houseGeneration;
            }
            if (mortal && !rising.id.equals(ruling.ruler)) {
                crown(ruling, rising);
            } else if (oldKing != null && oldKing != rising && oldKing.id.equals(ruling.ruler)) {
                ruling.ruler = null;
            }
        }
        ruling.court = null;
        ruling.courtTicks = 0;
        ruling.successor = null;
        ruling.petitions.clear();
        ruling.rebellion = null;
        return throne;
    }

    /** 왕좌가 비어 있을 때 대신 다스리는 플레이어. 없으면 null. */
    public Person regent(House house) {
        if (house == null || house.ruler != null) {
            return null;
        }
        return members(house).stream().filter(p -> p.player && p.alive).findFirst().orElse(null);
    }

    /** 왕조를 세운다. 같은 정착지의 옛 왕조는 없어진다. */
    public House found(UUID id, String colony, Person ruler, String name) {
        House old = houseOf(colony);
        if (old != null) {
            removeHouse(old);
        }
        // 플레이어의 아이가 왕조를 열면 플레이어가 시조다
        Person founder = ruler.parents().map(people::get).filter(p -> p != null && p.player && p.house == null)
                .findFirst().orElse(ruler);
        House house = new House(id, colony, founder.id, name);
        house.ruler = ruler.id;
        house.reigns = 1;
        houses.put(id, house);
        if (ruler.house != null) {
            branchOff(ruler, house, ruler.house, 1);
        } else {
            spreadHouse(founder, house, 1);
        }
        return house;
    }

    /** 이미 다른 가문 사람이면 분가한다. 다른 정착지에 사는 자손은 원래 가문에 남는다. */
    private void branchOff(Person person, House house, UUID oldHouse, int generation) {
        person.house = house.id;
        person.houseGeneration = generation;
        for (Person child : childrenOf(person.id)) {
            if (oldHouse.equals(child.house) && (child.colony == null || child.colony.equals(house.colony))) {
                branchOff(child, house, oldHouse, generation + 1);
            }
        }
    }

    private void spreadHouse(Person person, House house, int generation) {
        // 이미 다른 왕조 사람이면 그 자손까지 건드리지 않는다
        if (person.house != null) {
            return;
        }
        person.house = house.id;
        person.houseGeneration = generation;
        childrenOf(person.id).forEach(child -> spreadHouse(child, house, generation + 1));
    }

    public void removeHouse(House house) {
        houses.remove(house.id);
        members(house).forEach(p -> {
            p.house = null;
            p.houseGeneration = 0;
        });
    }

    private boolean canRule(House house, Person person) {
        return person != null && person.alive && !person.player && house.id.equals(person.house)
                && (adoption != Adoption.NEVER || !fostered(house, person))
                && house.colony.equals(person.colony) && !person.id.equals(house.ruler);
    }

    /** 지금 통치자가 물러나면 뒤를 이을 사람. 없으면 null. */
    public Person heir(House house) {
        Person chosen = person(house.chosenHeir);
        if (canRule(house, chosen)) {
            return chosen;
        }
        List<Person> all = members(house).stream().filter(p -> canRule(house, p)).toList();
        // 핏줄이 있으면 입양한 사람은 뒤로 미룬다
        List<Person> blood = adoption == Adoption.EQUAL ? all : all.stream().filter(p -> !fostered(house, p)).toList();
        List<Person> candidates = blood.isEmpty() ? all : blood;
        if (house.law == Law.MERIT) {
            return candidates.stream()
                    .max(Comparator.<Person>comparingInt(p -> p.total()).thenComparingLong(p -> -p.order))
                    .orElse(null);
        }
        // 통치자의 자손에서 찾고, 없으면 한 대씩 거슬러 올라가 방계에서 찾는다
        Person branch = person(house.ruler);
        Set<UUID> visited = new HashSet<>();
        Set<UUID> climbed = new HashSet<>();
        while (branch != null && climbed.add(branch.id)) {
            Person found = firstDescendant(house, branch, candidates, visited);
            if (found != null) {
                return found;
            }
            branch = branch.family().map(people::get).filter(p -> p != null && house.id.equals(p.house)).findFirst().orElse(null);
        }
        Comparator<Person> byAge = Comparator.comparingLong(p -> p.order);
        return candidates.stream().min(house.law == Law.ELDEST ? byAge : byAge.reversed()).orElse(null);
    }

    private Person firstDescendant(House house, Person parent, List<Person> candidates, Set<UUID> visited) {
        if (!visited.add(parent.id)) {
            return null;
        }
        List<Person> line = new ArrayList<>(raisedBy(parent.id));
        line.sort(Comparator.comparingLong(p -> p.order));
        if (house.law == Law.YOUNGEST) {
            Collections.reverse(line);
        }
        for (Person child : line) {
            if (candidates.contains(child)) {
                return child;
            }
            Person found = firstDescendant(house, child, candidates, visited);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** 계승의 결과. 새 통치자가 null이면 공위 상태다. */
    public record Succession(House house, Person oldRuler, Person newRuler, int prestigeLost, boolean allFamily) {
    }

    /** 사람이 죽었다. 통치자였다면 계승 결과를, 아니면 null을 돌려준다. */
    public Succession die(Person person, Rules rules) {
        // 가족 몫은 죽기 전의 정착지로 잰다
        double share = familyShare(person);
        person.alive = false;
        person.died = Math.max(1, now);
        person.colony = null;
        // 죽은 사람을 배우자로 둔 산 사람에게는 사별로 적는다
        for (Person other : people.values()) {
            if (other.alive && (person.id.equals(other.partner) || other.spouses.contains(person.id))) {
                other.again.remove(person.id);
                widow(other, person, false);
            }
        }
        Person partner = person(person.partner);
        if (partner != null && person.id.equals(partner.partner)) {
            partner.partner = null;
        }
        Person betrothed = person(person.betrothed);
        if (betrothed != null && person.id.equals(betrothed.betrothed)) {
            betrothed.betrothed = null;
        }
        person.betrothed = null;
        for (UUID id : List.copyOf(person.dating)) {
            Person lover = person(id);
            if (lover != null) {
                lover.dating.remove(person.id);
            }
        }
        person.dating.clear();
        House house = house(person.house);
        if (house == null || !person.id.equals(house.ruler)) {
            return null;
        }
        Person heir = heir(house);
        if (heir != null) {
            crown(house, heir);
            house.prestige += rules.prestigeSuccession();
            return new Succession(house, person, heir, 0, false);
        }
        house.ruler = null;
        house.chosenHeir = null;
        // 섭정할 플레이어가 있으면 왕조가 흔들리지 않는다
        int base = regent(house) != null ? 0 : soften((int) Math.round(house.prestige * rules.crisisLoss()), person, true);
        // 주민이 모두 가족이면 가족 몫만큼 덜 떨어진다
        int lost = familyReduce(base, share, rules.familyShield());
        house.prestige -= lost;
        return new Succession(house, person, null, lost, share >= 1 && base >= 1);
    }

    private void crown(House house, Person heir) {
        house.ruler = heir.id;
        house.chosenHeir = null;
        house.reigns++;
    }

    /** 공위 상태면 정착지에 있는 가문 사람을 즉위시킨다. 섭정이 있으면 어른만 즉위한다. 즉위한 사람 또는 null. */
    public Person fillThrone(House house) {
        if (house == null || house.ruler != null) {
            return null;
        }
        Person heir = heir(house);
        if (heir == null || !heir.adult && regent(house) != null) {
            return null;
        }
        crown(house, heir);
        return heir;
    }

    /** 플레이어 old가 죽었을 때 이어받을 사람. 가문을 이끌었으면(leads) 후계자나 지금의 통치자,
     * 이끌지 않았으면 자기 자손이나 다른 가족이다. 가문이 없으면 자기 자손. 없으면 null. */
    public Person nextLife(Person old, boolean leads) {
        House house = house(old.house);
        if (house == null) {
            return descendant(old, new HashSet<>());
        }
        if (!leads) {
            // 왕좌와 후계자의 자리는 왕이 정한다
            Person own = descendant(old, new HashSet<>());
            Person heir = heir(house);
            return own != null ? own : members(house).stream().filter(p -> canRule(house, p) && p != heir && p != old).findFirst().orElse(null);
        }
        if (old.id.equals(house.ruler) || house.ruler == null) {
            return heir(house);
        }
        Person ruler = person(house.ruler);
        if (ruler == null || !ruler.player) {
            return ruler;
        }
        // 다른 플레이어가 다스리고 있으면 그 사람을 빼앗지 않는다
        Person own = descendant(old, new HashSet<>());
        return own != null ? own : heir(house);
    }

    /** 정착지에 살고 있는 맏이 쪽 자손. 다른 플레이어가 맡은 사람과 가문을 다스리는 사람은 건너뛴다. */
    private Person descendant(Person parent, Set<UUID> visited) {
        if (!visited.add(parent.id)) {
            return null;
        }
        for (Person child : raisedBy(parent.id)) {
            House house = house(child.house);
            boolean reigning = house != null && child.id.equals(house.ruler);
            Person found = child.alive && !child.player && child.colony != null && !reigning ? child : descendant(child, visited);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** 플레이어의 삶을 다음 사람에게 넘긴다. next는 nextLife가 고른 사람이고, null이면 먼 친척이 새로 나타난다.
     * 가문을 이끌던 사람(leads)만 왕좌를 이어받는다. */
    public Succession passOn(Person old, Person next, boolean leads, UUID relativeId, String relativeName, Genome relativeGenome, Rules rules) {
        House house = house(old.house);
        String colony = house == null ? old.colony : house.colony;
        old.player = false;
        Succession succession = die(old, rules);
        if (next == null) {
            next = addWild(relativeId, relativeName, old.female, true, relativeGenome);
            next.house = old.house;
            next.houseGeneration = old.houseGeneration + 1;
        }
        // 이어받을 사람을 표시하기 전에 본다. 다른 플레이어의 왕좌는 건드리지 않는다
        Person ruler = house == null ? null : person(house.ruler);
        boolean crowned = ruler != null && (ruler == next || ruler.player);
        next.traits();
        next.player = true;
        if (next.colony == null) {
            next.colony = colony;
        }
        if (house != null && leads && !crowned) {
            crown(house, next);
        }
        return succession != null ? succession : new Succession(house, old, next, 0, false);
    }

    /** 부모와 자식, 조부모와 손주처럼 곧장 이어진 사이인지. 입양한 사이도 같다. 이 사이의 혼인은 없다. */
    public boolean direct(Person a, Person b) {
        return a == b || raised(a, b, new HashSet<>()) || raised(b, a, new HashSet<>());
    }

    /** person이 ancestor의 자손이거나, 입양으로 이어진 자손인지. */
    public boolean raised(Person person, Person ancestor) {
        return raised(person, ancestor, new HashSet<>());
    }

    private boolean raised(Person person, Person ancestor, Set<UUID> visited) {
        return visited.add(person.id) && person.family().map(people::get)
                .anyMatch(p -> p != null && (p == ancestor || raised(p, ancestor, visited)));
    }

    /** 혼인할 때 느끼는 가까움. 근친계수이고, 핏줄이 달라도 한집에서 자란 남매는 가깝게 느낀다. */
    public double closeness(Person a, Person b) {
        return Math.max(kinship(a, b), siblings(a, b) ? Kin.NEAR : 0);
    }

    /** 낳거나 키운 부모가 하나라도 같은 형제자매인지. */
    public boolean siblings(Person a, Person b) {
        return a != b && a.family().anyMatch(id -> b.family().anyMatch(id::equals));
    }

    /** person이 ancestor의 자손인지. */
    public boolean descends(Person person, Person ancestor) {
        // 부모의 깊이는 항상 자식보다 작아서 끝없이 돌지 않는다
        return person.depth > ancestor.depth && person.parents().map(people::get)
                .anyMatch(p -> p != null && (p == ancestor || descends(p, ancestor)));
    }

    /** 살아 있는 플레이어가 next의 삶으로 옮겨 간다. old는 시민으로 남는다. 불사의 시조는 다스리지 않으므로 왕좌가 빌 수 있다. */
    public void handOver(Person old, Person next, boolean mortal, boolean leads) {
        next.traits();
        old.player = false;
        old.colony = next.colony;
        next.player = true;
        House house = house(old.house);
        if (house == null || !leads || !house.id.equals(next.house)) {
            return;
        }
        if (next.id.equals(house.chosenHeir)) {
            house.chosenHeir = null;
        }
        if (mortal && !next.id.equals(house.ruler)) {
            crown(house, next);
        } else if (!mortal && next.id.equals(house.ruler)) {
            house.ruler = null;
        }
    }

    /** 가문을 대표하는 사람. 통치자가 없으면 섭정이다. 없으면 null. */
    public Person head(House house) {
        Person ruler = person(house.ruler);
        return ruler != null ? ruler : regent(house);
    }

    /** 가문을 대표하는 사람 덕에 덜 깎이고 남은 손실. */
    public static int soften(int loss, Person head, boolean scandal) {
        return head == null || loss <= 0 ? loss : (int) Math.round(loss * (1 - head.shield(scandal)));
    }

    /** 위신을 더한다. 작위가 올랐으면 새 작위, 아니면 null. */
    public Rank addPrestige(House house, int amount) {
        Rank before = house.rank();
        house.prestige = Math.max(0, house.prestige + amount);
        Rank after = house.rank();
        return after.ordinal() > before.ordinal() ? after : null;
    }

    // ---- 효과 ----

    /** 태어날 때 능력에 더할 레벨. */
    public int birthLevels(Person person, Aptitude aptitude, House ruling, Rules rules) {
        double levels = Math.max(0, (person.effective(aptitude) - 40) / 5.0) * rules.birthLevelMultiplier();
        return (int) Math.round(levels) + (ruling == null ? 0 : ruling.rank().birthLevels);
    }

    /** 경험치 배율. nation은 국가가 주는 보너스다. */
    public double learning(Person person, Aptitude aptitude, House ruling, double nation, Rules rules) {
        double bonus = Math.max(-0.5, Math.min(0.7, (person.effective(aptitude) - 50) / 100.0));
        if (ruling != null) {
            bonus += ruling.rank().learning;
            Person ruler = person(ruling.ruler);
            if (ruler != null) {
                bonus += Math.max(0, Math.min(0.17, (ruler.effective(aptitude) - 50) / 400.0));
            }
        }
        return Math.max(0.1, 1 + (bonus + nation) * rules.learningMultiplier());
    }
}
