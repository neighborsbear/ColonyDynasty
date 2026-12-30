package com.neighborsbear.colonydynasty.core;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.EnumSet;
import java.util.Random;
import java.util.TreeMap;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** 가계도에 있는 한 사람. 죽거나 정착지를 떠나도 남는다. */
public final class Person {
    /** 한 사람에 대한 마음의 한계와, 마음에 두는 사람 수. */
    private static final int FEELING = 60;
    private static final int REMEMBERED = 12;

    public final UUID id;
    public final long order;
    public final Genome genome;
    /** 가계도에서의 깊이. 부모는 항상 자식보다 작다. */
    public final int depth;
    public final UUID parentA;
    public final UUID parentB;

    /** 지금 플레이어가 맡고 있는 사람인지. 플레이어가 후계자를 이어받으면 바뀐다. */
    public boolean player;
    public String name;
    public boolean female;
    public boolean alive = true;
    public boolean adult = true;
    /** 불임 치유 약을 먹었다. 불임 특성이 있어도 아이를 가질 수 있다. */
    public boolean cured;
    /** 기록이 없는 사람의 태어난 때. */
    public static final long UNKNOWN = Long.MIN_VALUE;
    /** 태어난 게임 시각. 태어난 것을 모르는 어른은 어린 시절을 {@link #CHILDHOOD}일로 친다. */
    public long born = UNKNOWN;
    /** 태어난 기록이 없는 어른이 보냈다고 치는 어린 시절(일). */
    public static final int CHILDHOOD = 10;
    /** 수명을 셀 때 쓰는, 어른이 된 뒤로 늙은 시간(틱). 젊어지면 줄어든다. */
    public long age;
    /** 시민과의 혼인에서 정해지는 배우자. 플레이어끼리의 혼인은 spouses에만 쌓는다. */
    public UUID partner;
    /** 플레이어끼리 맺은 혼인의 상대 전부. 중혼이 되고 제약은 없다. */
    public final Set<UUID> spouses = new LinkedHashSet<>();
    /** 끝난 혼인. 차례대로 쌓는다. */
    public final List<Past> past = new ArrayList<>();
    /** 끝난 혼인 뒤에 다시 맺은 살아 있는 배우자의 id. 지금 배우자 가운데 여기 든 사람이 있으면 재혼이다. */
    public final Set<UUID> again = new LinkedHashSet<>();

    /** 끝난 혼인 하나. widowed면 상대가 죽어서 끝났고, 아니면 이혼이다. inherited면 예전 월드에서 이어받은 기록이다. */
    public record Past(UUID id, String name, boolean widowed, boolean inherited) {
    }
    /** 약혼한 사람. */
    public UUID betrothed;
    /** 사귀는 사람. 기록이 남지 않고, 나이와 성별은 보지 않는다. */
    public final Set<UUID> dating = new LinkedHashSet<>();
    /** 입양한 부모. 낳은 부모의 기록은 그대로 남는다. */
    public UUID guardianA;
    public UUID guardianB;
    /** 부모가 보육원에 맡겨 두었는지. */
    public boolean nursed;
    /** 고용인으로 하는 일과 고용한 플레이어. 고용인이 아니면 null. */
    public Servant service;
    public UUID master;
    /** 급여를 못 받은 날. */
    public int unpaid;
    public UUID house;
    /** 시조가 1대다. 가문이 없으면 0. */
    public int houseGeneration;
    /** 지금 사는 정착지. 정착지 밖에 있으면 null. */
    public String colony;
    /** 이름을 새긴 묘비의 자리(BlockPos.asLong). 없으면 null. */
    public Long grave;
    /** 죽은 것을 안 게임 시각. 살아 있으면 0. */
    public long died;
    /** 재능마다 배워서 는 값. 타고난 재능과 달리 물려주지 않는다. */
    public final double[] learned = new double[Aptitude.COUNT];
    /** 자라면서 바뀐 성격. 타고난 그대로면 null. */
    public Personality nature;
    /** 성인식에서 얻은 별명의 이름. 없으면 null. */
    public String epithet;
    /** 살면서 생긴 다른 사람에 대한 마음. 성격과 혈연으로 정해지는 마음에 더한다. */
    public final Map<UUID, Integer> feelings = new HashMap<>();
    /** 배우는 시기의 아이만 갖는다. */
    public Youth youth;
    /** 이 모드의 특성. 아직 정하지 않았으면 null이고, {@link #traits()}가 정한다. */
    public Set<Trait> own;
    /** 버릇이 든 정도(0~1). 0과 이미 몸에 밴 1은 적지 않는다. */
    public final Map<Trait, Double> habits = new EnumMap<>(Trait.class);
    /** 타고난 카리스마(1~100). 0이면 아직 정하지 않았다. */
    public int charm;
    /** 살면서 쌓은 영향력(0~100). */
    public double influence;
    /** 모험가로서의 명성(0~1). 플레이어만 갖고, 저장하지 않는다. */
    public double renown;
    /** 플레이어인 동안의 마인콜로니 능력 레벨. 능력 이름마다 하나씩이다. */
    public final Map<String, Double> skills = new TreeMap<>();
    /** 오래전에 죽어 기록을 간소하게 줄였는지. */
    public boolean archived;

