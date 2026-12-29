package com.neighborsbear.colonydynasty.core;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.EnumMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldRulesTest {
    private static Land land(long seed, Scale scale) {
        Land land = new Land(new UUID(seed, 1), "minecraft:overworld", 100, 200, seed, scale);
        land.settle(5);
        return land;
    }

    @Test
    void nearbyNeighborsAreSmall() {
        Random random = new Random(1);
        for (int i = 0; i < 5000; i++) {
            assertTrue(Scale.roll(1400, 1500, random).ordinal() <= Scale.TOWN.ordinal());
            assertTrue(Scale.roll(3500, 1500, random) != Scale.EMPIRE);
        }
        assertTrue(java.util.stream.IntStream.range(0, 500).anyMatch(i -> Scale.roll(9000, 1500, random) == Scale.EMPIRE));
    }

    @Test
    void growthDoesNotDependOnWhenItIsCounted() {
        for (long seed = 1; seed < 60; seed++) {
            Land once = land(seed, Scale.CITY);
            Land often = land(seed, Scale.CITY);
            once.grow(905);
            for (long day = 5; day <= 905; day += 7) {
                often.grow(day);
            }
            often.grow(905);
            assertEquals(once.people, often.people, 1e-9);
            assertEquals(once.army, often.army, 1e-9);
            assertEquals(once.reign, often.reign);
            assertTrue(once.people <= once.scale.people && once.growth <= 100);
            assertEquals(once.tales(0, 900, 5), often.tales(0, 900, 5));
        }
    }

    @Test
    void neighborsGrowOverTime() {
        double before = 0;
        double after = 0;
        int rulers = 0;
        for (long seed = 1; seed <= 300; seed++) {
            Land land = land(seed, Scale.TOWN);
            before += land.growth;
            rulers += land.grow(1000);
            after += land.growth;
            assertTrue(land.buildings() >= 2 && land.buildings() <= land.scale.buildings);
        }
        assertTrue(after > before * 1.4, before + " -> " + after);
        assertTrue(rulers > 600 && rulers < 1800, "rulers " + rulers);
    }

    @Test
    void lackIsNeverTheOwnGood() {
        for (long seed = 0; seed < 500; seed++) {
            Land land = land(seed, Scale.HAMLET);
            assertFalse(land.good == land.lack);
        }
        assertFalse(land(3, Scale.TOWN).slot(0).equals(land(3, Scale.TOWN).slot(1)));
    }

    @Test
    void strongerSideUsuallyWinsTheWar() {
        Random random = new Random(2);
        int won = 0;
        int battles = 0;
        for (int i = 0; i < 2000; i++) {
            War war = new War(War.Cause.INSULT, false);
            while (!war.won() && !war.lost()) {
                war.fight(30, 20, random);
            }
            won += war.won() ? 1 : 0;
            battles += war.battles;
        }
        assertTrue(won > 1300 && won < 1990, "won " + won);
        assertTrue(battles / 2000.0 > 3 && battles / 2000.0 < 14, "battles " + battles / 2000.0);
    }

    @Test
    void workOpensPlacesOneByOne() {
        Residence home = new Residence(UUID.randomUUID(), 0);
        List<Residence.Place> opened = new ArrayList<>();
        for (int day = 0; day < 40; day++) {
            Residence.Place place = home.finish(day);
            if (place != null) {
                opened.add(place);
            }
        }
        assertEquals(List.of(Residence.Place.RESIDENT, Residence.Place.OFFICER, Residence.Place.NOBLE), opened);
        assertTrue(Residence.plot(100, 100, Residence.Place.NOBLE, 0) <= 0.85);
        assertTrue(Residence.plot(10, -100, Residence.Place.WORKER, 4) >= 0.05);
    }

    @Test
    void elixirIsVeryRare() {
        int found = 0;
        int lost = 0;
        for (long seed = 0; seed < 20000; seed++) {
            List<Voyage.Find> finds = new Voyage(UUID.randomUUID(), null, "", Voyage.Kind.TREK, 3, List.of(), 0, 0, seed * 7919).finds(50);
            found += finds.contains(Voyage.Find.ELIXIR) ? 1 : 0;
            lost += finds.contains(Voyage.Find.LOST) ? 1 : 0;
        }
        assertTrue(found > 300 && found < 800, "elixirs " + found);
        assertTrue(lost < 1500, "lost " + lost);
    }

    @Test
    void longRoutesEarnMore() {
        assertTrue(Route.profit(6000, 4, 2, 0.2) > 3 * Route.profit(1500, 1, 0, 0.2));
        assertEquals(2, Route.days(500));
    }

    @Test
    void caravansGoOutAndComeBack() {
        // 가까운 길은 걸어가서 기다린다
        assertEquals(30, Route.out(300, 48000, 600, 0.1), 1e-9);
        assertEquals(600, Route.out(24000, 48000, 600, 0.1), 1e-9);
        assertEquals(30, Route.out(47700, 48000, 600, 0.1), 1e-9);
        // 먼 길은 때맞춰 돌아오도록 서두른다
        assertEquals(12000, Route.out(24000, 48000, 12000, 0.1), 1e-9);
        assertEquals(0, Route.out(-5, 48000, 600, 0.1), 1e-9);
        List<double[]> points = List.of(new double[]{0, 0}, new double[]{100, 0}, new double[]{100, 50});
        assertArrayEquals(new double[]{40, 0}, Route.along(points, 40), 1e-9);
        assertArrayEquals(new double[]{100, 20}, Route.along(points, 120), 1e-9);
        assertArrayEquals(new double[]{100, 50}, Route.along(points, 900), 1e-9);
    }

    @Test
    void rivalsSeeOppositeScores() {
        UUID a = new UUID(0, 1);
        UUID b = new UUID(0, 2);
        Rivalry rivalry = new Rivalry(a, b, Rivalry.Stake.GOLD);
        rivalry.tilt(b, 30);
        assertEquals(-30, rivalry.score(a));
        assertEquals(30, rivalry.score(b));
        assertNull(rivalry.winner());
        rivalry.tilt(b, 90);
        assertEquals(b, rivalry.winner());
        assertTrue(Residence.murder(90, 40, 0) > Residence.murder(40, 90, 0));
        assertTrue(Residence.murder(60, 60, 0.4) < Residence.murder(60, 60, 0));
    }

    @Test
    void factionsNeedUnhappyCitizens() {
        Random random = new Random(4);
        List<Person> adults = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            adults.add(new Person(new UUID(random.nextLong(), random.nextLong()), i, "P" + i, i % 2 == 0, false, Heredity.wild(random, 45), 0, null, null));
        }
        List<Integer> angry = adults.stream().map(p -> -60).toList();
        List<Integer> happy = adults.stream().map(p -> 70).toList();
        Faction faction = Faction.find(adults, angry, new HashSet<>(), 0);
        assertNotNull(faction);
        assertTrue(faction.share() >= Faction.DEMAND, "share " + faction.share());
        Faction calm = Faction.find(adults, happy, new HashSet<>(), 0.5);
        assertTrue(calm == null || calm.share() < Faction.DEMAND);
    }

    /** 바라는 것은 마을과 차례만으로 정해지고, 세 가지가 고루 나온다. */
    @Test
    void wantsAreVariedAndRepeatable() {
        Map<Want.Kind, Integer> kinds = new EnumMap<>(Want.Kind.class);
        for (long turn = 0; turn < 300; turn++) {
            Want want = Want.of(77, 1, turn);
            assertEquals(want, Want.of(77, 1, turn));
            assertTrue(want.count() > 0 && want.asker() > 0 && !want.name().contains("/"));
            kinds.merge(want.kind(), 1, Integer::sum);
        }
        for (Want.Kind kind : Want.Kind.values()) {
            assertTrue(kinds.getOrDefault(kind, 0) > 60, kinds.toString());
        }

        for (long seed = -5; seed < 5; seed++) {
            long town = seed;
            assertEquals(3, java.util.stream.IntStream.range(0, 3).map(line -> Want.of(town, line, 9).asker()).distinct().count());
        }

        Relation.Favor favor = new Relation(0).favor(0);
        assertEquals(2, favor.wanting(11));
        favor.turn = 2;
        assertEquals(2, favor.wanting(500));
        favor.close(500);
        assertEquals(-1, favor.wanting(504));
        assertEquals(101, favor.wanting(505));
        // 다음 줄은 이틀 어긋나 바뀐다
        Relation.Favor other = new Relation(0).favor(1);
        other.close(502);
        assertEquals(-1, other.wanting(502));
        assertEquals(101, other.wanting(503));
    }

    /** 먼 곳의 귀한 물건일수록 비싸고, 아주 먼 곳에서 멈춘다. */
    @Test
    void farGoodsCostMore() {
        for (int value : new int[]{1, 2, 5, 10}) {
            assertTrue(Haul.price(value, true, 0, 1) > value && Haul.price(value, false, 0, 1) > value);
            assertTrue(Haul.price(value, true, 5000, 1) > Haul.price(value, true, 1000, 1));
            assertTrue(Haul.price(value, true, 5000, 1) > Haul.price(value, false, 5000, 1));
            assertEquals(Haul.price(value, true, Haul.FARTHEST, 1), Haul.price(value, true, 90000, 1));
            assertEquals(Haul.price(value, true, 0, 1), Haul.price(value, true, 9000, 0));
        }
        assertTrue(Haul.price(5, true, 5000, 1) / 5 > Haul.price(2, true, 5000, 1) / 2);
    }

    /** 사람과 발전이 차면 마을은 다음 규모로 자라고, 그 뒤에도 같은 규모로 남는다. */
    @Test
    void aHamletGrowsIntoATown() {
        Land land = land(7, Scale.HAMLET);
        land.people = Scale.HAMLET.people;
        land.growth = 70;
        land.grow(200);
        assertEquals(Scale.TOWN, land.scale);
    }

    /** 시작 왕국은 사람과 발전이 차도 자라지 않는다. */
    @Test
    void theStartingKingdomDoesNotGrow() {
        Land land = land(8, Scale.HAMLET);
        land.start = true;
        land.people = Scale.HAMLET.people;
        land.growth = 70;
        land.grow(200);
        assertEquals(Scale.HAMLET, land.scale);
    }
}
