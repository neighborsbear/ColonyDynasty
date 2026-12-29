package com.neighborsbear.colonydynasty.core;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DynastyStateTest {
    private static final double[] NONE = new double[Aptitude.COUNT];
    private static final double[] FULL = {1, 1, 1, 1};
    private final DynastyState state = new DynastyState();
    private final Random random = new Random(42);

    private static Genome genome(int base) {
        return new Genome(new int[]{base, base, base, base}, new int[4]);
    }

    private Person wild(String name, int base) {
        Person person = state.addWild(UUID.randomUUID(), name, false, false, genome(base));
        person.colony = "c";
        return person;
    }

    private Person child(String name, int base, Person a, Person b) {
        Person person = state.addChild(UUID.randomUUID(), name, false, genome(base), a, b);
        person.colony = "c";
        return person;
    }

    @Test
    void kinshipMatchesKnownCoefficients() {
        Person a = wild("a", 40), b = wild("b", 40), x = wild("x", 40), y = wild("y", 40);
        Person s1 = child("s1", 40, a, b), s2 = child("s2", 40, a, b), half = child("half", 40, a, x);
        Person c1 = child("c1", 40, s1, x), c2 = child("c2", 40, s2, y);
        assertEquals(0, state.kinship(a, b), 1e-9);
        assertEquals(0.25, state.kinship(s1, s2), 1e-9);
        assertEquals(0.25, state.kinship(a, s1), 1e-9);
        assertEquals(0.125, state.kinship(s1, half), 1e-9);
        assertEquals(0.0625, state.kinship(c1, c2), 1e-9);
    }

    private double averageAfter(int generations, double[] training, boolean select) {
        double sum = 0;
        for (int run = 0; run < 200; run++) {
            Genome a = genome(40), b = genome(40);
            for (int g = 0; g < generations; g++) {
                Genome best = null, second = null;
                for (int i = 0; i < (select ? 4 : 2); i++) {
                    Genome kid = Heredity.child(a, b, training, training, 0, Rules.DEFAULT, random);
                    if (best == null || kid.total() > best.total()) {
                        second = best;
                        best = kid;
                    } else if (second == null || kid.total() > second.total()) {
                        second = kid;
                    }
                }
                a = best;
                b = second;
            }
            sum += a.total() / 4.0;
        }
        return sum / 200;
    }

    @Test
    void trainedDynastiesGrowStronger() {
        double idle = averageAfter(5, NONE, false);
        double trained = averageAfter(5, FULL, false);
        double selected = averageAfter(5, FULL, true);
        assertTrue(trained > idle + 25, trained + " vs " + idle);
        assertTrue(selected > trained, selected + " vs " + trained);
    }

    @Test
    void inbreedingWeakens() {
        double normal = 0, inbred = 0;
        for (int i = 0; i < 500; i++) {
            normal += Heredity.child(genome(60), genome(60), NONE, NONE, 0, Rules.DEFAULT, random).total();
            inbred += Heredity.child(genome(60), genome(60), NONE, NONE, 0.25, Rules.DEFAULT, random).total();
        }
        assertTrue(inbred < normal * 0.7);
    }

    @Test
    void defectsGrowWithCloseKinAndGenerations() {
        // 3대까지는 대마다 0.1%씩, 그 뒤에는 세 대마다 50배씩(6대에 15%)
        assertEquals(0.001, Heredity.defectBonus(1, 0.25), 1e-9);
        assertEquals(0.003, Heredity.defectBonus(3, 0.25), 1e-9);
        assertEquals(0.15, Heredity.defectBonus(6, 0.25), 1e-9);
        assertTrue(Heredity.defectBonus(4, 0.25) > 0.003 && Heredity.defectBonus(5, 0.25) > 2 * Heredity.defectBonus(4, 0.25));
        assertEquals(0, Heredity.defectBonus(0, 0.25), 1e-9);
        // 가까울수록 더 크다: 사촌은 형제자매의 1/4
        assertEquals(0.00025, Heredity.defectBonus(1, 0.0625), 1e-9);
        assertTrue(Heredity.defectBonus(2, 0.25) > Heredity.defectBonus(2, 0.0625));
        assertTrue(Heredity.defectBonus(6, 0.25) < Heredity.defectBonus(7, 0.25));
        assertEquals(0.0375, Heredity.defectBonus(6, 0.0625), 1e-9);
    }

    @Test
    void eldestLawPrefersTheLineOfTheEldest() {
        Person ruler = wild("ruler", 40), wife = wild("wife", 40);
        Person first = child("first", 40, ruler, wife), second = child("second", 90, ruler, wife);
        House house = state.found(UUID.randomUUID(), "c", ruler, "H");
        assertEquals(first, state.heir(house));
        Person grandchild = child("grandchild", 40, first, wild("w", 40));
        state.die(first, Rules.DEFAULT);
        assertEquals(grandchild, state.heir(house));
        house.law = Law.YOUNGEST;
        assertEquals(second, state.heir(house));
        house.law = Law.MERIT;
        assertEquals(second, state.heir(house));
        house.chosenHeir = grandchild.id;
        assertEquals(grandchild, state.heir(house));
    }

    @Test
    void brotherInheritsWhenRulerIsChildless() {
        Person founder = wild("founder", 40), wife = wild("wife", 40);
        Person older = child("older", 40, founder, wife), younger = child("younger", 40, founder, wife);
        House house = state.found(UUID.randomUUID(), "c", founder, "H");
        assertEquals(older, state.die(founder, Rules.DEFAULT).newRuler());
        assertEquals(younger, state.die(older, Rules.DEFAULT).newRuler());
        assertEquals(40, house.prestige);
        assertEquals(3, house.reigns);
    }

    @Test
    void crisisAndRestoration() {
        Person ruler = wild("ruler", 40), wife = wild("wife", 40);
        ruler.charm = 1;
        House house = state.found(UUID.randomUUID(), "c", ruler, "H");
        Person exile = child("exile", 40, ruler, wife);
        exile.colony = null;
        state.addPrestige(house, 100);
        DynastyState.Succession result = state.die(ruler, Rules.DEFAULT);
        assertNull(result.newRuler());
        assertEquals(30, result.prestigeLost());
        assertEquals(70, house.prestige);
        assertNull(state.fillThrone(house));
        exile.colony = "c";
        assertEquals(exile, state.fillThrone(house));
    }

    @Test
    void charismaSoftensLosses() {
        Person charming = wild("charming", 40);
        charming.charm = 100;
        charming.own = EnumSet.noneOf(Trait.class);
        assertEquals(30, DynastyState.soften(100, charming, true));
        Person plain = wild("plain", 40);
        plain.charm = 1;
        plain.influence = 0;
        assertEquals(100, DynastyState.soften(100, plain, true));
    }

    @Test
    void playerBecomesFounder() {
        Person player = state.addWild(UUID.randomUUID(), "player", false, true, genome(60));
        Person spouse = wild("spouse", 40);
        Person first = child("first", 40, player, spouse), second = child("second", 40, player, spouse);
        House house = state.found(UUID.randomUUID(), "c", first, "H");
        assertEquals(player.id, house.founder);
        assertEquals(house.id, second.house);
        assertEquals(2, second.houseGeneration);
        assertNull(spouse.house);
        assertEquals(second, state.heir(house));
    }

    @Test
    void memberOfAnotherHouseBranchesOff() {
        Person ruler = wild("ruler", 40), wife = wild("wife", 40);
        House old = state.found(UUID.randomUUID(), "c", ruler, "Old");
        Person settler = child("settler", 40, ruler, wife);
        Person son = child("son", 40, settler, wild("w", 40)), left = child("left", 40, settler, wild("w2", 40));
        settler.colony = "d";
        son.colony = "d";
        House branch = state.found(UUID.randomUUID(), "d", settler, "Branch");
        assertEquals(branch.id, settler.house);
        assertEquals(1, settler.houseGeneration);
        assertEquals(son, state.heir(branch));
        assertEquals(old.id, left.house);
        assertEquals(left, state.heir(old));
    }

    @Test
    void refoundingReplacesTheOldHouse() {
        Person ruler = wild("ruler", 40), other = wild("other", 40);
        House old = state.found(UUID.randomUUID(), "c", ruler, "Old");
        House fresh = state.found(UUID.randomUUID(), "c", other, "New");
        assertNull(state.house(old.id));
        assertNull(ruler.house);
        assertEquals(fresh, state.houseOf("c"));
    }

    @Test
    void strongerPeopleLearnFasterAndRankHelps() {
        Person weak = wild("weak", 20), strong = wild("strong", 100);
        House house = state.found(UUID.randomUUID(), "c", strong, "H");
        assertTrue(state.learning(weak, Aptitude.MIGHT, null, 0, Rules.DEFAULT) < 1);
        double before = state.learning(strong, Aptitude.MIGHT, house, 0, Rules.DEFAULT);
        assertEquals(12, state.birthLevels(strong, Aptitude.MIGHT, house, Rules.DEFAULT));
        assertEquals(Rank.COUNTY, state.addPrestige(house, 150));
        assertNull(state.addPrestige(house, 1));
        assertTrue(state.learning(strong, Aptitude.MIGHT, house, 0, Rules.DEFAULT) > before);
        assertTrue(state.learning(strong, Aptitude.MIGHT, house, 0.1, Rules.DEFAULT) > state.learning(strong, Aptitude.MIGHT, house, 0, Rules.DEFAULT));
        assertEquals(13, state.birthLevels(strong, Aptitude.MIGHT, house, Rules.DEFAULT));
    }

    private Person player(String name) {
        Person person = state.addWild(UUID.randomUUID(), name, false, true, genome(60));
        person.colony = "c";
        return person;
    }

    @Test
    void immortalFounderIsRegentUntilAnAdultHeir() {
        Person founder = player("founder");
        House house = state.foundAsPlayer(UUID.randomUUID(), "c", founder, "H", false);
        state.addPrestige(house, 100);
        assertEquals(founder, state.regent(house));
        Person kid = child("kid", 40, founder, wild("wife", 40));
        kid.adult = false;
        assertNull(state.fillThrone(house));
        kid.adult = true;
        assertEquals(kid, state.fillThrone(house));
        assertNull(state.regent(house));
        // 자손이 모두 죽어도 시조가 섭정하므로 위신을 잃지 않는다
        assertEquals(0, state.die(kid, Rules.DEFAULT).prestigeLost());
        assertEquals(100, house.prestige);
        assertEquals(founder, state.regent(house));
    }

    @Test
    void mortalPlayerLivesOnAsTheHeir() {
        Person founder = player("founder");
        House house = state.foundAsPlayer(UUID.randomUUID(), "c", founder, "H", true);
        assertEquals(founder.id, house.ruler);
        Person kid = child("kid", 40, founder, wild("wife", 40));
        Person next = state.nextLife(founder, true);
        assertEquals(kid, next);
        state.passOn(founder, next, true, null, null, null, Rules.DEFAULT);
        assertTrue(kid.player && !founder.player && !founder.alive);
        assertEquals(kid.id, house.ruler);
        assertEquals(2, house.reigns);
        // 후계자가 없으면 먼 친척으로 이어진다
        assertNull(state.nextLife(kid, true));
        UUID relative = UUID.randomUUID();
        state.passOn(kid, null, true, relative, "relative", genome(40), Rules.DEFAULT);
        assertEquals(relative, house.ruler);
        assertEquals(3, state.person(relative).houseGeneration);
        assertTrue(state.person(relative).player);
    }

    @Test
    void peopleGrowOldAndDie() {
        for (int i = 0; i < 500; i++) {
            long life = Life.lifespan(wild("p" + i, 1 + i % 100), 400, 0.2);
            assertTrue(life >= 320 * Life.DAY && life <= 480 * Life.DAY, "life " + life);
        }
        Person person = wild("old", 50);
        long life = Life.lifespan(person, 400, 0.2);
        person.age = life * 7 / 10;
        assertTrue(Life.grow(person, 400, 0.2, life / 5));
        assertTrue(!Life.grow(person, 400, 0.2, 1) && !Life.over(person, 400, 0.2));
        Life.grow(person, 400, 0.2, life);
        assertTrue(Life.over(person, 400, 0.2) && !Life.over(person, 0, 0.2));
    }

    @Test
    void personalityDecidesWhatWorks() {
        int liked = 0, disliked = 0;
        for (int i = 0; i < 300; i++) {
            liked += new Bond(0).talk(Deed.JOKE, Personality.JOVIAL, 5, random);
            disliked += new Bond(0).talk(Deed.JOKE, Personality.STERN, 5, random);
        }
        assertTrue(liked > 300 * 3 && disliked < 0, liked + " vs " + disliked);
        // 사진: 낯선 사람은 놀라고, 허락한 날에는 괜찮고, 자주 찍으면 지친다
        java.util.UUID sitter = new java.util.UUID(1, 2);
        Bond stranger = new Bond(0);
        stranger.photoTurn = Long.MAX_VALUE;
        assertEquals(Bond.Snap.SURPRISED, stranger.snap(sitter, 5, 3, 3));
        stranger.photoLeave = 5;
        assertEquals(Bond.Snap.ALLOWED, stranger.snap(sitter, 5, 3, 3));
        stranger.opinion = -50;
        assertEquals(Bond.Snap.ANGRY, stranger.snap(sitter, 6, 3, 3));
        assertEquals(Bond.Snap.TIRED, stranger.snap(sitter, 7, 3, 3));
        assertEquals(Bond.Snap.ANGRY, stranger.snap(sitter, 8, 3, 3));
        // 찍어 달라고 한 사람은 한 번 찍어 주면 만족한다
        Bond friend = new Bond(10);
        long asked = java.util.stream.LongStream.range(0, 200).filter(day -> friend.wishesPhoto(sitter, day)).findFirst().orElseThrow();
        assertEquals(Bond.Snap.WISHED, friend.snap(sitter, asked, 3, 3));
        assertEquals(16, friend.opinion);
        assertTrue(!friend.wishesPhoto(sitter, asked));
        Bond bond = new Bond(95);
        bond.today(1);
        bond.gift(10, 0, Personality.GREEDY);
        assertEquals(Bond.LIMIT, bond.opinion);
        assertTrue(bond.gifted);
        bond.today(2);
        assertTrue(!bond.gifted);
    }

    @Test
    void kinfolkReachesEveryone() {
        Person founder = wild("founder", 50);
        Person person = founder;
        for (int i = 0; i < 30; i++) {
            person = state.addChild(UUID.randomUUID(), "g" + i, false, person.genome, person, wild("spouse" + i, 50));
        }
        assertEquals(61, state.kinfolk(person, 1000).size());
        assertEquals(founder, state.kinfolk(person, 1000).get(0));
        assertEquals(3, state.kinfolk(person, 3).size());
        // 입양과 혼인으로만 이어진 사람도 나온다
        Person ward = wild("ward", 50);
        Person mate = wild("mate", 50);
        state.adopt(ward, founder, null);
        state.marry(ward, mate);
        assertTrue(state.kinfolk(person, 1000).contains(mate));
        assertTrue(state.kinfolk(mate, 1000).contains(person));
    }

    @Test
    void everyoneLikesOneKindOfGift() {
        for (int i = 0; i < 200; i++) {
            UUID id = UUID.randomUUID();
            assertTrue(Gift.favorite(id) != Gift.disliked(id));
            assertTrue(Gift.taste(id, Gift.favorite(id)) > 0 && Gift.taste(id, Gift.disliked(id)) < 0);
        }
    }

    @Test
    void houselessPlayerLivesOnAsOwnChild() {
        DynastyState state = new DynastyState();
        Person guest = state.addWild(UUID.randomUUID(), "guest", false, true, genome(50));
        Person wife = state.addWild(UUID.randomUUID(), "wife", true, false, genome(50));
        assertNull(state.nextLife(guest, true));
        Person kid = state.addChild(UUID.randomUUID(), "kid", true, genome(50), guest, wife);
        kid.colony = "colony";
        assertEquals(kid, state.nextLife(guest, true));
        state.passOn(guest, kid, true, null, null, null, Rules.DEFAULT);
        assertTrue(kid.player);
        assertEquals("colony", kid.colony);
        assertFalse(guest.alive);
    }

    @Test
    void deadPlayerNeverTakesAnotherPlayersPerson() {
        DynastyState state = new DynastyState();
        Person king = state.addWild(UUID.randomUUID(), "king", false, true, genome(50));
        House house = state.foundAsPlayer(UUID.randomUUID(), "colony", king, "house", true);
        king.colony = "colony";
        Person other = state.addWild(UUID.randomUUID(), "other", false, true, genome(50));
        other.house = house.id;
        other.colony = "colony";
        assertNull(state.nextLife(other, true));
        Person cousin = state.addWild(UUID.randomUUID(), "cousin", false, false, genome(50));
        cousin.house = house.id;
        cousin.colony = "colony";
        assertEquals(cousin, state.nextLife(other, true));
        state.passOn(other, cousin, true, null, null, null, Rules.DEFAULT);
        assertEquals(king.id, house.ruler);
        assertTrue(cousin.player);
    }

    @Test
    void throneMovesBetweenHouses() {
        DynastyState state = new DynastyState();
        UUID kingAccount = UUID.randomUUID();
        Person king = state.addWild(UUID.randomUUID(), "king", false, true, genome(50));
        House lion = state.foundAsPlayer(UUID.randomUUID(), "c", king, "Lion", true);
        lion.prestige = 500;
        king.colony = "c";
        Person lord = state.addWild(UUID.randomUUID(), "lord", false, true, genome(50));
        lord.colony = "c";
        House wolf = state.foundNoble(UUID.randomUUID(), "c", lord, "Wolf", true, UUID.randomUUID());
        wolf.prestige = 20;
        assertEquals(lion, state.houseOf("c"));
        lion.petitions.add(new Petition(UUID.randomUUID(), Petition.Kind.GOLD, null));
        lion.rebellion = new Rebellion(wolf.lord, 10);
        assertEquals(wolf, state.enthrone(lion, lord, true, king, kingAccount));
        assertEquals(wolf, state.houseOf("c"));
        assertTrue(lion.noble && !wolf.noble && lion.petitions.isEmpty() && lion.rebellion == null);
        assertEquals(kingAccount, lion.lord);
        assertEquals(500, wolf.prestige);
        assertEquals(20, lion.prestige);
        assertEquals(king.id, lion.ruler);
        assertEquals(lord.id, wolf.ruler);

        // 가문이 없는 사람은 배우자의 왕가에 들어가 왕이 된다
        Person guest = state.addWild(UUID.randomUUID(), "guest", false, true, genome(50));
        Person princess = state.addChild(UUID.randomUUID(), "princess", true, genome(50), lord, null);
        assertFalse(state.royal(wolf, guest));
        state.marry(guest, princess);
        assertTrue(state.royal(wolf, guest));
        assertEquals(wolf, state.enthrone(wolf, guest, false, lord, UUID.randomUUID()));
        assertEquals(wolf.id, guest.house);
        assertNull(wolf.ruler);
    }

    @Test
    void followerNeverInheritsTheThrone() {
        DynastyState state = new DynastyState();
        Person king = state.addWild(UUID.randomUUID(), "king", false, true, genome(50));
        House house = state.foundAsPlayer(UUID.randomUUID(), "c", king, "Lion", false);
        king.colony = "c";
        Person ruler = state.addChild(UUID.randomUUID(), "ruler", false, genome(50), king, null);
        Person heir = state.addChild(UUID.randomUUID(), "heir", false, genome(50), king, null);
        ruler.colony = heir.colony = "c";
        state.fillThrone(house);
        assertEquals(ruler.id, house.ruler);
        Person guest = state.addChild(UUID.randomUUID(), "guest", false, genome(50), king, null);
        guest.player = true;
        guest.colony = "c";
        assertNull(state.nextLife(guest, false));
        Person third = state.addChild(UUID.randomUUID(), "third", false, genome(50), king, null);
        third.colony = "c";
        assertEquals(third, state.nextLife(guest, false));
        state.passOn(guest, third, false, null, null, null, Rules.DEFAULT);
        assertEquals(ruler.id, house.ruler);
        assertTrue(third.player);
        // 살아서 옮겨 가도 왕좌를 가져가지 않는다
        state.handOver(third, heir, true, false);
        assertEquals(ruler.id, house.ruler);
    }

    @Test
    void citizensDecideTheRebellion() {
        var sides = Rebellion.Sides.count(java.util.List.of(new int[]{50, 0}, new int[]{30, 40}, new int[]{19, 0}, new int[]{0, 0}, new int[]{25, 10}));
        assertEquals(new Rebellion.Sides(2, 1, 2), sides);
        assertFalse(sides.overthrows(false));
        assertTrue(sides.overthrows(true));
        assertFalse(new Rebellion.Sides(0, 0, 0).overthrows(true));
        for (RealmDeed deed : RealmDeed.values()) {
            assertEquals(deed, RealmDeed.byKey(deed.key()));
        }
    }

    @Test
    void courtEventsAreComplete() {
        for (CourtEvent event : CourtEvent.values()) {
            assertEquals(event, CourtEvent.byKey(event.key()));
            // 답하지 않았을 때 쓰는 마지막 답은 금이 들거나 사람의 자리를 바꾸면 안 된다
            CourtEvent.Choice last = event.choices.get(event.choices.size() - 1);
            assertTrue(last.gold() == 0 && last.act() == CourtEvent.Act.NONE, event.key());
            for (CourtEvent.Choice choice : event.choices) {
                assertTrue(choice.chance() > 0 && choice.chance() <= 1);
                assertTrue(choice.chance() < 1 || choice.bad() == CourtEvent.Effect.NONE);
                for (int i = event.people; i < 3; i++) {
                    assertTrue(choice.good().opinion(i) == 0 && choice.bad().opinion(i) == 0);
                }
            }
        }
        assertNull(CourtEvent.byKey("nothing"));
    }

    @Test
    void closeKinRaiseRareButStrongLines() {
        Genome founder = new Genome(new int[]{60, 60, 60, 60}, new int[]{2, 2, 2, 2});
        Rules rules = Rules.DEFAULT;
        java.util.Random random = new java.util.Random(7);
        int pure = 0;
        int flawed = 0;
        for (int i = 0; i < 4000; i++) {
            Genome line = founder;
            for (int g = 0; g < 3; g++) {
                line = Heredity.child(line, line, new double[4], new double[4], 0.0625, rules, random);
            }
            pure += line.pure() ? 1 : 0;
            flawed += line.lineage() == 0 ? 1 : 0;
            assertEquals(line.lineage(), Genome.unpack(line.pack()).lineage());
        }
        // 사촌끼리 3대는 결함이 드물다(대마다 0.1%의 1/4씩). 그래서 대부분 순수한 혈통이 된다
        assertTrue(pure > 3800 && flawed > 0 && flawed < 200, pure + " pure, " + flawed + " flawed");
    }

    @Test
    void kinAreReluctant() {
        assertEquals(0, Kin.aversion(0, 1));
        assertEquals(15, Kin.aversion(0.0625, 1));
        assertEquals(40, Kin.aversion(0.25, 1));
        assertEquals(0, Kin.disgrace(0.25, 0));
        assertTrue(Kin.refusal(0.25, 1) > Kin.refusal(0.0625, 1));
    }

    @Test
    void adoptedChildrenKeepTheirBlood() {
        Person founder = wild("f", 50), wife = wild("w", 50), a = wild("a", 40), b = wild("b", 40);
        House house = state.found(UUID.randomUUID(), "c", founder, "Lion");
        state.marry(founder, wife);
        Person foundling = child("o", 90, a, b), son = child("s", 40, founder, wife);
        foundling.adult = son.adult = true;
        state.adopt(foundling, founder, wife);
        assertEquals(house.id, foundling.house);
        assertEquals(2, foundling.houseGeneration);
        assertEquals(a.id, foundling.parentA);
        assertTrue(state.fostered(house, foundling));
        assertFalse(state.fostered(house, son));
        assertEquals(java.util.List.of(foundling), state.wardsOf(founder.id));

        // 핏줄이 먼저이고, 설정에 따라 똑같이 잇거나 아예 잇지 못한다
        assertEquals(son, state.heir(house));
        state.adoption = Adoption.EQUAL;
        assertEquals(foundling, state.heir(house));
        state.adoption = Adoption.LAST;
        house.chosenHeir = foundling.id;
        assertEquals(foundling, state.heir(house));
        state.adoption = Adoption.NEVER;
        assertEquals(son, state.heir(house));
        house.chosenHeir = null;
        son.alive = false;
        assertNull(state.heir(house));
        state.adoption = Adoption.LAST;
        assertEquals(foundling, state.heir(house));

        // 키운 사이의 혼인은 없고, 함께 자란 남매는 거부감이 있지만 핏줄은 남이다
        assertTrue(state.direct(founder, foundling));
        assertFalse(state.direct(son, foundling));
        assertEquals(0, state.kinship(son, foundling), 1e-9);
        assertEquals(Kin.NEAR, state.closeness(son, foundling), 1e-9);
    }

    @Test
    void grandparentsMayAdoptTheirGrandchild() {
        Person founder = wild("f", 50), wife = wild("w", 50), bride = wild("b", 50);
        House house = state.found(UUID.randomUUID(), "c", founder, "Lion");
        Person son = child("s", 50, founder, wife), kid = child("k", 50, son, bride);
        kid.adult = false;
        assertFalse(state.orphan(kid));
        son.alive = bride.alive = false;
        assertTrue(state.orphan(kid));
        state.adopt(kid, founder, null);
        assertFalse(state.orphan(kid));
        assertFalse(state.fostered(house, kid));
        assertEquals(3, kid.houseGeneration);
        assertEquals(java.util.List.of(son.id, bride.id), kid.parents().toList());
        // 손주가 아이의 양부모가 되어 고리가 생겨도 끝난다
        state.adopt(son, kid, null);
        assertTrue(state.direct(founder, kid));
        kid.adult = true;
        assertEquals(kid, state.heir(house));
    }
}
