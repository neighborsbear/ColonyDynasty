package com.neighborsbear.colonydynasty.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * NPC가 다스리는 이웃. 숫자 몇 개만 저장하고, 아무도 보지 않는 동안의 일은 다시 찾았을 때 열흘 단위로 한꺼번에 계산한다.
 * 같은 시드와 같은 날이면 언제 계산해도 결과가 같다.
 */
public final class Land {
    /** 한 번에 계산하는 날수. */
    public static final int STEP = 10;
    /** 오래 비워 두어도 이만큼만 계산한다. */
    private static final int MAX_STEPS = 200;
    /** 새 통치자가 들어설 확률. 평균 250일마다 한 번이다. */
    private static final double NEW_RULER = 0.04;
    private static final double[] ODDS = {0.10, 0.17, 0.22, 0.26, 0.30, 0.34, 0.38};
    private static final Tale.Kind[] KINDS = {Tale.Kind.HARVEST, Tale.Kind.FEAST, Tale.Kind.HERO, Tale.Kind.SCHOLAR, Tale.Kind.PLAGUE, Tale.Kind.FIRE, Tale.Kind.BANDITS};

    /** 건물 하나의 자리. */
    public static final class Plot {
        /** 건물의 종류. */
        public final String kind;
        public final int x;
        public final int y;
        public final int z;
        /** 돌려 놓은 뒤의 크기. x와 z는 가장 작은 모서리, y는 땅의 높이다. */
        public final int width;
        public final int depth;
        public final int rotation;
        /** 지금 서 있는 건물의 단계. 0이면 아직 짓지 않았다. */
        public int level;
        /** 플레이어가 손댄 자리. 다시는 고치지 않는다. */
        public boolean touched;

        public Plot(String kind, int x, int y, int z, int width, int depth, int rotation) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.z = z;
            this.width = width;
            this.depth = depth;
            this.rotation = rotation;
        }