    public Person(UUID id, long order, String name, boolean female, boolean player, Genome genome, int depth,
                  UUID parentA, UUID parentB) {
        this.id = Objects.requireNonNull(id);
        this.order = order;
        this.name = name;
        this.female = female;
        this.player = player;
        this.genome = genome;
        this.depth = depth;
        this.parentA = parentA;
        this.parentB = parentB;
    }

    /** 배운 것까지 더한 재능. */
    public int effective(Aptitude aptitude) {
        return genome.effective(aptitude) + (int) learned[aptitude.ordinal()];
    }

    // ---- 특성 ----

    /** 이 모드의 특성. 플레이어로 태어난 사람은 아무것도 없이 시작한다. */
    public Set<Trait> traits() {
        if (own == null) {
            own = player ? EnumSet.noneOf(Trait.class) : Habits.wild(id);
        }
        return own;
    }

    public boolean has(Trait trait) {
        return traits().contains(trait);
    }

    /** 특성을 얻는다. 반대되는 것은 사라진다. */
    public void gain(Trait trait) {
        traits().add(trait);
        habits.remove(trait);
        if (trait.opposite() != null) {
            own.remove(trait.opposite());
            habits.remove(trait.opposite());
        }
    }

    public void lose(Trait trait) {
        traits().remove(trait);
        habits.remove(trait);
    }

    /** 버릇이 든 정도. 몸에 밴 것은 1이고, 이미 가진 것이 옅어지는 중이면 그보다 작다. */
    public double habit(Trait trait) {
        return habits.getOrDefault(trait, has(trait) ? 1.0 : 0.0);
    }

    /** 그렇게 산 만큼 버릇이 들거나 옅어진다. 특성을 새로 얻으면 1, 잃으면 -1, 그대로면 0을 돌려준다. */
    public int live(Trait trait, double amount) {
        double now = habit(trait) + amount;
        if (now > 1 - 1e-6) {
            boolean had = has(trait);
            gain(trait);
            return had ? 0 : 1;
        }
        if (now < 1e-6) {
            boolean had = has(trait);
            lose(trait);
            return had ? -1 : 0;
        }
        habits.put(trait, now);
        return 0;
    }

    // ---- 카리스마와 영향력 ----

    /** 사람을 끄는 힘. 타고나고, 아름다우면 더 크다. */
    public int charisma() {
        if (charm == 0) {
            Random random = new Random(id.getMostSignificantBits() ^ 0x2545F491L);
            charm = clamp(50 + (int) Math.round(random.nextGaussian() * 15));
        }
        return Math.min(100, charm + (has(Trait.BEAUTY) ? 10 : 0));
    }

