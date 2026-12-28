package com.neighborsbear.colonydynasty.gametest;

import com.minecolonies.api.colony.ICitizenData;
import com.mojang.authlib.GameProfile;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.Errand;
import com.neighborsbear.colonydynasty.core.Faction;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Office;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.Residence;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.core.Voyage;
import com.neighborsbear.colonydynasty.core.War;
import com.neighborsbear.colonydynasty.gametest.DynastyGameTests.Scene;
import com.neighborsbear.colonydynasty.platform.ModItems;
import com.neighborsbear.colonydynasty.world.Ceremonies;
import com.neighborsbear.colonydynasty.world.CourtService;
import com.neighborsbear.colonydynasty.world.Lands;
import com.neighborsbear.colonydynasty.world.Nations;
import com.neighborsbear.colonydynasty.world.Offices;
import com.neighborsbear.colonydynasty.world.PlayerService;
import com.neighborsbear.colonydynasty.world.SocialService;
import com.neighborsbear.colonydynasty.world.Trade;
import com.neighborsbear.colonydynasty.world.Views;
import com.neighborsbear.colonydynasty.world.Wars;
import com.neighborsbear.colonydynasty.world.WorldData;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** 이웃 나라, 전쟁, 국가, 주민 생활, 조정, 원정의 자동 테스트. 버튼을 누르는 것과 같은 요청을 보낸다. */
@GameTestHolder(ColonyDynasty.MOD_ID)
@PrefixGameTestTemplate(false)
public class WorldGameTests {
    private static final String EMPTY = DynastyGameTests.EMPTY;

