package com.neighborsbear.colonydynasty.core;

import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

/** 가계도에 있는 한 사람. 죽거나 정착지를 떠나도 남는다. */
public final class Person {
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
    /** 어른이 된 뒤로 산 시간(틱). */
    public long age;
    public UUID partner;
    public UUID house;
    /** 시조가 1대다. 가문이 없으면 0. */
    public int houseGeneration;
    /** 지금 사는 정착지. 정착지 밖에 있으면 null. */
    public String colony;
    /** 죽은 것을 안 게임 시각. 살아 있으면 0. */
    public long died;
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

    public Stream<UUID> parents() {
        return Stream.of(parentA, parentB).filter(Objects::nonNull).distinct();
    }
}
