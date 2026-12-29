package com.neighborsbear.colonydynasty.core;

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

/** 모든 사람과 왕조, 그리고 그 규칙. 마인크래프트와 무관하다. */
public final class DynastyState {
    /** 근친계수를 계산할 때 거슬러 올라가는 최대 횟수. */
    private static final int KINSHIP_STEPS = 12;

    private final Map<UUID, Person> people = new LinkedHashMap<>();
    private final Map<UUID, List<UUID>> children = new HashMap<>();
    private final Map<UUID, House> houses = new LinkedHashMap<>();
    private long nextOrder;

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

    public List<Person> members(House house) {
        return people.values().stream()
                .filter(p -> house.id.equals(p.house))
                .sorted(Comparator.<Person>comparingInt(p -> p.houseGeneration).thenComparingLong(p -> p.order))
                .toList();
    }

    /** level대 위의 조상. 1이 부모다. 기록이 없으면 비어 있다. */
    public List<Person> ancestors(Person person, int level) {
        Set<Person> row = new LinkedHashSet<>(List.of(person));
        for (int i = 0; i < level && !row.isEmpty(); i++) {
            Set<Person> above = new LinkedHashSet<>();
            row.forEach(p -> p.parents().map(people::get).filter(Objects::nonNull).forEach(above::add));
            row = above;
        }
        return List.copyOf(row);
    }

    /** 순서를 지키며 limit명까지 고른다. 자리가 모자라면 first에 맞는 사람이 먼저다. */
    public static <T> List<T> pick(List<T> all, int limit, Predicate<T> first) {
        if (all.size() <= limit) {
            return all;
        }
        Set<T> chosen = new HashSet<>(all.stream().filter(first).limit(limit).toList());
        all.stream().filter(first.negate()).limit(limit - chosen.size()).forEach(chosen::add);
        return all.stream().filter(chosen::contains).toList();
    }

    public long nextOrder() {
        return nextOrder;
    }

    // ---- 사람 ----

    /** 저장 파일에서 읽은 사람을 넣는다. */
    public void load(Person person) {
        people.put(person.id, person);
        person.parents().forEach(parent -> children.computeIfAbsent(parent, k -> new ArrayList<>()).add(person.id));
        nextOrder = Math.max(nextOrder, person.order + 1);
    }

    public void load(House house) {
        houses.put(house.id, house);
    }

    public Person addWild(UUID id, String name, boolean female, boolean player, Genome genome) {
        Person person = new Person(id, nextOrder, name, female, player, genome, 0, null, null);
        load(person);
        return person;
    }

    /** 아무와도 얽히지 않은 사람의 기록을 지운다. 자녀나 배우자가 있으면 그대로 둔다. */
    public void forget(Person person) {
        if (person.partner == null && !children.containsKey(person.id)) {
            people.remove(person.id);
            person.parents().map(children::get).filter(Objects::nonNull).forEach(list -> list.remove(person.id));
        }
    }

    /** 부모를 아는 사람을 넣는다. 부모 중 하나는 null이어도 된다. */
    public Person addChild(UUID id, String name, boolean female, Genome genome, Person a, Person b) {
        int depth = Math.max(a == null ? 0 : a.depth, b == null ? 0 : b.depth) + 1;
        Person child = new Person(id, nextOrder, name, female, false, genome, depth,
                a == null ? null : a.id, b == null ? null : b.id);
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

    public void marry(Person a, Person b) {
        a.partner = b.id;
        b.partner = a.id;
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
                && house.colony.equals(person.colony) && !person.id.equals(house.ruler);
    }

    /** 지금 통치자가 물러나면 뒤를 이을 사람. 없으면 null. */
    public Person heir(House house) {
        Person chosen = person(house.chosenHeir);
        if (canRule(house, chosen)) {
            return chosen;
        }
        List<Person> candidates = members(house).stream().filter(p -> canRule(house, p)).toList();
        if (house.law == Law.MERIT) {
            return candidates.stream()
                    .max(Comparator.<Person>comparingInt(p -> p.total()).thenComparingLong(p -> -p.order))
                    .orElse(null);
        }
        // 통치자의 자손에서 찾고, 없으면 한 대씩 거슬러 올라가 방계에서 찾는다
        Person branch = person(house.ruler);
        Set<UUID> visited = new HashSet<>();
        while (branch != null) {
            Person found = firstDescendant(house, branch, visited);
            if (found != null) {
                return found;
            }
            branch = branch.parents().map(people::get).filter(p -> p != null && house.id.equals(p.house)).findFirst().orElse(null);
        }
        Comparator<Person> byAge = Comparator.comparingLong(p -> p.order);
        return candidates.stream().min(house.law == Law.ELDEST ? byAge : byAge.reversed()).orElse(null);
    }

    private Person firstDescendant(House house, Person parent, Set<UUID> visited) {
        if (!visited.add(parent.id)) {
            return null;
        }
        List<Person> line = new ArrayList<>(childrenOf(parent.id));
        if (house.law == Law.YOUNGEST) {
            Collections.reverse(line);
        }
        for (Person child : line) {
            if (canRule(house, child)) {
                return child;
            }
            Person found = firstDescendant(house, child, visited);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** 계승의 결과. 새 통치자가 null이면 공위 상태다. */
    public record Succession(House house, Person oldRuler, Person newRuler, int prestigeLost) {
    }

    /** 사람이 죽었다. 통치자였다면 계승 결과를, 아니면 null을 돌려준다. */
    public Succession die(Person person, Rules rules) {
        person.alive = false;
        person.colony = null;
        Person partner = person(person.partner);
        if (partner != null && person.id.equals(partner.partner)) {
            partner.partner = null;
        }
        House house = house(person.house);
        if (house == null || !person.id.equals(house.ruler)) {
            return null;
        }
        Person heir = heir(house);
        if (heir != null) {
            crown(house, heir);
            house.prestige += rules.prestigeSuccession();
            return new Succession(house, person, heir, 0);
        }
        house.ruler = null;
        house.chosenHeir = null;
        // 섭정할 플레이어가 있으면 왕조가 흔들리지 않는다
        int lost = regent(house) != null ? 0 : (int) Math.round(house.prestige * rules.crisisLoss());
        house.prestige -= lost;
        return new Succession(house, person, null, lost);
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
        for (Person child : childrenOf(parent.id)) {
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
        next.player = true;
        next.adult = true;
        if (next.colony == null) {
            next.colony = colony;
        }
        if (house != null && leads && !crowned) {
            crown(house, next);
        }
        return succession != null ? succession : new Succession(house, old, next, 0);
    }

    /** 부모와 자식, 조부모와 손주처럼 곧장 이어진 핏줄인지. 이 사이의 혼인은 없다. */
    public boolean direct(Person a, Person b) {
        return a == b || descends(a, b) || descends(b, a);
    }

    /** person이 ancestor의 자손인지. */
    public boolean descends(Person person, Person ancestor) {
        // 부모의 깊이는 항상 자식보다 작아서 끝없이 돌지 않는다
        return person.depth > ancestor.depth && person.parents().map(people::get)
                .anyMatch(p -> p != null && (p == ancestor || descends(p, ancestor)));
    }

    /** 살아 있는 플레이어가 next의 삶으로 옮겨 간다. old는 시민으로 남는다. 불사의 시조는 다스리지 않으므로 왕좌가 빌 수 있다. */
    public void handOver(Person old, Person next, boolean mortal, boolean leads) {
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