    /** 왕국 화면의 버튼을 누른다. */
    private static void press(Scene s, String tab, String id, String act, String text) {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "board");
        tag.putString("tab", tab);
        tag.putString("id", id);
        tag.putString("act", act);
        tag.putString("text", text);
        Views.receive(s.player(), tag);
    }

    private static Land land(Scene s, int dx, Scale scale) {
        Land land = Lands.register(s.level(), s.center().getX() + dx, s.center().getZ(), scale);
        land.known = true;
        return land;
    }

    private static int count(Scene s, Item item) {
        return s.player().getInventory().items.stream().filter(i -> i.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static WorldData world(Scene s) {
        return WorldData.get(s.level().getServer());
    }

    /** 끝나면 다음 테스트에 남지 않게 지운다. */
    private static void done(Scene s) {
        WorldData data = world(s);
        data.lands.clear();
        data.nations.clear();
        data.homes.clear();
        data.voyages.clear();
        data.routes.clear();
        data.omens.clear();
        Nations.clear();
        s.done();
    }

    @GameTest(template = EMPTY, batch = "worldDiplomacy")
    public static void neighborsAndNation(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        ICitizenData prince = DynastyGameTests.gifted(s, "Leo Lion", false, 70, 1);
        s.person(prince).house = s.house().id;
        UUID me = s.player().getUUID();
        s.player().getInventory().add(new ItemStack(Items.GOLD_INGOT, 64));
        Land friend = land(s, 900, Scale.TOWN);
        Relation relation = friend.relation(me);
        relation.opinion = 0;
        String id = friend.id.toString();

        // 사절은 금을 쓰고 호감도를 올리며, 바로 다시 보낼 수 없다
        press(s, "world", id, "envoy", "");
        int opinion = relation.opinion;
        s.check(opinion >= 7 && count(s, Items.GOLD_INGOT) == 59, "The envoy failed: " + opinion);
        press(s, "world", id, "envoy", "");
        s.check(relation.opinion == opinion, "The envoy was sent twice");
        press(s, "world", id, "ally", "");
        s.check(!relation.allied, "Allied without trust");

        relation.opinion = 60;
        press(s, "world", id, "ally", "");
        press(s, "world", id, "route_new", "");
        press(s, "world", id, "royal_marriage", "");
        Person spouse = s.data().state.person(s.person(prince).partner);
        s.check(relation.allied && relation.kin && world(s).routes.size() == 1, "Ally, route or marriage failed");
        s.check(spouse != null && Citizens.find(s.colony(), spouse.id) != null && spouse.parentA.equals(friend.slot(0)), "The spouse did not arrive");
        press(s, "world", id, "war", "");
        s.check(relation.war == null, "War against an ally");

        // 저장하고 불러와도 그대로다
        WorldData copy = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess());
        Land saved = copy.lands.get(friend.id);
        s.check(saved.name.equals(friend.name) && saved.people == friend.people && saved.relation(me).allied && saved.relation(me).kin
                && copy.routes.get(0).stops.equals(List.of(friend.id)) && copy.stories.size() == world(s).stories.size(), "The world was not saved");

        // 전쟁: 이길 때까지 싸우고 네 가지로 처리한다
        for (String choice : List.of("annex", "tribute", "spare", "raze")) {
            Land enemy = land(s, 1200 + world(s).lands.size() * 400, Scale.HAMLET);
            enemy.army = 1;
            enemy.wealth = 200;
            press(s, "world", enemy.id.toString(), "war", "");
            War war = enemy.relation(me).war;
            s.check(war != null && !war.defending, "No war");
            war.score = 95;
            for (int i = 0; i < 40 && !war.fallen; i++) {
                Wars.battle(s.player(), enemy, war);
                war.score = Math.max(war.score, 60);
            }
            s.check(war.fallen, "The weak neighbor did not fall");
            press(s, "world", enemy.id.toString(), choice, "");
            s.check(enemy.relation(me).war == null, "The war did not end after " + choice);
            boolean right = switch (choice) {
                case "annex" -> me.equals(enemy.owner) && s.data().state.houses().stream().anyMatch(h -> h.noble && h.colony.equals(enemy.key()));
                case "tribute" -> me.equals(enemy.owner) && enemy.tributary;
                case "raze" -> enemy.ruined && world(s).omens.size() == 3;
                default -> enemy.owner == null && !enemy.ruined;
            };
            s.check(right, "Wrong outcome of " + choice);
        }

        // 국가: 정착지 하나와 다스리는 땅 하나로는 모자라다
        press(s, "nation", "nation", "found_nation", "Lionland");
        s.check(world(s).nations.isEmpty(), "Founded a nation too early");
        Land second = land(s, 5000, Scale.HAMLET);
        second.owner = me;
        second.taxed = -10;
        press(s, "nation", "nation", "found_nation", "Lionland");
        s.check(world(s).nations.containsKey(me) && Nations.bonus(s.colony()) == 0.05, "The nation was not founded");
        int gold = count(s, Items.GOLD_INGOT);
        press(s, "world", second.id.toString(), "tax", "");
        s.check(count(s, Items.GOLD_INGOT) > gold && second.taxed >= 0, "No tax was collected");
        done(s);
    }

    @GameTest(template = EMPTY, batch = "worldResident")
    public static void lifeOfAResident(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        UUID me = s.player().getUUID();
        // 정착지의 왕은 남의 마을에 살 수 없다
        Land land = land(s, 10, Scale.TOWN);
        String id = land.id.toString();
        press(s, "world", id, "join", "");
        s.check(world(s).homes.isEmpty(), "A king moved in");
        s.colony().getPermissions().setOwner(FakePlayerFactory.get(s.level(), new GameProfile(UUID.randomUUID(), "Other")));
        press(s, "world", id, "join", "");
        Residence home = world(s).homes.get(me);
        s.check(home != null && land.key().equals(s.data().played(me).colony), "Could not move in");

        press(s, "life", "home", "work", "");
        s.check(home.errand != null, "No work was given");
        home.errand = new Errand(Errand.Kind.GATHER, "minecraft:bread", 4, null, 0);
        press(s, "life", "home", "deliver", "");
        s.check(home.standing == 0, "Paid without bread");
        s.player().getInventory().add(new ItemStack(Items.BREAD, 5));
        press(s, "life", "home", "deliver", "");
        s.check(home.standing == 6 && count(s, Items.BREAD) == 1 && count(s, Items.EMERALD) == 2, "The work was not paid");
        press(s, "life", "home", "work", "");
        s.check(home.errand == null, "Two jobs in one day");
        Residence copy = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess()).homes.get(me);
        s.check(copy.standing == 6 && copy.worked == home.worked, "The residence was not saved");

        // 귀족이 되면 가문이 생긴다
        home.standing = 176;
        home.worked = -1;
        press(s, "life", "home", "work", "");
        home.errand = new Errand(Errand.Kind.PATROL, "", 2, null, 0);
        home.progress = 2;
        press(s, "life", "home", "deliver", "");
        s.check(home.place() == Residence.Place.NOBLE && s.data().played(me).house != null, "No noble house");

        // 믿음을 얻으면 물려받는다
        home.standing = 300;
        press(s, "life", "home", "inherit", "");
        s.check(land.owner == null, "Inherited without trust");
        land.relation(me).opinion = 80;
        press(s, "life", "home", "inherit", "");
        s.check(me.equals(land.owner) && world(s).homes.isEmpty(), "Did not inherit");
        done(s);
    }

    @GameTest(template = EMPTY, batch = "worldCourt")
    public static void officesAndFactions(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        ICitizenData[] folk = new ICitizenData[6];
        for (int i = 0; i < folk.length; i++) {
            folk[i] = DynastyGameTests.gifted(s, "Folk" + i + " Reed", i % 2 == 0, 40 + 10 * i, 0);
        }
        Person best = s.person(folk[5]);
        press(s, "court", "marshal", "seat/" + best.id, "");
        s.check(best.id.equals(s.house().offices.get(Office.MARSHAL)), "No marshal");
        press(s, "court", "steward", "seat/" + best.id, "");
        s.check(s.house().offices.size() == 1 && best.id.equals(s.house().offices.get(Office.STEWARD)), "One person holds two offices");

        Person king = s.data().played(s.player().getUUID());
        for (ICitizenData citizen : folk) {
            SocialService.bond(s.data(), king, s.person(citizen)).opinion = -90;
        }
        Faction faction = Offices.faction(s.data(), s.colony());
        s.check(faction != null && faction.share() >= Faction.DEMAND, "Hated by everyone but no faction");
        s.check(CourtService.open(s.data(), s.colony(), s.house(), CourtEvent.FACTION), "The faction made no demand");
        int choice = choice(CourtEvent.FACTION, "office");
        CourtService.choose(s.player(), s.house().court.id(), choice);
        s.check(s.house().court == null && s.house().offices.containsValue(faction.leader().id), "The leader got no seat");
        for (ICitizenData citizen : folk) {
            SocialService.bond(s.data(), king, s.person(citizen)).opinion = 80;
        }
        s.check(Offices.faction(s.data(), s.colony()) == null, "Loved by everyone but a faction remains");

        // 손님: 돌려보내면 기록이 남지 않고, 받아들이면 시민이 된다
        int people = s.data().state.people().size();
        int citizens = s.colony().getCitizenManager().getCurrentCitizenCount();
        s.check(CourtService.open(s.data(), s.colony(), s.house(), CourtEvent.REFUGEE), "No refugee came");
        CourtService.choose(s.player(), s.house().court.id(), choice(CourtEvent.REFUGEE, "refuse"));
        s.check(s.data().state.people().size() == people, "The refused refugee was not forgotten");
        CourtService.open(s.data(), s.colony(), s.house(), CourtEvent.REFUGEE);
        UUID guest = s.house().court.people().get(0);
        CourtService.choose(s.player(), s.house().court.id(), choice(CourtEvent.REFUGEE, "welcome"));
        s.check(Citizens.find(s.colony(), guest) != null && s.colony().getCitizenManager().getCurrentCitizenCount() == citizens + 1, "The refugee did not settle");
        s.check(!CourtService.open(s.data(), s.colony(), s.house(), CourtEvent.CLAIMANT), "A claimant without a forgotten branch");
        done(s);
    }

    private static int choice(CourtEvent event, String key) {
        for (int i = 0; i < event.choices.size(); i++) {
            if (event.choices.get(i).key().equals(key)) {
                return i;
            }
        }
        throw new IllegalArgumentException(key);
    }

    @GameTest(template = EMPTY, batch = "worldVoyage")
    public static void voyagesAndCoronation(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        s.player().getInventory().add(new ItemStack(Items.GOLD_INGOT, 64));
        ICitizenData sailor = DynastyGameTests.gifted(s, "Sindbad Reed", false, 90, 1);
        Person person = s.person(sailor);
        press(s, "voyage", person.id.toString(), "sail_1", "");
        s.check(world(s).voyages.size() == 1 && s.colony().getTravellingManager().isTravelling(sailor.getId()), "Did not set sail");
        s.check(count(s, Items.GOLD_INGOT) == 64 - Voyage.gold(Voyage.Kind.SAIL, 1), "Wrong price");
        Voyage voyage = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess()).voyages.get(0);
        s.check(voyage.equals(world(s).voyages.get(0)), "The voyage was not saved");
        world(s).voyages.clear();
        // 무사히 돌아오는 운을 골라 결과를 정산한다
        for (long seed = 0; ; seed++) {
            Voyage lucky = new Voyage(voyage.id(), voyage.player(), voyage.colony(), voyage.kind(), voyage.reach(), voyage.people(), voyage.start(), voyage.end(), seed);
            List<Voyage.Find> finds = lucky.finds(90);
            if (finds.contains(Voyage.Find.GOLD) && !finds.contains(Voyage.Find.LOST)) {
                int gold = count(s, Items.GOLD_INGOT);
                Trade.settle(s.player(), s.colony(), lucky);
                s.check(count(s, Items.GOLD_INGOT) > gold && !s.colony().getTravellingManager().isTravelling(sailor.getId()), "Did not come home with gold");
                break;
            }
        }

        // 불로초
        person.age = 20 * Life.DAY;
        long age = person.age;
        s.ok(PlayerService.rejuvenate(person, s.data()));
        s.check(person.age < age, "Not any younger");

        // 대관식은 왕관을 쓰고 한 번만 열린다
        s.check(!Ceremonies.crown(s.player(), s.center()), "Crowned without a crown");
        s.player().setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.CROWN.get()));
        House house = s.house();
        int prestige = house.prestige;
        Bond bond = SocialService.bond(s.data(), s.data().played(s.player().getUUID()), person);
        int opinion = bond.opinion;
        s.check(Ceremonies.crown(s.player(), s.center()) && house.prestige > prestige && bond.opinion == opinion + 8, "The coronation had no effect");
        s.check(!Ceremonies.crown(s.player(), s.center()), "Crowned twice");
        done(s);
    }
}