    /** 부모의 카리스마를 물려받는다. 모르는 부모는 null이다. */
    void inheritCharm(Person a, Person b, Random random) {
        double mean = ((a == null ? 50 : a.bareCharm()) + (b == null ? 50 : b.bareCharm())) / 2.0;
        charm = clamp((int) Math.round(mean + random.nextGaussian() * 10));
    }

    private int bareCharm() {
        charisma();
        return charm;
    }

    private static int clamp(int value) {
        return Math.max(1, Math.min(100, value));
    }

    /** 영향력이 커진다. 클수록 더디게 는다. */
    public void impress(double amount) {
        influence = Math.min(100, influence + amount * (1 - influence / 110));
    }

    /** 위신이 깎일 때 막아 내는 몫(0~1). 추문과 계승은 카리스마가, 전쟁과 반란은 영향력이 막고, 명성은 둘 다 돕는다. */
    public double shield(boolean scandal) {
        double charm = Math.max(0, charisma() - 30) / 70.0;
        double sway = influence / 100;
        return Math.min(1, (scandal ? 0.7 * charm + 0.1 * sway : 0.7 * sway + 0.1 * charm) + 0.2 * renown);
    }

    /** 능력 계승법에서 비교하는 값. */
    public int total() {
        int sum = 0;
        for (Aptitude aptitude : Aptitude.values()) {
            sum += effective(aptitude);
        }
        return sum;
    }

    public void learn(Aptitude aptitude, double amount) {
        learned[aptitude.ordinal()] = Math.min(Youth.MOST, learned[aptitude.ordinal()] + amount);
    }

    /** 이 사람을 보는 마음이 달라진다. 오래된 작은 일부터 잊는다. */
    public void feel(Person other, int amount) {
        if (other == this || amount == 0) {
            return;
        }
        feelings.merge(other.id, amount, (a, b) -> Math.max(-FEELING, Math.min(FEELING, a + b)));
        if (feelings.get(other.id) == 0) {
            feelings.remove(other.id);
        }
        if (feelings.size() > REMEMBERED) {
            feelings.remove(feelings.entrySet().stream().filter(e -> !e.getKey().equals(other.id))
                    .min(Comparator.comparingInt(e -> Math.abs(e.getValue()))).orElseThrow().getKey());
        }
    }

    /** 태어나서 지금까지 산 날. 죽은 사람은 죽은 날까지 센다. */
    public long days(long now) {
        if (born == UNKNOWN) {
            born = now - (adult ? CHILDHOOD * Life.DAY + age : youth == null ? 0 : Life.DAY + youth.time);
        }
        return Math.max(0, (alive || died == 0 ? now : died) - born) / Life.DAY;
    }

    /** 부모와 자식 사이인지. 입양한 사이도 같다. */
    public boolean parentOrChild(Person other) {
        return family().anyMatch(other.id::equals) || other.family().anyMatch(id::equals);
    }

    public Personality personality() {
        return nature != null ? nature : Personality.of(id);
    }

    /** 어떻게 자랐는지에 맞는 별명. 가장 많이 배운 재능을 따르고, 배운 것이 적으면 성격을 따른다. */
    public String nickname() {
        Aptitude best = Aptitude.MIGHT;
        for (Aptitude aptitude : Aptitude.values()) {
            if (learned[aptitude.ordinal()] > learned[best.ordinal()]) {
                best = aptitude;
            }
        }
        double most = learned[best.ordinal()];
        return most < 5 ? personality().key() : best.key() + (most < 14 ? "_1" : "_2");
    }

    /** 입양한 부모. */
    public Stream<UUID> guardians() {
        return Stream.of(guardianA, guardianB).filter(Objects::nonNull).distinct();
    }

    /** 낳은 부모와 입양한 부모. */
    public Stream<UUID> family() {
        return Stream.concat(parents(), guardians()).distinct();
    }

    public Stream<UUID> parents() {
        return Stream.of(parentA, parentB).filter(Objects::nonNull).distinct();
    }
}
