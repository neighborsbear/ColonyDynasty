package com.neighborsbear.colonydynasty.core;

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
    /** 어른이 된 뒤로 산 시간(틱). */
    public long age;
    /** 시민과의 혼인에서 정해지는 배우자. 플레이어끼리의 혼인은 spouses에만 쌓는다. */
    public UUID partner;
    /** 플레이어끼리 맺은 혼인의 상대 전부. 중혼이 되고 제약은 없다. */
    public final Set<UUID> spouses = new LinkedHashSet<>();
    /** 약혼한 사람. */
    public UUID betrothed;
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
