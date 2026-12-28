package com.neighborsbear.colonydynasty.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
            assertTrue(once.people <= Scale.CITY.people && once.growth <= 100);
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
            assertTrue(land.buildings() >= 2 && land.buildings() <= Scale.TOWN.buildings);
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
}