        /** margin칸의 여유를 두고 이 상자와 겹치는지. */
        public boolean overlaps(int x, int z, int width, int depth, int margin) {
            return x < this.x + this.width + margin && this.x < x + width + margin && z < this.z + this.depth + margin && this.z < z + depth + margin;
        }
    }

    public final UUID id;
    public final String dimension;
    public final int x;
    public final int z;
    public final long seed;
    public Scale scale;
    public final Good good;
    public final Good lack;
    public String name;
    /** 건물의 양식. 처음 눈에 보일 때 지형을 보고 정한다. */
    public String style = "";
    /** 마을의 높이. 아직 가 보지 않았으면 Integer.MIN_VALUE. */
    public int y = Integer.MIN_VALUE;

    public double people;
    /** 발전도 0~100. */
    public double growth;
    public double army;
    public double wealth;
    /** 여기까지 계산했다. 언제나 STEP의 배수다. */
    public long day;
    /** 지금까지 바뀐 통치자 수. */
    public int reign;

    /** 결정권을 가진 플레이어 계정. 스스로 다스리면 null. */
    public UUID owner;
    /** 결정권을 가진 플레이어에게 바칠 세금을 마지막으로 거둔 날. 조공도 같다. */
    public long taxed;
    /** 조공만 바치는지. owner가 있을 때만 뜻이 있다. */
    public boolean tributary;
    /** 다른 이웃에게 함락되었으면 그 이웃. */
    public UUID liege;
    /** 속국인지. 스스로 다스리지만 owner에게 세금의 일부를 바치고 싸움을 돕는다. owner와 tributary가 함께 있을 때만 뜻이 있다. */
    public boolean vassal;
    /** 충성도 0~100. 다스리는 땅과 속국에서 보인다. */
    public int loyalty = 50;
    /** 예전에 이 땅을 다스리던 플레이어. 잃은 땅의 명분이 된다. 다시 다스리면 지운다. */
    public UUID former;
    public boolean ruined;
    /** 건물이 불타 무너진 모습으로 바뀌었는지. */
    public boolean razed;
    /** 시작 왕국인지. 누구도 빼앗거나 무너뜨리지 못한다. */
    public boolean start;
    /** 이 날까지 사람들이 몸을 사린다. */
    public long hush;
    /** 나는 것과 사들이는 것의 이름. 맨 앞이 대표다. 처음 쓸 때 정한다. */
    public final List<String> goods = new ArrayList<>();
    public final List<String> wants = new ArrayList<>();
    /** soldDay에 사람(slot)마다 거래별로 팔린 수. 재고가 새로 차면 비운다. */
    public final Map<Integer, int[]> sold = new HashMap<>();
    public long soldDay = Long.MIN_VALUE;
    /** 이곳에서 마지막으로 왕관을 쓴 사람. 없으면 null. */
    public UUID crowned;
    /** 특산품이 여덟 가지뿐이던 때부터 있던 마을인지. good과 lack을 그대로 쓴다. */
    public boolean settledGoods;
    /** 특산품을 고르는 판의 번호. 예전에 저장한 마을은 0이고, 새로 고른 마을은 지금 판의 번호다. */
    public int goodsEdition = 1;
    /** 플레이어가 한 번이라도 가 보았거나 소식을 들었는지. */
    public boolean known;

    public final Map<UUID, Relation> relations = new HashMap<>();
    public final List<Plot> plots = new ArrayList<>();
    /** 다음에 살펴볼 건물 자리의 번호. */
    public int searched;
    /** 모험가 길드 건물. 큰 도시와 시작 왕국에만 있고 다른 건물의 차례에는 들지 않는다. 없으면 null. */
    public Plot guild;
    public int guildSearched;
    /** 말 상인의 마구간. 길드처럼 다른 건물의 차례에는 들지 않는다. 없으면 null. */
    public Plot stable;
    public int stableSearched;
    /** 환전소. 없으면 null. */
    public Plot exchange;
    public int exchangeSearched;
    /** 배 상인의 항구. 물가 마을에만 있다. 없으면 null. */
    public Plot wharf;
    public int wharfSearched;
    /** 플레이어가 블록을 놓은 청크. 여기에는 새 건물을 짓지 않는다. */
    public final Set<Long> claimed = new HashSet<>();
    /** 플레이어와 얽혀 고정된 사람과 그 자리. 이들만 가계도의 진짜 사람이다. */
    public final Map<UUID, Integer> met = new LinkedHashMap<>();
    /** 자리마다 지금까지 바뀐 사람 수. 죽거나 떠나면 그 자리에 다른 사람이 온다. */
    public final Map<Integer, Integer> turns = new HashMap<>();

    public Land(UUID id, String dimension, int x, int z, long seed, Scale scale) {
        this.id = id;
        this.dimension = dimension;
        this.x = x;
        this.z = z;
        this.seed = seed;
        this.scale = scale;
        Random random = new Random(seed);
        good = Good.values()[random.nextInt(Good.values().length)];
        lack = Good.values()[(good.ordinal() + 1 + random.nextInt(Good.values().length - 1)) % Good.values().length];
        name = Names.place(seed);
    }

    /** 길드와 마구간까지 든 모든 건물의 자리. */
    public List<Plot> built() {
        List<Plot> all = new ArrayList<>(plots);
        if (guild != null) {
            all.add(guild);
        }
        if (stable != null) {
            all.add(stable);
        }
        if (exchange != null) {
            all.add(exchange);
        }
        if (wharf != null) {
            all.add(wharf);
        }
        return all;
    }

    public String key() {
        return "land:" + id;
    }

    /** 처음 세상에 알려질 때의 모습. */
    public void settle(long today) {
        Random random = new Random(seed ^ 0x5EED);
        people = scale.people * (0.35 + 0.4 * random.nextDouble());
        growth = 15 + 15 * scale.ordinal() + 20 * random.nextDouble();
        army = people * scale.levy;
        wealth = people * (1 + random.nextDouble());
        day = Math.floorDiv(today, STEP) * STEP;
        taxed = today;
    }

    /** 거리. */
    public double distance(double x, double z) {
        return Math.hypot(this.x - x, this.z - z);
    }

    public Relation relation(UUID player) {
        return relations.computeIfAbsent(player, k -> new Relation(new Random(seed ^ player.getLeastSignificantBits()).nextInt(26) - 8 - 3 * Math.max(0, scale.ordinal() - 2)));
    }

    /** 그 열흘에 벌어진 일. */
    private Random step(long day) {
        return new Random(seed * 0x9E3779B97F4A7C15L + day * 7919);
    }

    private Tale.Kind kind(long day) {
        double roll = step(day).nextDouble();
        if (roll >= 1 - NEW_RULER) {
            return Tale.Kind.NEW_RULER;
        }
        for (int i = 0; i < ODDS.length; i++) {
            if (roll < ODDS[i]) {
                return KINDS[i];
            }
        }
        return Tale.Kind.QUIET;
    }

    /** 사람과 발전이 차서 다음 규모로 자랄 수 있는지. 시작 왕국과 제국은 자라지 않는다. */
    public boolean ripe() {
        return !start && scale != Scale.EMPIRE && people >= 0.9 * scale.people && growth >= 60;
    }

    /** 플레이어가 도우면 마을이 앞당겨 자란다. */
    public void help() {
        people = Math.min(scale.people, people * 1.05 + 0.5);
        growth = Math.min(100, growth + 3);
    }

    /** 이 마을과 관계가 있는 플레이어들. */
    public Set<UUID> related() {
        return relations.keySet();
    }

    /** today까지 자란다. 그사이 바뀐 통치자의 수를 돌려준다. */
    public int grow(long today) {
        long end = Math.floorDiv(today, STEP) * STEP;
        if (ruined || end <= day) {
            day = Math.max(day, end);
            return 0;
        }
        int rulers = 0;
        for (long at = Math.max(day, end - (long) MAX_STEPS * STEP); at < end; at += STEP) {
            double vigor = 0.6 + 0.8 * step(at + 1).nextDouble();
            people += people * 0.05 * vigor * (1 - people / scale.people);
            growth += 2.2 * vigor * (1 - growth / 100);
            wealth += people * 0.06 * vigor;
            army += (people * scale.levy - army) * 0.3;
            switch (kind(at)) {
                case HARVEST -> wealth += people * 0.3;
                case FEAST -> wealth -= wealth * 0.05;
                case HERO -> army *= 1.2;
                case SCHOLAR -> growth += 2;
                case PLAGUE -> people *= 0.82;
                case FIRE -> growth *= 0.93;
                case BANDITS -> {
                    wealth *= 0.8;
                    army *= 0.9;
                }
                case NEW_RULER -> rulers++;
                case QUIET -> {
                }
            }
            people = Math.max(4, Math.min(scale.people, people));
            growth = Math.max(5, Math.min(100, growth));
            // 사람과 발전이 차면 한 걸음에 한 번 다음 규모로 자란다
            if (ripe()) {
                scale = scale.next();
            }
        }
        day = end;
        reign += rulers;
        return rulers;
    }

    /** from부터 to까지 벌어진 일을 새것부터 limit개까지. */
    public List<Tale> tales(long from, long to, int limit) {
        List<Tale> tales = new ArrayList<>();
        for (long at = Math.floorDiv(to, STEP) * STEP - STEP; at >= from && tales.size() < limit; at -= STEP) {
            Tale.Kind kind = kind(at);
            if (kind != Tale.Kind.QUIET) {
                tales.add(new Tale(kind, at, seed ^ at * 31));
            }
        }
        return tales;
    }

    /** 지금 서 있어야 할 건물의 수. */
    public int buildings() {
        return ruined ? 0 : Math.max(4, (int) Math.round(scale.buildings * (0.35 + 0.65 * growth / 100)));
    }

    /** 건물의 단계. 발전할수록 높고, 자리마다 조금씩 다르다. */
    public int level(int plot) {
        double spread = new Random(seed + plot * 977L).nextDouble() * 1.2 - 0.6;
        return (int) Math.max(1, Math.min(5, Math.round(growth / 22 + spread)));
    }

    /** 사람 자리의 고유 번호. 통치자는 대가 바뀌면 다른 사람이 된다. */
    public UUID slot(int index) {
        return new UUID(seed ^ 0xC01D_5A17L * (index + 1), index + 1000L * (index == 0 ? reign : turns.getOrDefault(index, 0)));
    }

    /** 그 자리의 사람이 죽거나 떠났다. 다음에는 다른 사람이 온다. */
    public void vacate(int index) {
        met.remove(slot(index));
        if (index == 0) {
            reign++;
        } else {
            turns.merge(index, 1, Integer::sum);
        }
    }

    public boolean female(int index) {
        return (slot(index).hashCode() & 1) == 1;
    }

    /** 그 자리에 있는 사람의 이름. 통치자만 다스리는 집안의 성을 쓴다. */
    public String nameOf(int index) {
        long id = slot(index).hashCode();
        return Names.person(id, female(index), index == 0 ? family() : Names.family(id));
    }

    public String family() {
        return Names.family(seed);
    }

    /** 하루에 거둘 수 있는 금괴. */
    public double tax() {
        return people / 40 * (vassal ? 0.25 : tributary ? 0.5 : 1) * (0.5 + growth / 100);
    }

}
