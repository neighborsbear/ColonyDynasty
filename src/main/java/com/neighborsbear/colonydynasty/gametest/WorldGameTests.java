package com.neighborsbear.colonydynasty.gametest;

import net.minecraft.world.level.entity.EntityTypeTest;
import com.neighborsbear.colonydynasty.world.Jail;
import com.neighborsbear.colonydynasty.world.Negotiations;
import com.neighborsbear.colonydynasty.core.Peace;
import com.neighborsbear.colonydynasty.world.Downing;
import com.neighborsbear.colonydynasty.world.ShipMod;
import com.neighborsbear.colonydynasty.world.Wharf;
import com.neighborsbear.colonydynasty.world.KoreanNames;
import com.neighborsbear.colonydynasty.core.Names;
import com.minecolonies.api.colony.CitizenNameFile;
import com.neighborsbear.colonydynasty.world.WharfPier;
import com.neighborsbear.colonydynasty.world.Villages;
import com.ldtteam.structurize.util.BlockInfo;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.level.block.state.BlockState;
import java.util.function.IntBinaryOperator;
import net.minecraft.world.level.block.Blocks;
import com.neighborsbear.colonydynasty.core.Mint;
import com.neighborsbear.colonydynasty.core.Reform;
import com.neighborsbear.colonydynasty.core.Region;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.neighborsbear.colonydynasty.core.Story;
import com.neighborsbear.colonydynasty.world.Stories;
import com.evandev.fieldguide.server.progress.FieldGuideProgressManager;
import com.minecolonies.api.blocks.ModBlocks;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.core.colony.buildings.modules.BuildingModules;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingStable;
import com.minecolonies.core.entity.other.cavalry.CavalryHorseEntity;
import com.mojang.authlib.GameProfile;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.compat.FieldGuide;
import com.neighborsbear.colonydynasty.compat.Photos;
import com.neighborsbear.colonydynasty.core.Adventurer;
import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.Coin;
import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.Errand;
import com.neighborsbear.colonydynasty.core.Faction;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Captive;
import com.neighborsbear.colonydynasty.core.Party;
import com.neighborsbear.colonydynasty.world.Rosters;
import com.neighborsbear.colonydynasty.world.Trade;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import com.neighborsbear.colonydynasty.core.Squad;
import com.neighborsbear.colonydynasty.world.Trooper;
import com.neighborsbear.colonydynasty.world.TrooperArrow;
import com.neighborsbear.colonydynasty.world.Commands;
import com.neighborsbear.colonydynasty.world.Sieges;
import com.neighborsbear.colonydynasty.world.SiegeEngine;
import com.neighborsbear.colonydynasty.core.Engine;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import com.minecolonies.core.colony.jobs.JobHealer;
import com.minecolonies.core.colony.jobs.guard.JobRanger;
import java.util.ArrayList;
import java.util.List;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Nation;
import com.neighborsbear.colonydynasty.core.Office;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.RealmDeed;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.Residence;
import com.neighborsbear.colonydynasty.core.Rivalry;
import com.neighborsbear.colonydynasty.core.Route;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.core.Seal;
import com.neighborsbear.colonydynasty.world.Seals;
import com.neighborsbear.colonydynasty.world.Signets;
import net.minecraft.world.entity.item.ItemEntity;
import com.neighborsbear.colonydynasty.platform.SignetItem;
import com.neighborsbear.colonydynasty.platform.StackData;
import com.neighborsbear.colonydynasty.platform.SealedLetterItem;
import com.neighborsbear.colonydynasty.platform.TreatyItem;
import com.neighborsbear.colonydynasty.world.Treaties;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.Items;
import com.neighborsbear.colonydynasty.core.Secret;
import com.neighborsbear.colonydynasty.core.Voyage;
import com.neighborsbear.colonydynasty.core.Wanderer;
import com.neighborsbear.colonydynasty.core.Want;
import com.neighborsbear.colonydynasty.core.War;
import com.neighborsbear.colonydynasty.gametest.DynastyGameTests.Scene;
import com.neighborsbear.colonydynasty.platform.Ids;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModItems;
import com.neighborsbear.colonydynasty.platform.StackData;
import com.neighborsbear.colonydynasty.world.Act;
import com.neighborsbear.colonydynasty.world.Ceremonies;
import com.neighborsbear.colonydynasty.world.CourtService;
import com.neighborsbear.colonydynasty.world.Diplomacy;
import com.neighborsbear.colonydynasty.world.Exchange;
import com.neighborsbear.colonydynasty.world.Goods;
import com.neighborsbear.colonydynasty.world.Guilds;
import com.neighborsbear.colonydynasty.world.Horses;
import com.neighborsbear.colonydynasty.world.Lands;
import com.neighborsbear.colonydynasty.world.Money;
import com.neighborsbear.colonydynasty.world.Nations;
import com.neighborsbear.colonydynasty.world.Offices;
import com.neighborsbear.colonydynasty.world.PlayerService;
import com.neighborsbear.colonydynasty.world.Portraits;
import com.neighborsbear.colonydynasty.world.Realm;
import com.neighborsbear.colonydynasty.world.Rivals;
import com.neighborsbear.colonydynasty.world.Rumors;
import com.neighborsbear.colonydynasty.world.Secrets;
import com.neighborsbear.colonydynasty.world.Settlements;
import com.neighborsbear.colonydynasty.world.SocialService;
import com.neighborsbear.colonydynasty.world.StableCare;
import com.neighborsbear.colonydynasty.world.Trade;
import com.neighborsbear.colonydynasty.world.Views;
import com.neighborsbear.colonydynasty.world.VillageHouse;
import com.neighborsbear.colonydynasty.world.VillagePlan;
import com.neighborsbear.colonydynasty.world.Wanderers;
import com.neighborsbear.colonydynasty.world.Wants;
import com.neighborsbear.colonydynasty.world.Wars;
import com.neighborsbear.colonydynasty.world.Battles;
import com.neighborsbear.colonydynasty.world.Soldier;
import com.neighborsbear.colonydynasty.core.Battle;
import com.neighborsbear.colonydynasty.core.Conscription;
import com.neighborsbear.colonydynasty.core.Levy;
import com.neighborsbear.colonydynasty.core.Policy;
import com.neighborsbear.colonydynasty.world.Skills;
import com.minecolonies.core.colony.jobs.guard.JobKnight;
import com.neighborsbear.colonydynasty.world.WorldData;
import com.neighborsbear.colonydynasty.core.Deed;
import com.neighborsbear.colonydynasty.platform.ModEntities;
import com.neighborsbear.colonydynasty.world.DynastyData;
import com.neighborsbear.colonydynasty.world.Folk;
import com.neighborsbear.colonydynasty.world.Townsman;
import com.neighborsbear.colonydynasty.world.Households;
import com.neighborsbear.colonydynasty.core.Heredity;
import com.neighborsbear.colonydynasty.core.Lodger;
import com.neighborsbear.colonydynasty.core.Spot;
import com.neighborsbear.colonydynasty.core.Good;
import com.neighborsbear.colonydynasty.platform.Wares;
import com.minecolonies.api.util.FoodUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;
import java.util.List;
import java.util.ArrayList;
import java.util.Random;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import java.util.stream.LongStream;

/** 이웃 나라, 전쟁, 국가, 주민 생활, 조정, 원정의 자동 테스트. 버튼을 누르는 것과 같은 요청을 보낸다. */
@GameTestHolder(ColonyDynasty.MOD_ID)
@PrefixGameTestTemplate(false)
public class WorldGameTests {
    private static final String EMPTY = DynastyGameTests.EMPTY;

    /** 왕국 화면의 버튼을 누른다. */
    private static int contracts(ServerPlayer player) {
        return player.getInventory().items.stream().filter(stack -> stack.is(ModItems.CONTRACT.get())).mapToInt(ItemStack::getCount).sum();
    }

    private static void press(Scene s, String tab, String id, String act, String text) {
        pressAs(s.player(), tab, id, act, text);
    }

    private static void pressAs(ServerPlayer player, String tab, String id, String act, String text) {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "board");
        tag.putString("tab", tab);
        tag.putString("id", id);
        tag.putString("act", act);
        tag.putString("text", text);
        Views.receive(player, tag);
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
    static void done(Scene s) {
        WorldData data = world(s);
        data.lands.clear();
        data.policies.clear();
        data.drafted.clear();
        data.drafting.clear();
        data.treaties.clear();
        data.papers.clear();
        data.proposals.clear();
        data.nations.clear();
        data.homes.clear();
        data.lodgers.clear();
        data.hearths.clear();
        data.voyages.clear();
        data.routes.clear();
        data.omens.clear();
        data.rivalries.clear();
        data.adventurers.clear();
        data.wanderers.clear();
        data.turned.clear();
        data.secrets.clear();
        data.goods.clear();
        data.goodsOff.clear();
        data.hiding.clear();
        data.stalls.clear();
        data.seals.clear();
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
            ModConfig.setDistantBattles(true);
            for (int i = 0; i < 40 && !war.fallen; i++) {
                Wars.battle(s.player(), enemy, war);
                war.score = Math.max(war.score, 60);
            }
            s.check(war.fallen, "The weak neighbor did not fall");
            if (choice.equals("annex") || choice.equals("tribute")) {
                ModConfig.setPlayerKings(false);
                press(s, "world", enemy.id.toString(), choice, "");
                ModConfig.setPlayerKings(true);
                s.check(enemy.owner == null && enemy.relation(me).war == war, "Kept a neighbor although it is turned off");
            }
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

        ModConfig.setDistantBattles(false);
        // 국가: 정착지 하나와 다스리는 땅 하나로는 모자라다
        press(s, "nation", "nation", "found_nation", "Lionland");
        s.check(world(s).nations.isEmpty(), "Founded a nation too early");
        Land second = land(s, 5000, Scale.HAMLET);
        second.owner = me;
        second.taxed = -10;
        press(s, "nation", "nation", "found_nation", "Lionland");
        s.check(world(s).nations.containsKey(me) && Nations.bonus(s.colony()) == 0.05, "The nation was not founded");
        long gold = Money.held(s.player());
        press(s, "world", second.id.toString(), "tax", "");
        s.check(Money.held(s.player()) > gold && second.taxed >= 0, "No tax was collected");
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
        s.check(home.standing == 6 && count(s, Items.BREAD) == 1 && near(Money.held(s.player()), 400), "The work was not paid");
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
        // 이웃을 다스리지 못하게 막아 두면 물려받지도 빼앗지도 못한다
        ModConfig.setPlayerKings(false);
        press(s, "life", "home", "inherit", "");
        press(s, "life", "home", "plot", "");
        ModConfig.setPlayerKings(true);
        s.check(land.owner == null && world(s).homes.get(me) == home, "Took over a neighbor although it is turned off");
        // 시작 왕국은 설정과 관계없이 누구의 것도 되지 않는다
        land.start = true;
        press(s, "life", "home", "inherit", "");
        press(s, "life", "home", "plot", "");
        s.check(land.owner == null && world(s).homes.get(me) == home, "Took over the starting kingdom");
        s.check(WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess()).lands.get(land.id).start, "The starting kingdom was forgotten");
        land.start = false;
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

    /** 땅과 함께 만들어지는 마을: 배치가 저장되고, 청크마다 나눠 놓아도 건물이 선다. */
    @GameTest(template = EMPTY, batch = "worldSettlement", timeoutTicks = 400)
    public static void villagesAreBornAsColonies(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        ServerLevel level = s.level();
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        RandomState random = level.getChunkSource().randomState();
        // 시험 월드도 진짜 지형이다. 바다를 피해 터가 넉넉한 곳을 찾는다
        ChunkPos chunk = null;
        List<StructurePiece> pieces = List.of();
        // Rural Routes가 함께 있으면 그 무역소도 세운다
        StructurePoolElement market = Settlements.market(level.registryAccess(), level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(BuiltinStructures.VILLAGE_PLAINS), 42);
        for (int i = 0; i < 12 && (pieces == null || pieces.size() <= 3); i++) {
            chunk = new ChunkPos(s.center().offset(2000 + 400 * i, 0, 2000));
            pieces = Settlements.plan(level, generator, random, 42, chunk, level, Scale.TOWN, market);
        }
        s.check(pieces != null && pieces.size() > 3 && pieces.get(0) instanceof VillagePlan, "No settlement was laid out");
        List<StructurePiece> again = Settlements.plan(level, generator, random, 42, chunk, level, Scale.TOWN, market);
        s.check(pieces.stream().map(p -> p.getBoundingBox().toString()).toList().equals(again.stream().map(p -> p.getBoundingBox().toString()).toList()), "The layout is not the same twice");
        StructurePieceSerializationContext context = StructurePieceSerializationContext.fromLevel(level);
        List<StructurePiece> loaded = PiecesContainer.load((ListTag) new PiecesContainer(pieces).save(context), context).pieces();
        s.check(loaded.size() == pieces.size() && loaded.get(1).getBoundingBox().equals(pieces.get(1).getBoundingBox()), "The settlement was not saved");
        build(s, generator, loaded.get(1));
        BoundingBox house = loaded.get(1).getBoundingBox();
        long solid = BlockPos.betweenClosedStream(house.minX(), house.minY() + 2, house.minZ(), house.maxX(), house.maxY(), house.maxZ()).filter(p -> !level.getBlockState(p).isAir()).count();
        long walls = ((VillageHouse) loaded.get(1)).walls(level);
        s.check(walls > 50 && solid >= walls * 9 / 10, "The hall was not built: " + solid + " of " + walls);
        if (market != null) {
            tradePost(s, generator, loaded.get(loaded.size() - 1));
        }
        done(s);
    }

    /** 청크마다 자기 몫만 놓는다. */
    private static void build(Scene s, ChunkGenerator generator, StructurePiece piece) {
        ServerLevel level = s.level();
        BoundingBox all = piece.getBoundingBox();
        for (int x = all.minX() >> 4; x <= all.maxX() >> 4; x++) {
            for (int z = all.minZ() >> 4; z <= all.maxZ() >> 4; z++) {
                BoundingBox box = new BoundingBox(x * 16, level.getMinBuildHeight(), z * 16, x * 16 + 15, level.getMaxBuildHeight() - 1, z * 16 + 15);
                piece.postProcess(level, level.structureManager(), generator, level.random, box, new ChunkPos(x, z), all.getCenter());
            }
        }
    }

    /** Rural Routes의 무역소가 콜로니 마을에서 열리고, 미움받는 사람에게는 열리지 않는다. */
    private static void tradePost(Scene s, ChunkGenerator generator, StructurePiece piece) {
        s.check(piece instanceof PoolElementStructurePiece, "No trade post was laid out");
        build(s, generator, piece);
        BoundingBox box = piece.getBoundingBox();
        Block block = BuiltInRegistries.BLOCK.get(Ids.of("ruralroutes", "trade_station"));
        BlockPos pos = BlockPos.betweenClosedStream(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).filter(p -> s.level().getBlockState(p).is(block))
                .map(BlockPos::immutable).findFirst().orElse(null);
        s.check(pos != null, "The trade post has no station");
        Land land = Lands.register(s.level(), pos.getX() + 20, pos.getZ(), Scale.TOWN);
        Relation relation = land.relation(s.player().getUUID());
        s.player().setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 1.5);
        BlockHitResult hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        for (int opinion : new int[]{-80, 20}) {
            relation.opinion = opinion;
            s.player().gameMode.useItemOn(s.player(), s.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
            try {
                BlockEntity station = s.level().getBlockEntity(pos);
                boolean open = station.getClass().getMethod("getTradeNodeId").invoke(station) != null;
                s.check(open == opinion > 0, "Opinion " + opinion + " but the trade post is " + (open ? "open" : "closed"));
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException(error);
            }
        }
    }

    /** 이웃이 바라는 물품, 정보, 장소. */
    @GameTest(template = EMPTY, batch = "worldWants")
    public static void neighborsWantThings(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        UUID me = s.player().getUUID();
        Land land = land(s, 10, Scale.TOWN);
        String id = land.id.toString();
        Relation relation = land.relation(me);
        relation.opinion = 0;
        Relation.Favor favor = relation.favor(0);
        String post = "wish:" + id + ":0";
        s.player().getInventory().clearContent();

        // 물품: 다 모아야 끝나고, 끝내면 이번 차례에는 새로 바라지 않는다
        favor.turn = turn(land, w -> w.kind() == Want.Kind.GOODS);
        Want want = Want.of(land.seed, 0, favor.turn);
        press(s, "world", post, "wish_grant", "");
        s.check(favor.turn >= 0 && relation.opinion == 0, "Granted without the goods");
        Item item = BuiltInRegistries.ITEM.get(Ids.of("minecraft", want.name()));
        for (int i = 0; i < want.count(); i++) {
            s.player().getInventory().add(new ItemStack(item));
        }
        Relation saved = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess()).lands.get(land.id).relation(me);
        s.check(saved.favor(0).turn == favor.turn, "The wish was not saved");
        press(s, "world", post, "wish_grant", "");
        s.check(favor.turn < 0 && count(s, item) == 0 && near(Money.held(s.player()), 200 * Want.Kind.GOODS.emeralds) && relation.opinion == Want.Kind.GOODS.opinion, "The goods were not taken or paid");
        press(s, "world", post, "wish", "");
        s.check(favor.turn < 0, "They want something again at once");
        favor.last = -1;
        press(s, "world", post, "wish", "");
        s.check(favor.turn >= 0, "The wish was not accepted");
        press(s, "world", post, "wish_drop", "");
        s.check(favor.turn < 0 && relation.opinion == Want.Kind.GOODS.opinion, "Giving up had a price");

        // 장소: 그 땅에 서야 하고, 마을 바로 옆은 치지 않는다
        String biome = s.level().getBiome(s.player().blockPosition()).unwrapKey().orElseThrow().location().getPath();
        favor.turn = turn(land, w -> w.kind() == Want.Kind.PLACE && !w.name().equals(biome));
        Wants.look(s.player(), land, 0);
        s.check(!favor.seen, "Been there without going");
        favor.seen = true;
        press(s, "world", post, "wish_grant", "");
        s.check(favor.turn < 0 && !favor.seen && relation.memories.contains(Relation.Memory.HELPED), "The journey was not thanked");

        // 정보: 망원경 없이는 모른다. Field Guide에 적혀 있으면 안다
        favor.turn = turn(land, w -> w.kind() == Want.Kind.LORE);
        press(s, "world", post, "wish_grant", "");
        s.check(favor.turn >= 0, "Told of an animal never seen");
        if (FieldGuide.loaded()) {
            GuideTest.write(s.player(), Ids.of("minecraft", Want.of(land.seed, 0, favor.turn).name()));
        } else {
            favor.seen = true;
        }
        press(s, "world", post, "wish_grant", "");
        s.check(favor.turn < 0, "The story was not told");

        // 마을은 두 사람이 따로 바라고, 하나를 끝내도 다른 하나는 남는다. 옛 저장도 읽는다
        relation.favor(1).last = -1;
        press(s, "world", "wish:" + id + ":1", "wish", "");
        s.check(relation.favor(1).taken() && !favor.taken(), "The second request was not accepted");
        press(s, "world", "wish:" + id + ":2", "wish", "");
        s.check(relation.favors.size() == 2, "A town wants more than two things");
        CompoundTag old = world(s).save(new CompoundTag(), s.level().registryAccess());
        CompoundTag entry = old.getList("lands", 10).stream().map(l -> (CompoundTag) l).filter(l -> l.getUUID("id").equals(land.id)).findFirst().orElseThrow().getList("relations", 10).getCompound(0);
        entry.remove("favors");
        entry.putLong("wish", 7);
        entry.putBoolean("wishSeen", true);
        Relation.Favor read = WorldData.load(old, s.level().registryAccess()).lands.get(land.id).relation(me).favor(0);
        s.check(read.turn == 7 && read.seen && read.last == -1, "An old request was forgotten");
        done(s);
    }

    /** 모험가: 길드에 이름을 올리고, 부탁을 들어주고, 한 일을 알려 명성을 얻는다. */
    @GameTest(template = EMPTY, batch = "worldGuild")
    public static void adventurersAndGuilds(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        UUID me = s.player().getUUID();
        BlockPos at = s.player().blockPosition();
        Land land = land(s, 10, Scale.TOWN);
        Land far = land(s, 700, Scale.HAMLET);
        Relation relation = land.relation(me);
        relation.opinion = 0;
        far.relation(me).opinion = 0;
        s.player().getInventory().clearContent();

        // 선술집이 있어야 길드다
        press(s, "guild", "guild", "lodge", "");
        s.check(s.player().getRespawnPosition() == null, "Stayed at a guild that is not there");
        Land.Plot tavern = new Land.Plot("tavern", at.getX() - 5, at.getY() - 1, at.getZ() - 5, 11, 11, 0);
        tavern.level = 1;
        land.plots.add(tavern);

        // 어디에 살든, 왕이든 이름을 올릴 수 있다. 묵는 것도 된다
        press(s, "guild", "guild", "enlist", "");
        s.check(Guilds.member(s.player()), "A king could not sign up");
        press(s, "guild", "guild", "lodge", "");
        s.check(at.equals(s.player().getRespawnPosition()), "Could not stay at the guild");
        s.colony().getPermissions().setOwner(FakePlayerFactory.get(s.level(), new GameProfile(UUID.randomUUID(), "Other")));
        Adventurer book = world(s).adventurers.get(me);

        // 먼 마을의 부탁은 여기서 맡되 끝내는 것은 그 마을에서 한다
        String post = "wish:" + far.id + ":0";
        press(s, "guild", post, "wish", "");
        s.check(far.relation(me).favor(0).turn >= 0, "Could not take a request of another town");
        far.relation(me).favor(0).turn = turn(far, w -> w.kind() == Want.Kind.PLACE);
        far.relation(me).favor(0).seen = true;
        press(s, "guild", post, "wish_grant", "");
        s.check(far.relation(me).favor(0).turn >= 0, "Finished a request from afar");

        // 알려야 명성이 오르고, 같은 이야기는 한 번뿐이다
        relation.favor(0).turn = turn(land, w -> w.kind() == Want.Kind.PLACE);
        relation.favor(0).seen = true;
        press(s, "guild", "wish:" + land.id + ":0", "wish_grant", "");
        s.check(relation.helped == 1 && book.deeds == 1 && book.fame == 0, "The deed was not noted");
        Guilds.visit(s.player(), world(s));
        s.check(book.untold(Adventurer.Sight.LAND) == 1 && book.untold(Adventurer.Sight.BIOME) == 1, "The visit was not noted");
        press(s, "guild", "guild", "report", "");
        int fame = book.fame;
        s.check(fame == Adventurer.DEED + 6 + 4 && book.deeds == 0, "Wrong fame: " + fame);
        Guilds.visit(s.player(), world(s));
        press(s, "guild", "guild", "report", "");
        s.check(book.fame == fame, "The same story twice");

        // 미움받는 마을의 길드는 받아 주지 않는다
        relation.opinion = -80;
        press(s, "guild", "guild", "resign", "");
        s.check(Guilds.member(s.player()), "Served by a hostile town");

        // 이름난 모험가는 불려 가고, 떠나면 다시 모험가다
        relation.opinion = 50;
        relation.helped = 3;
        String id = land.id.toString();
        press(s, "world", id, "join_called", "");
        s.check(world(s).homes.isEmpty(), "A newcomer was called");
        book.fame = Adventurer.Renown.TRUSTED.fame;
        press(s, "world", id, "join_called", "");
        Residence home = world(s).homes.get(me);
        s.check(home != null && home.place() == Residence.Place.RESIDENT && Guilds.member(s.player()), "The call was not answered");
        press(s, "world", id, "move_out", "");
        s.check(Guilds.member(s.player()) && book.fame == Adventurer.Renown.TRUSTED.fame, "Leaving cost the good name");

        // NPC 모험가는 마을을 돌아다닌다
        Wanderers.tick(s.level().getServer());
        s.check(!world(s).wanderers.isEmpty(), "No adventurers on the road");
        Wanderer one = world(s).wanderers.get(0);
        UUID before = one.to;
        // 다른 사람들이 모두 이 마을에 있으면 저쪽에는 자리가 있다
        world(s).wanderers.forEach(w -> w.to = before);
        one.leave = 0;
        Wanderers.tick(s.level().getServer());
        s.check(before.equals(one.from) && !before.equals(one.to) && one.arrive > one.depart, "The adventurer did not move on");
        land.guild = tavern;
        WorldData copy = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess());
        Adventurer saved = copy.adventurers.get(me);
        s.check(saved.fame == book.fame && saved.since == book.since && saved.seen.equals(book.seen) && copy.lands.get(land.id).guild.level == 1
                && copy.lands.get(land.id).relation(me).helped == 3 && copy.wanderers.size() == world(s).wanderers.size() && copy.wanderers.get(0).to.equals(one.to), "The guild was not saved");
        press(s, "guild", "guild", "resign", "");
        s.check(!Guilds.member(s.player()), "Could not quit");
        done(s);
    }

    /** 정착지가 없어도 이웃을 다스리면 상단을 보내고, 왕관을 쓰고, 다른 왕과 겨룬다. */
    @GameTest(template = EMPTY, batch = "worldLandedKings")
    public static void kingsNeedNoColony(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        WorldData data = world(s);
        ServerPlayer king = FakePlayerFactory.get(s.level(), new GameProfile(UUID.randomUUID(), "Landed"));
        UUID me = king.getUUID();
        Land seat = land(s, 900, Scale.CITY);
        Land small = land(s, 1500, Scale.HAMLET);
        Land friend = land(s, 2100, Scale.TOWN);
        friend.relation(me).opinion = 50;
        s.check(!offered(Diplomacy.acts(king, friend), "route_new"), "Anyone can open a route");
        seat.owner = small.owner = me;
        s.check(offered(Diplomacy.acts(king, friend), "route_new") && !offered(Diplomacy.acts(king, seat), "route_new"), "The king of a town cannot open a route");
        s.ok(Diplomacy.act(king, friend, "route_new"));
        Route route = data.routes.get(0);
        s.check(route.home.equals(Route.LAND + seat.id) && Math.abs(Trade.length(server, route) - friend.distance(seat.x, seat.z)) < 1 && Trade.profit(server, route) > 0, "The route does not start at the seat");
        // 대관식
        king.moveTo(seat.x, 70, seat.z);
        BlockPos throne = new BlockPos(seat.x, 70, seat.z);
        s.check(!Ceremonies.crown(king, throne), "Crowned without a crown");
        king.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.CROWN.get()));
        s.check(!Ceremonies.crown(king, new BlockPos(friend.x, 70, friend.z)), "Crowned in a town of another");
        int before = small.relation(me).opinion;
        s.check(Ceremonies.crown(king, throne) && small.relation(me).opinion > before && !Ceremonies.crown(king, new BlockPos(small.x, 70, small.z)), "The coronation went wrong");
        // 다른 왕
        UUID rival = s.player().getUUID();
        s.check(Rivals.kings(s.player()).contains(me), "The landed king is not known");
        s.check(offered(Rivals.acts(king, rival), "challenge_gold"), "The landed king cannot challenge");
        data.nations.put(me, new Nation(me, "Landed", 0));
        data.nations.put(rival, new Nation(rival, "Rival", 0));
        Rivalry rivalry = new Rivalry(rival, me, Rivalry.Stake.NATION);
        data.rivalries.add(rivalry);
        Rivals.award(server, rivalry, rival);
        s.check(me.equals(seat.owner) && rival.equals(small.owner) && !data.nations.containsKey(me), "The stakes did not change hands");
        WorldData copy = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess());
        s.check(copy.lands.get(seat.id).crowned != null && copy.lands.get(friend.id).crowned == null && copy.routes.get(0).home.equals(route.home), "It was forgotten");
        seat.owner = null;
        s.check(!Nations.king(server, me), "Still a king without land");
        done(s);
    }

    private static boolean offered(List<Act> acts, String key) {
        return acts.stream().anyMatch(a -> a.key().equals(key));
    }

    /** 지역마다 화폐가 다르고, 마을은 그 화폐만, 작은 마을은 물건만 받는다. 환전은 그 지역의 화폐로 바꿀 때만 공짜다. */
    @GameTest(template = EMPTY, batch = "worldMoney")
    public static void coinsAndExchange(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        ServerPlayer player = s.player();
        MinecraftServer server = s.level().getServer();
        // 맞닿은 지역은 화폐가 다르고 네 가지가 모두 나온다
        Set<Integer> found = new HashSet<>();
        int changes = 0;
        int last = -1;
        for (int x = -12000; x <= 12000; x += 100) {
            int coin = Region.of(7, x, 40, 3000, 4);
            found.add(coin);
            changes += coin == last ? 0 : 1;
            last = coin;
        }
        s.check(found.size() == 4 && changes >= 6 && changes <= 20, "Wrong regions: " + found + " " + changes);
        s.check(Region.of(7, 500, 500, 3000, 1) == 0, "One currency must be used everywhere");

        Land town = land(s, 9000, Scale.TOWN);
        Land hamlet = land(s, 9400, Scale.HAMLET);
        Money.Tender open = Money.at(server, town);
        s.check(open.kinds().size() == 19 && open.money().kinds().size() == 4, "A town without an exchange must take any money");
        town.exchange = new Land.Plot("exchange", town.x, 64, town.z, 11, 11, 0);
        town.exchange.level = 1;
        Money.Tender coin = Money.at(server, town);
        s.check(coin.kinds().equals(open.money().kinds()), "The town takes more than its own coin");
        Money.Tender barter = Money.at(server, hamlet);
        s.check(barter.kinds().stream().noneMatch(Money.Kind::coin) && barter.money().kinds().get(0).item() == Items.EMERALD, "The hamlet does not barter");

        player.getInventory().clearContent();
        player.getInventory().add(new ItemStack(Items.GOLD_INGOT, 3));
        s.check(coin.held(player) == 0 && barter.held(player) == 3000, "Wrong purse");
        Money.take(player, 1200, barter);
        s.check(count(s, Items.GOLD_INGOT) == 1 && count(s, Items.EMERALD) == 4, "Wrong change in the hamlet");
        player.getInventory().clearContent();
        // 큰 값을 받으면 가장 적은 닢으로 나뉘고, 내면 거스름이 딱 맞는다. 올라가는 단위는 화폐마다 다르다
        List<Money.Kind> set = coin.money().kinds();
        long copper = set.get(3).value();
        Money.give(player, 2 * set.get(0).value() + 3 * set.get(1).value() + 4 * set.get(2).value(), coin);
        s.check(count(s, set.get(0).item()) == 2 && count(s, set.get(1).item()) == 3 && count(s, set.get(2).item()) == 4 && count(s, set.get(3).item()) == 0, "Wrong coins");
        for (int price : new int[]{7, 340, 999, 1}) {
            long held = coin.held(player);
            Money.take(player, price * copper, coin);
            s.check(coin.held(player) == held - price * copper, "Paid the wrong amount for " + price);
        }
        // 마을 밖의 일에는 어떤 돈이든 낸다. 화폐로 충분하면 금괴는 그대로다
        player.getInventory().add(new ItemStack(Items.GOLD_INGOT, 2));
        Money.take(player, 1000, Money.any(player));
        s.check(count(s, Items.GOLD_INGOT) == 2, "Spent ingots before coins");
        Money.take(player, Money.held(player), Money.any(player));
        s.check(player.getInventory().isEmpty(), "Something was left after paying everything");

        // 화폐 개혁: 다스리는 곳이 모두 새 화폐를 쓰고, 한동안 다시 하지 못한다
        UUID me = player.getUUID();
        town.owner = me;
        hamlet.owner = me;
        Money.Currency next = Money.coins().stream().filter(c -> !c.equals(open.money())).findFirst().orElseThrow();
        String row = "coin:" + next.name();
        press(s, "nation", row, "reform", "");
        s.check(world(s).reforms.isEmpty(), "Reformed without paying");
        player.getInventory().add(new ItemStack(Items.DIAMOND, 64));
        long paid = Money.held(player);
        int liked = town.relation(me).opinion;
        press(s, "nation", row, "reform", "");
        s.check(Money.at(server, town).kinds().equals(next.kinds()) && Money.at(server, hamlet).money().equals(next), "The reform did not reach the towns");
        s.check(paid - Money.held(player) >= Money.GOLD * Reform.cost(2) && town.relation(me).opinion < liked, "The reform cost nothing: " + (paid - Money.held(player)) + " " + liked + " " + town.relation(me).opinion);
        s.check(WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess()).reforms.equals(world(s).reforms), "The reform was not saved");
        press(s, "nation", row, "reform_end", "");
        s.check(Money.at(server, town).money().equals(next), "Two reforms in a row");
        world(s).reforms.put(me, new Reform(next.name(), -Reform.WAIT));
        press(s, "nation", row, "reform_end", "");
        s.check(Money.at(server, town).money().equals(open.money()) && Money.at(server, hamlet).money().kinds().get(0).item() == Items.EMERALD, "The old money did not come back");
        player.getInventory().clearContent();

        // 설정에 적은 돈
        ModConfig.setCurrencies(List.of("minecraft:apple, 50", "gone:coin, 5", "#minecraft:planks, 2", "broken", "minecraft:stick, -3"));
        s.check(Money.worth(new ItemStack(Items.APPLE)) == 500 && Money.worth(new ItemStack(Items.OAK_PLANKS)) == 20 && Money.worth(new ItemStack(Items.GOLD_INGOT)) == 0 && Money.worth(new ItemStack(Items.STICK)) == 0, "The money of the config was not read");
        ModConfig.setCurrencies(List.of());
        // 월드의 시드에 따라 두 마을 사이로 지역의 경계가 지나갈 수 있어 마을의 화폐와 같은지는 보지 않는다
        s.check(Money.coins().contains(Money.at(server, hamlet).money()), "The hamlet has nothing to take");
        ModConfig.setCurrencies(null);
        ModConfig.setCoins(List.of("clay = minecraft:clay_ball 0.5, minecraft:brick 40, gone:coin 7", "broken", "none = gone:coin 1"));
        s.check(Money.coins().size() == 1 && Money.at(server, town).money().kinds().stream().map(Money.Kind::item).toList().equals(List.of(Items.BRICK, Items.CLAY_BALL)) && Money.worth(new ItemStack(Items.CLAY_BALL)) == 5, "The coin of the config was not used");
        ModConfig.setCoins(List.of());
        s.check(Money.at(server, town).money().kinds().get(0).item() == Items.EMERALD, "The town still wants coins");
        ModConfig.setCoins(null);

        // 화폐마다 올라가는 단위가 다르다
        List<List<Long>> steps = Money.coins().stream().map(c -> java.util.stream.IntStream.range(0, 3).mapToObj(i -> c.kinds().get(2 - i).value() / c.kinds().get(3 - i).value()).toList()).toList();
        s.check(steps.equals(List.of(List.of(10L, 10L, 10L), List.of(20L, 12L, 6L), List.of(12L, 12L, 12L), List.of(6L, 25L, 8L))), "Wrong steps between the coins: " + steps);
        s.check(Money.coins().stream().allMatch(c -> java.util.stream.IntStream.range(0, 3).allMatch(i -> c.kinds().get(i).value() % c.kinds().get(i + 1).value() == 0)), "A coin cannot be changed into the next smaller one");

        // 어떤 돈을 어디서 어떻게 바꿔도 값이 늘지 않고, 상인에게 사서 되팔아도 끝자리로 이득을 보지 못한다
        for (Money.Currency here : Money.coins()) {
            for (Money.Kind from : Money.kinds()) {
                for (Money.Kind to : Money.kinds()) {
                    for (long n = 1; n < 40 && !from.equals(to); n++) {
                        Coin.Swap swap = Coin.swap(from.value(), to.value(), n, here.kinds().contains(to) ? 0 : 10);
                        s.check(n * to.value() + swap.change() <= swap.pieces() * from.value(), "Changing " + from.item() + " into " + to.item() + " makes money");
                    }
                }
            }
            for (Money.Currency there : Money.coins()) {
                for (int amount = 5; amount < 20000; amount += 37) {
                    s.check(here.charge(amount) >= amount && there.pays(amount) <= amount, "Rounding makes money at " + amount);
                }
            }
        }
        town.sold.put(3, new int[]{2, 0, 1});
        town.soldDay = 7;
        Land again = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess()).lands.get(town.id);
        s.check(again.soldDay == 7 && Arrays.equals(again.sold.get(3), new int[]{2, 0, 1}), "What was sold is forgotten");
        town.sold.clear();

        // 환전
        Money.Kind ingot = kind(Items.GOLD_INGOT);
        Money.Kind diamond = kind(Items.DIAMOND);
        Money.Currency ruden = Money.coins().get(0);
        Money.Kind silver = kind(ModItems.coin(Mint.RUDEN, Coin.SILVER));
        Money.Kind foreign = kind(ModItems.coin(Mint.JAHAL, Coin.SILVER));
        player.getInventory().add(new ItemStack(Items.GOLD_INGOT, 4));
        Exchange.swap(player, ingot, silver, ruden, 10);
        s.check(count(s, Items.GOLD_INGOT) == 3 && count(s, silver.item()) == 10, "Changing into the local money was not free");
        Exchange.swap(player, silver, foreign, ruden, 16);
        s.check(count(s, silver.item()) == 10 && count(s, foreign.item()) == 0, "Got foreign money without the fee");
        // 자할 은화 넷은 루덴 은화 2.4의 값이고 수수료가 10%라서 2.64다. 셋을 내고 동화 셋을 돌려받는다
        Exchange.swap(player, silver, foreign, ruden, 4);
        s.check(count(s, silver.item()) == 7 && count(s, foreign.item()) == 4 && count(s, ModItems.coin(Mint.RUDEN, Coin.COPPER)) == 3, "Wrong fee for foreign money");
        player.getInventory().add(new ItemStack(Items.GOLD_INGOT));
        Exchange.swap(player, ingot, diamond, ruden, 1);
        s.check(count(s, Items.DIAMOND) == 1 && count(s, Items.GOLD_INGOT) == 0 && count(s, silver.item()) == 14, "Wrong fee for a diamond");
        for (long have = 0; have < 60; have++) {
            long most = Coin.most(20, have, 300, 10);
            s.check((most == 0 || Coin.swap(20, 300, most, 10).pieces() <= have) && Coin.swap(20, 300, most + 1, 10).pieces() > have, "Wrong maximum for " + have);
        }
        player.getInventory().clearContent();
        done(s);
    }

    /** 화폐의 개수로 맞추면서 생긴 차이뿐인지. */
    private static boolean near(long money, long value) {
        return Math.abs(money - value) <= 80;
    }

    private static Money.Kind kind(Item item) {
        return Money.kinds().stream().filter(k -> k.item() == item).findFirst().orElseThrow();
    }

    /** 특산품은 파일과 명령어로 더하고, 기후를 따르며, 사라진 것이 저장되어 있어도 멈추지 않는다. */
    @GameTest(template = EMPTY, batch = "worldGoods")
    public static void specialtiesFollowTheLand(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.check(Goods.all(server).size() == 53, "The built-in specialties were not read: " + Goods.all(server).keySet());
        Land land = land(s, 900, Scale.CITY);
        List<Goods.Specialty> made = Goods.made(server, land);
        List<Goods.Specialty> wanted = Goods.wanted(server, land);
        s.check(made.size() == 2 + Math.min(3, Scale.CITY.ordinal()) && !wanted.isEmpty() && wanted.stream().noneMatch(made::contains), "Wrong goods: " + land.goods + " " + land.wants);
        Land old = land(s, 1400, Scale.TOWN);
        old.settledGoods = true;
        s.check(Goods.made(server, old).get(0).id().equals("colonydynasty:" + old.good.key()) && Goods.wanted(server, old).get(0).id().equals("colonydynasty:" + old.lack.key()), "An old town lost its specialty");
        // 데이터를 붙인 물건을 올린다
        ItemStack stack = new ItemStack(Items.IRON_SWORD);
        StackData.setList(stack, "test", new ListTag());
        s.player().setItemInHand(InteractionHand.MAIN_HAND, stack);
        Goods.register(s.player(), "hot", 5);
        s.player().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.HONEY_BOTTLE, 4));
        Goods.register(s.player(), "any", 3);
        String sword = "world:minecraft/iron_sword";
        String honey = "world:minecraft/honey_bottle";
        s.check(Goods.all(server).containsKey(sword) && Goods.all(server).get(honey).lot().getCount() == 4, "Could not register what was held: " + Goods.all(server).keySet());
        int swords = 0;
        int honeys = 0;
        for (int i = 0; i < 40; i++) {
            Land town = land(s, 2000 + i * 400, Scale.CITY);
            Goods.made(server, town);
            // 시험 월드의 땅은 버전마다 다르다
            swords += town.goods.contains(sword) && !Goods.hot(server, town) ? 1 : 0;
            honeys += town.goods.contains(honey) ? 1 : 0;
            if (i == 39) {
                town.goods.clear();
                town.goods.addAll(List.of("gone:thing", honey));
                s.check(Goods.made(server, town).size() == 1, "A missing specialty was not skipped");
            }
        }
        // 값은 가장 가까운 산지를 따른다. 더 가까운 곳에서 나기 시작하면 내려가고, 폐허가 되면 다시 오른다
        world(s).lands.values().removeIf(l -> l != land && l != old);
        world(s).lands.values().forEach(l -> l.goods.remove(honey));
        Goods.Specialty jar = Goods.all(server).get(honey);
        double unknown = Goods.price(server, land, jar, true);
        Land distant = land(s, 900 + 9000, Scale.TOWN);
        Goods.made(server, distant);
        distant.goods.clear();
        distant.goods.add(honey);
        double dear = Goods.price(server, land, jar, true);
        Land near = land(s, 900 + 600, Scale.TOWN);
        Goods.made(server, near);
        near.goods.clear();
        near.goods.add(honey);
        double cheap = Goods.price(server, land, jar, true);
        near.ruined = true;
        s.check(Goods.source(server, land, jar) == 9000 && dear > unknown && unknown > cheap && Goods.price(server, land, jar, true) == dear, "Distance was ignored: " + dear + " " + unknown + " " + cheap);
        near.ruined = false;
        s.check(swords == 0 && honeys > 0, "Climate was ignored: " + swords + " " + honeys);
        WorldData copy = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess());
        s.check(copy.goods.equals(world(s).goods) && copy.goods.size() == 2 && copy.lands.get(land.id).goods.equals(land.goods) && copy.lands.get(old.id).settledGoods && !copy.lands.get(land.id).settledGoods, "The specialties were forgotten");
        Goods.remove(server, sword);
        Goods.remove(server, honey);
        Goods.remove(server, "colonydynasty:silk");
        s.check(Goods.all(server).size() == 52 && world(s).goods.isEmpty(), "Could not remove a specialty");
        Goods.restore(server, "colonydynasty:silk");
        s.check(Goods.all(server).size() == 53, "Could not restore a specialty");
        done(s);
    }

    /** 특산품 아이템은 쓸 데가 있고, 먹을 것은 작은 집에서도 먹으며, 좋아하는 사람에게 더 기쁘고, 예전 마을은 지킨 채 늘어난다. */
    @GameTest(template = EMPTY, batch = "worldWares")
    public static void waresFollowTheirUse(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        for (String name : Wares.NAMES) {
            Item item = ModItems.ware(name);
            s.check(Wares.useful(item) || usedInRecipe(server, item), "Nothing to do with " + name);
        }
        for (String name : List.of("honey_cake", "dried_fruit", "smoked_fish", "aged_cheese", "cured_ham", "rice_cake", "chocolate", "pickled_olives", "rye_bread", "berry_jam", "spiced_stew", "kings_honey", "coffee", "mead", "cider", "brewed_tea")) {
            s.check(FoodUtils.canEatLevel(new ItemStack(ModItems.ware(name)), 5), name + " is too small to eat at level 5");
        }
        ItemStack cake = new ItemStack(ModItems.ware("honey_cake"));
        s.check(cake.getMaxStackSize() == 64 && !cake.isDamageableItem() && new ItemStack(ModItems.ware("damascus_sword")).getMaxDamage() == 900, "Food behaves like a tool");
        for (Goods.Specialty good : Goods.all(server).values()) {
            s.check(good.lot().getCount() <= good.lot().getMaxStackSize(), "The lot of " + good.id() + " does not fit in one stack");
        }
        s.check(FoodUtils.canEatLevel(new ItemStack(ModItems.good(Good.WINE)), 5), "Wine is too small to eat at level 5");
        Person fan = s.person(DynastyGameTests.gifted(s, "Ann Reed", true, 60, 0));
        int ordinary = SocialService.weigh(server, new Bond(0), fan, new ItemStack(Items.IRON_SWORD), fan.personality());
        int treasure = SocialService.weigh(server, new Bond(0), fan, new ItemStack(ModItems.ware("damascus_sword")), fan.personality());
        s.check(treasure > ordinary, "A specialty weapon was not worth more: " + treasure + " " + ordinary);
        Land aged = land(s, 3000, Scale.CITY);
        aged.goodsEdition = 0;
        aged.settledGoods = true;
        aged.goods.clear();
        aged.goods.add("colonydynasty:silk");
        aged.wants.clear();
        aged.wants.add("colonydynasty:spice");
        List<Goods.Specialty> made = Goods.made(server, aged);
        List<Goods.Specialty> wanted = Goods.wanted(server, aged);
        s.check(made.get(0).id().equals("colonydynasty:silk") && made.size() == 2 + Math.min(3, Scale.CITY.ordinal()) && aged.goodsEdition == 1, "An old town was not grown: " + aged.goods);
        s.check(wanted.get(0).id().equals("colonydynasty:spice") && wanted.size() == 8, "An old town kept too few wants: " + aged.wants);
        done(s);
    }

    private static boolean usedInRecipe(MinecraftServer server, Item item) {
        ItemStack stack = new ItemStack(item);
        return server.getRecipeManager().getRecipes().stream().map(holder -> holder.value()).anyMatch(recipe -> recipe.getIngredients().stream().anyMatch(ingredient -> ingredient.test(stack)));
    }

    /** 비밀 의뢰의 저장. 이야기는 진짜 서버에서 시험한다. */
    @GameTest(template = EMPTY, batch = "worldSecrets")
    public static void secretsAreKept(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        UUID me = s.player().getUUID();
        Secret secret = Secrets.of(s.level().getServer(), me);
        Land land = land(s, 700, Scale.TOWN);
        Secret.Quest quest = new Secret.Quest();
        quest.contact = UUID.randomUUID();
        quest.host = quest.land = land.id;
        quest.target = land.slot(3);
        quest.slot = 3;
        quest.motive = Secret.Motive.HEIR;
        quest.taken = quest.grave = true;
        quest.x = 7;
        secret.quest = quest;
        secret.told = 2;
        secret.shut.put(land.id, 9L);
        secret.later.add(new Secret.Later(4, Secret.Motive.FAMILY, land.id, land.slot(2), 2));
        world(s).hiding.put(quest.target, 12L);
        land.hush = 5;
        WorldData copy = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess());
        Secret saved = copy.secrets.get(me);
        s.check(saved.told == 2 && saved.quest.target.equals(quest.target) && saved.quest.x == 7 && saved.quest.taken && saved.quest.grave && saved.quest.motive == Secret.Motive.HEIR
                && saved.shut.equals(secret.shut) && saved.later.equals(secret.later) && copy.hiding.equals(world(s).hiding) && copy.lands.get(land.id).hush == 5, "The secret was forgotten");
        done(s);
    }

    /** 말 상인의 마구간: 말은 다시 와도 같은 말이고, 상인이 없으면 살 수 없다. */
    @GameTest(template = EMPTY, batch = "worldHorses")
    public static void horsesForSale(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        Horses.Trade before = ModConfig.horseTrade();
        ModConfig.setHorseTrade(Horses.Trade.ALWAYS);
        BlockPos at = s.player().blockPosition();
        Land land = land(s, 10, Scale.TOWN);
        s.check(Horses.trades(land) && !Horses.trades(land(s, 700, Scale.HAMLET)), "The wrong places have a horse trader");
        land.stable = new Land.Plot("stable", at.getX() - 9, at.getY() - 1, at.getZ() - 5, 19, 11, 0);
        Horses.tick(s.level(), land);
        s.check(horses(s).isEmpty(), "Horses came before the stable was built");
        land.stable.level = 1;
        Horses.tick(s.level(), land);
        Horses.tick(s.level(), land);
        List<AbstractHorse> first = horses(s);
        s.check(first.size() == 2 && first.stream().allMatch(h -> Horses.forSale(h) && !h.isBaby() && h.isInvulnerable() && Horses.price(h) >= 6 && Horses.price(h) <= 60), "The stalls are wrong: " + first);

        // 상인이 없으면 팔지 않고 금괴도 그대로다
        AbstractHorse one = first.get(0);
        s.player().getInventory().clearContent();
        s.player().getInventory().add(new ItemStack(Items.GOLD_INGOT, 64));
        s.player().moveTo(one.position());
        s.check(!Horses.buy(s.player()), "Bought a horse without looking at one");
        Horses.look(s.player(), one);
        s.check(!Horses.buy(s.player()) && count(s, Items.GOLD_INGOT) == 64 && !one.isTamed() && Horses.forSale(one), "Bought a horse from nobody");

        // 마을이 잠들었다 깨어도, 저장했다 불러와도 같은 말이다
        Horses.sleep(land);
        s.check(horses(s).isEmpty(), "Horses stayed when the town went to sleep");
        s.check(WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess()).stalls.equals(world(s).stalls) && WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess()).lands.get(land.id).stable.level == 1, "The stable was not saved");
        Horses.tick(s.level(), land);
        s.check(horses(s).stream().map(h -> h.getUUID() + "/" + Horses.price(h)).sorted().toList().equals(first.stream().map(h -> h.getUUID() + "/" + Horses.price(h)).sorted().toList()), "Other horses came back");

        // 팔린 칸은 그날까지 비어 있다
        CompoundTag sold = new CompoundTag();
        sold.putLong("back", Long.MAX_VALUE);
        world(s).stalls.put(land.id + "/0", sold);
        Horses.sleep(land);
        Horses.tick(s.level(), land);
        s.check(horses(s).size() == 1, "A sold horse came back at once");
        ModConfig.setHorseTrade(Horses.Trade.NEVER);
        Horses.tick(s.level(), land);
        s.check(horses(s).isEmpty(), "Horses stayed after the trade was turned off");
        ModConfig.setHorseTrade(before);
        done(s);
    }

    /** 마구간지기의 AI에서 이름으로 부른다. */
    private static Object ask(Object ai, String name) {
        try {
            for (Class<?> type = ai.getClass(); type != null; type = type.getSuperclass()) {
                for (Method method : type.getDeclaredMethods()) {
                    if ((method.getName().equals(name) || method.getName().endsWith("colonydynasty$" + name)) && method.getParameterCount() == 0 && !method.isBridge()) {
                        method.setAccessible(true);
                        return method.invoke(ai);
                    }
                }
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(name, error);
        }
        throw new IllegalStateException("No " + name);
    }

    /** 마구간지기가 그 일을 하겠다고 할 때까지 묻고, 끝날 때까지 시킨다. */
    /** 항구: 앞은 바다를 보고 잔교는 바다로 뻗는다. 배 상인은 규모와 기후에 맞는 배를 판다. */
    @GameTest(template = EMPTY, batch = "worldWharf")
    public static void harborFacesTheSea(GameTestHelper helper) {
        // 바다는 x 44부터다. 물은 WATER이고, 땅은 높이 62다. 해수면은 60
        IntBinaryOperator ground = (x, z) -> x >= 44 ? Wharf.WATER : 62;
        Land.Plot plot = Wharf.site(20, 20, ground, p -> false, 60);
        if (plot == null || plot.rotation != Wharf.rotationFor(1, 0) || plot.x != 35 || plot.width != 9 || plot.depth != 11) {
            helper.fail("The wharf did not find the shore or did not face the sea: " + plot);
        }
        if (Wharf.site(20, 20, (x, z) -> 62, p -> false, 60) != null) {
            helper.fail("A wharf was found with no sea");
        }
        for (int rotation = 0; rotation < 4; rotation++) {
            int[] front = Wharf.front(rotation);
            if (Wharf.rotationFor(front[0], front[1]) != rotation) {
                helper.fail("The front does not turn back to rotation " + rotation);
            }
        }
        // 해수면과 같은 높이의 모래밭은 땅이다. 물가로 쓸 수 있어야 한다
        if (Wharf.site(20, 20, (x, z) -> x >= 44 ? Wharf.WATER : 60, p -> false, 60) == null) {
            helper.fail("A sandy beach at the sea level was not accepted as land");
        }
        // 비스듬한 해안에도 선다. 땅의 높이를 4칸마다 재는 지형 생성에서도 같다
        for (int sign = -1; sign <= 1; sign += 2) {
            int way = sign;
            if (Wharf.site(20, 20, (x, z) -> way * ((x & ~3) + (z & ~3) - 40) >= 44 ? Wharf.WATER : 62, p -> false, 60) == null) {
                helper.fail("A slanted shore has no wharf");
            }
        }
        // 잔교: 열여섯 줄은 너비 5, 끝 네 줄은 너비 9
        int cells = 0;
        for (int along = -1; along <= Wharf.PIER; along++) {
            for (int side = -5; side <= 5; side++) {
                if (Wharf.pierCell(along, side)) {
                    cells++;
                }
            }
        }
        if (cells != 16 * 5 + 4 * 9) {
            helper.fail("The pier has " + cells + " cells");
        }
        if (Folk.of(Folk.BERTH) != Folk.SHIPWRIGHT) {
            helper.fail("The berth is not the ship trader's");
        }
        helper.succeed();
    }

    /** 배 상인이 파는 배는 규모가 커질수록 늘고, 기후에 따라 드라카르나 다우가 된다. 나무는 마을의 양식을 따른다. */
    @GameTest(template = EMPTY, batch = "worldShips")
    public static void shipTraderSellsBoats(GameTestHelper helper) {
        if (ShipMod.boats(Scale.HAMLET, false).size() != 2) {
            helper.fail("A hamlet does not sell two boats");
        }
        if (!ShipMod.boats(Scale.TOWN, true).contains("drakkar") || ShipMod.boats(Scale.TOWN, false).contains("drakkar")) {
            helper.fail("The cold town boat is wrong");
        }
        if (ShipMod.boats(Scale.EMPIRE, false).size() != 10 || !ShipMod.boats(Scale.EMPIRE, false).contains("ship_of_the_line")) {
            helper.fail("An empire does not sell the biggest boats");
        }
        if (!ShipMod.wood("Desert Oasis").equals("acacia") || !ShipMod.wood("Nowhere").equals("oak")) {
            helper.fail("The boat wood does not follow the village style");
        }
        helper.succeed();
    }

    /** 항구: 판매대 뒤의 배 상인 자리는 비어 있고 그 아래는 바닥이다. 네 회전 모두 같다. */
    @GameTest(template = EMPTY, batch = "worldWharfDesign")
    public static void berthStandsOnTheFloor(GameTestHelper helper) {
        for (int rotation = 0; rotation < 4; rotation++) {
            Villages.Design design = Wharf.design("Plains", rotation);
            Land.Plot plot = new Land.Plot(Wharf.KIND, 0, 0, 0, design.size().width(), design.size().depth(), rotation);
            BlockPos berth = Wharf.berth(plot);
            Map<BlockPos, BlockState> cells = new HashMap<>();
            for (BlockInfo info : design.blocks()) {
                cells.put(info.getPos(), info.getState());
            }
            BlockState floor = cells.get(berth.below());
            if (cells.get(berth) != null && !cells.get(berth).isAir() || cells.get(berth.above()) != null && !cells.get(berth.above()).isAir()) {
                helper.fail("The berth is not empty at rotation " + rotation);
            }
            if (floor == null || floor.isAir()) {
                helper.fail("The berth has no floor at rotation " + rotation);
            }
        }
        helper.succeed();
    }

    /** 항구의 자리와 설정을 저장하고 다시 읽으면 그대로 돌아온다. */
    @GameTest(template = EMPTY, batch = "worldWharfSave")
    public static void wharfKeepsItsPlace(GameTestHelper helper) {
        Land.Plot plot = new Land.Plot(Wharf.KIND, 35, 62, 20, 9, 11, 1);
        plot.level = 1;
        Land.Plot back = WorldData.readPlot(WorldData.writePlot(plot, new CompoundTag()));
        if (!Wharf.KIND.equals(back.kind) || back.x != 35 || back.y != 62 || back.z != 20 || back.width != 9 || back.depth != 11 || back.rotation != 1 || back.level != 1) {
            helper.fail("The wharf plot did not survive saving: " + back.x + "," + back.y + "," + back.z + " rotation " + back.rotation);
        }
        helper.succeed();
    }

    /** 잔교: 땅이 바다 높이와 같으면 널빤지만 깔린다. 땅이 3칸 높으면 앞 세 줄이 계단이다. */
    @GameTest(template = EMPTY, batch = "worldPier")
    public static void pierLaysPlanksAndStairs(GameTestHelper helper) {
        BlockPos start = helper.absolutePos(new BlockPos(8, 2, 2));
        int[] at = WharfPier.at(new int[]{start.getX(), start.getZ(), 0, 1}, start.getY(), start.getY() + 3);
        WharfPier.build(helper.getLevel(), at, null, false);
        int planks = 0;
        int stairs = 0;
        BoundingBox box = WharfPier.box(at);
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (helper.getLevel().getBlockState(pos).is(Blocks.SPRUCE_PLANKS)) {
                planks++;
            } else if (helper.getLevel().getBlockState(pos).is(Blocks.SPRUCE_STAIRS)) {
                stairs++;
            }
        }
        // 앞 세 줄은 계단이라 칸마다 하나씩 15개, 나머지 널빤지는 116 - 15 = 101개다
        if (stairs != 15 || planks != 101) {
            helper.fail("The pier has " + planks + " planks and " + stairs + " stairs");
        }
        helper.succeed();
    }

    /** 배 상인이 파는 물건: 모드가 없으면 바닐라 배가 있다. */
    @GameTest(template = EMPTY, batch = "worldShipWares")
    public static void shipTraderSellsVanillaBoatWithoutMods(GameTestHelper helper) {
        if (!ShipMod.present()) {
            Money.Tender tender = Money.at(helper.getLevel().getServer(), new Land(new UUID(1, 0), "", 0, 0, 1L, Scale.HAMLET));
            if (ShipMod.wares(tender, Scale.HAMLET, false, "Plains").stream().noneMatch(d -> d.gives.is(Items.OAK_BOAT))) {
                helper.fail("The ship trader has no oak boat without the ship mod");
            }
        }
        helper.succeed();
    }

    /** 한국어 이름: 켜면 한글이고 같은 자리의 이름이며, 끄면 영어로 돌아온다. 가문과 성은 같은 표다. 시험이 끝나면 설정을 되돌린다. */
    @GameTest(template = EMPTY, batch = "worldKorean")
    public static void koreanNamesKeepTheirPlace(GameTestHelper helper) {
        boolean before = Names.korean();
        try {
            Names.korean(false);
            String english = Names.person(42L, false, "Ashdown");
            Names.korean(true);
            String korean = Names.person(42L, false, "Ashdown");
            if (korean.chars().anyMatch(c -> c < 128 && Character.isLetter(c)) || !korean.endsWith(" " + KoreanNames.word("dynasty-families", "Ashdown"))) {
                helper.fail("The Korean person name is wrong: " + korean);
            }
            if (Names.place(7L).chars().anyMatch(c -> c < 128 && Character.isLetter(c))) {
                helper.fail("The Korean place name has Latin letters");
            }
            Names.korean(false);
            if (!Names.person(42L, false, "Ashdown").equals(english) || !english.endsWith(" Ashdown")) {
                helper.fail("The English names did not come back");
            }
            CitizenNameFile file = KoreanNames.file(new CitizenNameFile(1, CitizenNameFile.NameOrder.WESTERN, List.of("Alaric"), List.of("Adela"), List.of("Ashdown")));
            if (!file.maleFirstNames.get(0).equals(KoreanNames.word(null, "Alaric")) || file.parts != 1 || file.order != CitizenNameFile.NameOrder.WESTERN
                    || !file.surnames.get(0).equals(KoreanNames.word(null, "Ashdown"))) {
                helper.fail("The citizen name file was not translated the same way");
            }
        } finally {
            Names.korean(before);
        }
        helper.succeed();
    }

    private static boolean work(Object ai, StableCare.State wanted, String doing) {
        for (int i = 0; i < 200; i++) {
            if (ask(ai, "decideWhatToDo") == wanted) {
                for (int j = 0; j < 20; j++) {
                    if (ask(ai, doing) != wanted) {
                        return true;
                    }
                }
                return false;
            }
        }
        return false;
    }

    /** 정착지의 마구간지기: 주인 있는 말은 돌보기만 하고, 새끼를 먹이고, 남는 말을 하루에 한 마리 판다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "worldStable")
    public static void stablemasterCares(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        // 시험장이 청크 경계에 걸치면 옆 청크가 내려가 동물을 찾지 못한다
        int x = s.center().getX() >> 4;
        int z = s.center().getZ() >> 4;
        for (int i = 0; i < 9; i++) {
            s.level().setChunkForced(x + i % 3 - 1, z + i / 3 - 1, true);
        }
        helper.runAfterDelay(20, () -> cares(s));
    }

    private static void cares(Scene s) {
        Horses.Trade before = ModConfig.stableCare();
        ModConfig.setStableCare(Horses.Trade.ALWAYS);
        BlockPos at = s.center().offset(6, 0, 6);
        IBuilding stable = DynastyGameTests.hut(s, at, ModBlocks.blockHutStable.defaultBlockState());
        stable.setCorners(at.offset(-5, -1, -5), at.offset(5, 4, 5));
        ICitizenData keeper = s.citizen("Mara Reed", true);
        stable.getModule(BuildingModules.STABLEMASTER_WORK).assignCitizen(keeper);
        var body = keeper.getEntity().orElseThrow();
        body.moveTo(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
        Object ai = keeper.getJob().generateAI();

        AbstractHorse ours = horse(s, at, 2);
        ours.tameWithName(s.player());
        AbstractHorse wild = horse(s, at, 3);
        s.check(StableCare.kept(ours) && !StableCare.kept(wild), "The wrong horse is kept");

        // 다친 말과 새끼
        ours.setHealth(1);
        s.check(!work(ai, StableCare.State.TEND, "tend"), "Fed a horse without feed");
        body.getInventoryCitizen().insertItem(5, new ItemStack(Items.WHEAT, 32), false);
        s.check(work(ai, StableCare.State.TEND, "tend") && ours.getHealth() > 1, "A hurt horse was not fed");
        ours.setHealth(ours.getMaxHealth());
        wild.setBaby(true);
        int age = wild.getAge();
        s.check(work(ai, StableCare.State.TEND, "tend") && wild.getAge() > age, "A foal was not fed");
        wild.setAge(0);

        // 군마로는 주인 없는 말만 고른다
        body.moveTo(wild.getX(), wild.getY(), wild.getZ());
        for (int i = 0; i < 5 && !wild.isRemoved(); i++) {
            ask(ai, "convertMount");
        }
        s.check(ours.isAlive() && !ours.isRemoved() && !(ours instanceof CavalryHorseEntity), "A horse with an owner became a cavalry mount");
        s.check(wild.isRemoved(), "A wild horse was not trained");

        // 군마가 될 자리가 남았으면 말을 팔지 않고, 없으면 하루에 한 마리만 판다
        AbstractHorse spare = horse(s, at, 3);
        AbstractHorse other = horse(s, at, 2);
        BuildingStable house = (BuildingStable) stable;
        s.check(StableCare.surplus(house, List.of(ours, spare), false) == null && StableCare.surplus(house, List.of(ours, spare), true) == spare, "The wrong horse is for sale");
        spare.setCustomName(Component.literal("Star"));
        s.check(StableCare.surplus(house, List.of(ours, spare), true) == null, "A horse with a name is for sale");
        StableCare.sell(house, body.getInventoryCitizen(), other);
        int gold = 0;
        for (int i = 0; i < body.getInventoryCitizen().getSlots(); i++) {
            ItemStack coins = body.getInventoryCitizen().getStackInSlot(i);
            gold += (int) (coins.getCount() * Money.worth(coins));
        }
        s.check(other.isRemoved() && near(gold, Money.GOLD * Math.max(1, Horses.price(other) / 2)), "The horse was not sold: " + gold);
        spare.setCustomName(null);
        s.check(StableCare.surplus(house, List.of(ours, spare), true) == null, "Sold two horses in one day");
        ModConfig.setStableCare(Horses.Trade.NEVER);
        s.check(!StableCare.kept(ours), "The stablemaster still cares");
        ModConfig.setStableCare(before);
        horses(s).forEach(Entity::discard);
        done(s);
    }

    private static AbstractHorse horse(Scene s, BlockPos at, int dx) {
        AbstractHorse horse = EntityType.HORSE.create(s.level());
        horse.moveTo(at.getX() + dx + 0.5, at.getY(), at.getZ() + 0.5);
        s.level().addFreshEntity(horse);
        return horse;
    }

    private static List<AbstractHorse> horses(Scene s) {
        return s.level().getEntitiesOfClass(AbstractHorse.class, new AABB(s.player().blockPosition()).inflate(24), h -> h.isAlive() && !h.isRemoved());
    }

    /** 사진에 찍힌 시민: 누구인지 사진에 남고, 앞에서 찍은 것만 알아챈다. */
    @GameTest(template = EMPTY, batch = "worldPhotos")
    public static void peopleInPhotos(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        ICitizenData friend = s.citizen("Fay Reed", true);
        helper.runAfterDelay(10, () -> {
            var entity = friend.getEntity().orElseThrow();
            Person person = s.person(friend);
            Bond bond = SocialService.bond(s.data(), SocialService.personOf(s.data(), s.player()), person);
            bond.opinion = 40;
            // 찍어 달라는 날이면 다른 답을 하므로 이번 차례는 들어준 것으로 한다
            bond.photoTurn = Long.MAX_VALUE;
            s.player().setPos(entity.getX(), entity.getY(), entity.getZ() + 4);
            s.player().setYRot(180);
            s.player().setXRot(0);
            Photos.Photo photo = new Photos.Photo(s.player().getUUID(), List.of("minecolonies:citizen"), List.of(), List.of(new Photos.Named("minecolonies:citizen", "Fay Reed")));
            ItemStack stack = new ItemStack(Items.PAPER);
            entity.setYHeadRot(180);
            Portraits.onPhoto(s.player(), stack, photo);
            s.check(Portraits.people(stack).equals(List.of(person.id)), "The photo does not know who it shows");
            s.check(bond.photos == 0 && bond.opinion == 40, "Noticed from behind");
            entity.setYHeadRot(0);
            Portraits.onPhoto(s.player(), stack, photo);
            s.check(bond.photos == 1 && bond.opinion == 41, "A friend did not like the photo: " + bond.photos + " " + bond.opinion);
            // 가까우면 옆눈으로도 보고, 멀면 똑바로 바라볼 때만 본다. 웅크리면 더 가까이 가도 모른다
            entity.setYHeadRot(60);
            s.check(Portraits.notices(s.player(), entity), "Did not notice from the side up close");
            s.player().setPos(entity.getX(), entity.getY(), entity.getZ() + 9);
            s.check(!Portraits.notices(s.player(), entity), "Noticed from the side far away");
            entity.setYHeadRot(0);
            s.check(Portraits.notices(s.player(), entity), "Did not notice while looking at the camera");
            s.player().setPose(net.minecraft.world.entity.Pose.CROUCHING);
            s.check(!Portraits.notices(s.player(), entity), "Noticed someone crouching far away");
            s.player().setPose(net.minecraft.world.entity.Pose.STANDING);
            s.player().setPos(entity.getX(), entity.getY(), entity.getZ() + 4);
            List<Component> lines = new java.util.ArrayList<>();
            Portraits.describe(stack, lines);
            s.check(lines.size() == 1, "The photo tells nothing");
            for (int i = 0; i < 3; i++) {
                Portraits.onPhoto(s.player(), stack, photo);
            }
            s.check(bond.opinion == 43 - 3, "Not tired of photos: " + bond.opinion);
            // 떨어져서 찍었으면 둘러댈 수 있고, 코앞이면 못 한다. 되풀이하면 안 통한다
            RandomGenerator sly = new java.util.Random() {
                @Override
                public double nextDouble() {
                    return 0.5;
                }
            };
            int before = bond.opinion;
            s.player().setPos(entity.getX(), entity.getY(), entity.getZ() + 9);
            Portraits.onPhoto(s.player(), stack, photo);
            s.check(bond.opinion == before - 3 && Portraits.excuse(s.player(), sly) && bond.opinion == before, "The excuse did not help: " + bond.opinion);
            s.check(!Portraits.excuse(s.player(), sly), "Excused twice");
            bond.excuses = 5;
            Portraits.onPhoto(s.player(), stack, photo);
            s.check(Portraits.excuse(s.player(), sly) && bond.opinion == before - 5, "Believed the same excuse forever: " + bond.opinion);
            s.player().setPos(entity.getX(), entity.getY(), entity.getZ() + 2);
            Portraits.onPhoto(s.player(), stack, photo);
            s.check(!Portraits.excuse(s.player(), sly), "Excused a photo taken up close");
            bond.photos = 4;
            Portraits.onPhoto(s.player(), new ItemStack(Items.PAPER), new Photos.Photo(s.player().getUUID(), List.of(), List.of(), List.of()));
            s.check(bond.photos == 4, "Noticed a photo of something else");
            done(s);
        });
    }

    /** Field Guide가 있을 때만 쓴다. */
    private static final class GuideTest {
        static void write(ServerPlayer player, ResourceLocation creature) {
            FieldGuideProgressManager.getInstance().onPlayerJoin(player);
            FieldGuideProgressManager.getInstance().getProgress(player).unlock(player, creature, null, false);
        }
    }

    /** 이 이웃이 그런 것을 바라는 첫 차례. */
    private static long turn(Land land, Predicate<Want> kind) {
        return LongStream.range(0, 2000).filter(i -> kind.test(Want.of(land.seed, 0, i))).findFirst().orElseThrow();
    }

    @GameTest(template = EMPTY, batch = "worldRivals")
    public static void rivalKingsAndMurder(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        FakePlayer rival = FakePlayerFactory.get(s.level(), new GameProfile(UUID.randomUUID(), "Rival"));
        rival.setPos(s.center().getX() + 900, s.center().getY(), s.center().getZ());
        s.level().getChunk(rival.blockPosition());
        IColony other = IColonyManager.getInstance().createColony(s.level(), rival.blockPosition(), rival, "Rivalton", "Medieval Oak");
        s.check(other != null, "No second colony");
        UUID foe = rival.getUUID();
        String row = "player:" + foe;

        // 걸 것이 없으면 신청할 수 없고, 신청만으로는 전쟁이 되지 않는다
        press(s, "world", row, "challenge_land", "");
        s.check(world(s).rivalries.isEmpty(), "Staked land without any");
        press(s, "world", row, "challenge_gold", "");
        Rivalry rivalry = world(s).rivalries.get(0);
        s.check(rivalry.state == Rivalry.State.ASKED && rivalry.attacker.equals(me) && rivalry.defender.equals(foe), "The challenge was not sent");
        press(s, "world", row, "challenge_accept", "");
        s.check(rivalry.state == Rivalry.State.ASKED, "The challenger accepted the own challenge");
        press(s, "world", row, "challenge_withdraw", "");
        s.check(world(s).rivalries.isEmpty(), "The challenge was not withdrawn");

        // 받아들이면 양쪽이 금괴를 내고 싸운다
        press(s, "world", row, "challenge_gold", "");
        rivalry = world(s).rivalries.get(0);
        s.player().getInventory().add(new ItemStack(Items.GOLD_INGOT, 40));
        rival.getInventory().add(new ItemStack(Items.GOLD_INGOT, 40));
        Rivals.begin(rival, s.player(), rivalry);
        s.check(rivalry.state == Rivalry.State.WAR && count(s, Items.GOLD_INGOT) == 8 && rival.getInventory().countItem(Items.GOLD_INGOT) == 8, "The stakes were not paid");
        rivalry.war.score = 50;
        rivalry.peace = foe;
        Rivalry copy = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess()).rivalries.get(0);
        s.check(copy.score(foe) == -50 && copy.state == Rivalry.State.WAR && copy.stake == Rivalry.Stake.GOLD && foe.equals(copy.peace), "The war was not saved");
        for (int i = 0; i < 60 && rivalry.state == Rivalry.State.WAR; i++) {
            rivalry.war.score = Math.max(rivalry.war.score, 80);
            Rivals.battle(s.level().getServer(), rivalry);
        }
        s.check(rivalry.state == Rivalry.State.TRUCE, "The war did not end");
        press(s, "world", row, "challenge_gold", "");
        s.check(world(s).rivalries.size() == 1 && rivalry.state == Rivalry.State.TRUCE, "Challenged during the truce");

        // 땅을 걸면 진 쪽이 다스리던 이웃이 넘어온다
        world(s).rivalries.clear();
        Land mine = land(s, 3000, Scale.HAMLET);
        mine.owner = me;
        Land theirs = land(s, 3600, Scale.TOWN);
        theirs.owner = foe;
        ModConfig.setPlayerKings(false);
        press(s, "world", row, "challenge_land", "");
        ModConfig.setPlayerKings(true);
        s.check(world(s).rivalries.isEmpty(), "Challenged for a neighbor although it is turned off");
        press(s, "world", row, "challenge_land", "");
        int prestige = s.house().prestige;
        Rivals.award(s.level().getServer(), world(s).rivalries.get(0), me);
        s.check(me.equals(theirs.owner) && me.equals(mine.owner) && s.house().prestige == prestige + 40, "The land did not change hands");

        // 암살: 들키면 쫓겨나고, 성공하면 노려진 사람의 삶이 끝난다
        FakePlayer guest = FakePlayerFactory.get(s.level(), new GameProfile(UUID.randomUUID(), "Snake"));
        guest.setPos(s.center().getX(), s.center().getY(), s.center().getZ());
        Person snake = SocialService.personOf(s.data(), guest);
        snake.colony = Citizens.key(s.colony());
        s.data().roles.get(guest.getUUID()).mortal = true;
        s.refused(Realm.act(guest, s.colony(), me, RealmDeed.ASSASSINATE));
        ModConfig.setAssassination(true);
        Component undying = Realm.obstacle(s.data(), s.colony(), guest, me, RealmDeed.ASSASSINATE);
        ModConfig.setAssassination(false);
        s.check(undying != null && !undying.getString().isEmpty(), "An undying king can be assassinated");
        Realm.murder(s.data(), s.colony(), guest, s.player(), false);
        s.check(snake.colony == null && s.data().roles.get(guest.getUUID()).truce > 0, "The caught murderer stayed");
        snake.colony = Citizens.key(s.colony());
        Realm.murder(s.data(), s.colony(), s.player(), guest, true);
        s.check(!snake.alive && s.data().played(guest.getUUID()) != snake, "The victim lives on");

        // 소문은 모르던 이웃을 알려 준다
        Land hidden = land(s, 2000, Scale.TOWN);
        hidden.known = false;
        Random random = new Random(7);
        for (int i = 0; i < 60 && !hidden.known; i++) {
            s.check(!Rumors.pick(s.player(), random).getString().isEmpty(), "An empty rumor");
        }
        s.check(hidden.known, "No rumor told of the hidden neighbor");
        IColonyManager.getInstance().deleteColonyByWorld(other.getID(), false, s.level());
        done(s);
    }

    /** 플레이어끼리 혼인에는 제약이 없다. 이미 혼인했어도 다른 플레이어와 또 혼인할 수 있다. */
    @GameTest(template = EMPTY, batch = "playersMarry")
    public static void playersMarryWithoutRules(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        Person mine = s.data().played(s.player().getUUID());
        // 다른 플레이어와 혼인한다. 이미 혼인했어도 다른 플레이어와 또 혼인할 수 있다
        FakePlayer rival = FakePlayerFactory.get(s.level(), new GameProfile(UUID.randomUUID(), "Tiger"));
        settle(s, rival);
        s.ok(PlayerService.found(rival, "Tiger", true, false));
        Person theirs = s.data().played(rival.getUUID());
        // 청혼만으로는 혼인하지 않는다. 저장해도 남고, 거절하면 없어지며, 청혼한 사람이 대신 받아들일 수 없다
        String tiger = "player:" + rival.getUUID();
        String lion = "player:" + s.player().getUUID();
        // 청혼하려면 계약서가 있어야 한다. 신청하면 신청한 쪽의 계약서가 맡겨지고, 거절하면 돌아온다
        press(s, "world", tiger, "wed_ask", "");
        s.check(world(s).proposals.isEmpty(), "Proposed without a contract");
        for (int i = 0; i < 3; i++) {
            s.player().getInventory().add(new ItemStack(ModItems.CONTRACT.get()));
        }
        press(s, "world", tiger, "wed_ask", "");
        s.check(contracts(s.player()) == 2, "The proposal did not take a contract");
        press(s, "world", tiger, "wed_accept", "");
        s.check(mine.spouses.isEmpty() && theirs.spouses.isEmpty(), "Married without an answer");
        s.check(WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess()).proposals.equals(world(s).proposals) && world(s).proposals.size() == 1, "The proposal was not saved");
        pressAs(rival, "world", lion, "wed_refuse", "");
        s.check(world(s).proposals.isEmpty() && mine.spouses.isEmpty(), "The refusal did not end the proposal");
        // 시험용 플레이어는 접속자 목록에 없으므로 다음 정기 처리 때 돌려받는다
        Signets.tickPlayer(s.level().getServer(), s.player());
        s.check(contracts(s.player()) == 3, "The refusal did not return the contract");
        press(s, "world", tiger, "wed_ask", "");
        press(s, "world", tiger, "wed_withdraw", "");
        Signets.tickPlayer(s.level().getServer(), s.player());
        s.check(world(s).proposals.isEmpty() && contracts(s.player()) == 3, "Taking the proposal back did not return the contract");
        // 상대가 죽으면 청혼이 거두어지고 계약서가 돌아온다
        press(s, "world", tiger, "wed_ask", "");
        theirs.alive = false;
        Signets.tickPlayer(s.level().getServer(), s.player());
        theirs.alive = true;
        s.check(world(s).proposals.isEmpty() && contracts(s.player()) == 3, "A dead proposal kept the contract");
        press(s, "world", tiger, "wed_ask", "");
        // 답하는 사이에 아이가 되었으면 받아들일 수 없다
        theirs.adult = false;
        pressAs(rival, "world", lion, "wed_accept", "");
        s.check(mine.spouses.isEmpty(), "A child accepted a proposal");
        theirs.adult = true;
        pressAs(rival, "world", lion, "wed_accept", "");
        s.check(mine.spouses.contains(theirs.id) && theirs.spouses.contains(mine.id), "Players did not marry");
        Signets.tickPlayer(s.level().getServer(), s.player());
        s.check(contracts(s.player()) == 2, "The marriage did not use up the contract");
        // 중혼: 배우자가 있어도 다른 플레이어와 또 혼인한다
        FakePlayer third = FakePlayerFactory.get(s.level(), new GameProfile(UUID.randomUUID(), "Lynx"));
        settle(s, third);
        s.ok(PlayerService.found(third, "Lynx", false, false));
        Person fourth = s.data().played(third.getUUID());
        press(s, "world", "player:" + third.getUUID(), "wed_ask", "");
        pressAs(third, "world", lion, "wed_accept", "");
        s.check(mine.spouses.contains(fourth.id) && mine.spouses.size() == 2, "A second marriage was refused");
        // 같은 사람과는 다시 혼인하지 않는다
        press(s, "world", tiger, "wed_ask", "");
        s.check(world(s).proposals.isEmpty() && mine.spouses.size() == 2 && theirs.spouses.size() == 1, "Married the same spouse twice");
        // 손님을 내보내 다른 시험에 역할이 남지 않게 한다
        s.ok(Realm.act(s.player(), s.colony(), rival.getUUID(), RealmDeed.BANISH));
        s.ok(Realm.act(s.player(), s.colony(), third.getUUID(), RealmDeed.BANISH));
        done(s);
    }

    /** 손님이 정착 신청을 하고 왕이 받아들여 그 정착지의 사람이 된다. */
    private static void settle(Scene s, FakePlayer guest) {
        guest.setPos(s.center().getX(), s.center().getY(), s.center().getZ());
        s.ok(Realm.act(guest, s.colony(), guest.getUUID(), RealmDeed.SETTLE));
        s.ok(Realm.act(s.player(), s.colony(), guest.getUUID(), RealmDeed.ACCEPT));
    }

    @GameTest(template = EMPTY, batch = "worldVoyage")
    public static void voyagesAndCoronation(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        s.player().getInventory().add(new ItemStack(Items.GOLD_INGOT, 64));
        ICitizenData sailor = DynastyGameTests.gifted(s, "Sindbad Reed", false, 90, 1);
        Person person = s.person(sailor);
        // 원정은 꾸린 팀 전체를 보낸다: 원정대 화면이 고른 팀을 팀 기억에 두고, 팀 줄에서 항해를 고른다
        Trade.TEAMS.computeIfAbsent(s.player().getUUID(), k -> new HashSet<>()).add(person.id);
        press(s, "voyage", Trade.TEAM, "sail_1", "");
        s.check(world(s).voyages.size() == 1 && s.colony().getTravellingManager().isTravelling(sailor.getId()), "Did not set sail");
        s.check(count(s, Items.GOLD_INGOT) == 64 - Voyage.gold(Voyage.Kind.SAIL, 1, 1), "Wrong price");
        Voyage voyage = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess()).voyages.get(0);
        s.check(voyage.equals(world(s).voyages.get(0)), "The voyage was not saved");
        world(s).voyages.clear();
        // 무사히 돌아오는 운을 골라 결과를 정산한다
        for (long seed = 0; ; seed++) {
            Voyage lucky = new Voyage(voyage.id(), voyage.player(), voyage.colony(), voyage.kind(), voyage.reach(), voyage.people(), voyage.start(), voyage.end(), seed);
            List<Voyage.Find> finds = lucky.finds(90);
            if (finds.contains(Voyage.Find.GOLD) && !finds.contains(Voyage.Find.LOST)) {
                long gold = Money.held(s.player());
                Trade.settle(s.player(), s.colony(), lucky);
                s.check(Money.held(s.player()) > gold && !s.colony().getTravellingManager().isTravelling(sailor.getId()), "Did not come home with gold");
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

    /** 다 자란 이웃의 주인은 그 이웃을 정착지로 바꾼다. 사람과 이름과 건물은 남고, 이웃은 장부에서 빠진다. */
    @GameTest(template = EMPTY, batch = "worldColonize")
    public static void aGrownNeighborBecomesAColony(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        UUID me = s.player().getUUID();
        BlockPos at = s.player().blockPosition();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        Land land = land(s, 10, Scale.TOWN);
        land.owner = me;
        land.people = 20;
        Land.Plot hall = new Land.Plot("hall", at.getX() + 3, at.getY() - 1, at.getZ() + 3, 11, 11, 1);
        hall.level = 1;
        land.plots.add(hall);
        BlockPos mine = new BlockPos(hall.x, hall.y + 3, hall.z);
        s.level().setBlockAndUpdate(mine, Blocks.DIAMOND_BLOCK.defaultBlockState());
        String name = land.name;
        String ruler = Lands.meet(s.level().getServer(), land, 0).name;

        // 작은 마을이나 남의 땅이면 정착지가 되지 않는다
        land.scale = Scale.HAMLET;
        press(s, "world", land.id.toString(), "colonize", "");
        s.check(world(s).lands.containsKey(land.id), "A hamlet became a colony");
        land.scale = Scale.TOWN;

        press(s, "world", land.id.toString(), "colonize", "");
        IColony made = IColonyManager.getInstance().getColonies(s.level()).stream().filter(c -> c.getName().equals(name)).findFirst().orElse(null);
        s.check(made != null, "No colony was made");
        s.check(!world(s).lands.containsKey(land.id) && world(s).turned.contains(land.id), "The town was not taken off the map");
        s.check(made.getServerBuildingManager().getBuildings().values().stream().anyMatch(b -> b.getBuildingLevel() == 1 && b.isBuilt()), "The hall was not registered at its level");
        made.getServerBuildingManager().getBuildings().values().forEach(b -> {
            BlockPos corner = b.getCorners().getA();
            BlockPos other = b.getCorners().getB();
            s.check(Math.min(corner.getX(), other.getX()) == hall.x && Math.min(corner.getZ(), other.getZ()) == hall.z, "The hall lies at " + corner + " and " + other + ", not at " + hall.x + " " + hall.z);
        });
        s.check(s.level().getBlockState(mine).is(Blocks.DIAMOND_BLOCK), "A block of the player was replaced");
        s.check(made.getCitizenManager().getCitizens().stream().anyMatch(c -> c.getName().equals(ruler)), "The ruler did not come along");
        // 만든 정착지를 지워 다음 시험에 남지 않게 한다
        IColonyManager.getInstance().deleteColonyByWorld(made.getID(), false, s.level());
        done(s);
    }

    /** 정착지 없이 사는 사람과 그 집은 저장하고 다시 읽어도 같다. */
    @GameTest(template = EMPTY, batch = "lodgersSurviveSaving")
    public static void lodgersSurviveSaving(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        UUID me = s.player().getUUID();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        WorldData world = world(s);
        Person wife = s.data().state.addWild(UUID.randomUUID(), "Nia", true, false, Heredity.wild(new Random(3), 20));
        Spot origin = new Spot(s.level().dimension().location().toString(), s.center());
        Lodger lodger = new Lodger(wife.id, UUID.randomUUID(), me, origin, origin, "farmer");
        lodger.mode = Lodger.WAIT;
        lodger.wait = origin;
        world.lodgers.put(wife.id, lodger);
        world.hearths.put(me, origin);
        WorldData again = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess());
        Lodger back = again.lodgers.get(wife.id);
        s.check(back != null && me.equals(back.keeper) && back.mode == Lodger.WAIT && origin.equals(back.home) && origin.equals(back.origin)
                && origin.equals(back.wait) && "farmer".equals(back.job), "A lodger was not read back as it was saved");
        s.check(origin.equals(again.hearths.get(me)), "The home of the player was not read back");
        world.lodgers.remove(wife.id);
        world.hearths.remove(me);
        world.setDirty();
        done(s);
    }

    /** 정착지 없는 이웃은 플레이어와 혼인해 집을 옮긴다. 아이에게는 구애와 혼인과 아이 갖기가 나오지 않고, 억지로 해도 아무 일도 없다. */
    @GameTest(template = EMPTY, batch = "aVillagerMarriesWithoutAColony")
    public static void aVillagerMarriesWithoutAColony(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        UUID me = s.player().getUUID();
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        Land land = land(s, 10, Scale.TOWN);
        land.owner = me;
        Townsman townsman = ModEntities.TOWNSMAN.get().create(s.level());
        s.check(townsman != null, "No villager was made");
        townsman.moveTo(s.center().getX() + 2.5, s.center().getY(), s.center().getZ() + 2.5, 0, 0);
        townsman.employ(land.id, 2, Folk.FARMER);
        s.level().addFreshEntity(townsman);
        Person person = Lands.meet(server, land, 2);
        WorldData world = world(s);

        Households.wed(s.player(), land, townsman, person);
        Lodger lodger = world.lodgers.get(person.id);
        s.check(lodger != null && me.equals(lodger.keeper), "The villager did not move in with the player");
        s.check(person.colony == null && !townsman.isAlive(), "The villager still belongs to a colony or still stands on the street");

        // 아이는 구애, 혼인, 키스, 아이 갖기 대상이 아니다
        Person kid = Lands.meet(server, land, 3);
        kid.adult = false;
        Lodger child = new Lodger(kid.id, land.id, me, lodger.home, lodger.origin, "farmer");
        world.lodgers.put(kid.id, child);
        DynastyData data = DynastyData.get(server);
        int pregnancies = data.pregnancies.size();
        s.check(Households.acts(s.player(), child).stream().noneMatch(a -> a.why() == null
                && List.of(Deed.FLIRT.key(), Deed.PROPOSE.key(), Deed.KISS.key(), Deed.CHILD.key()).contains(a.key())), "A child is offered courtship");
        s.check(Households.act(s.player(), land, null, child, Deed.PROPOSE.key()) == null && kid.partner == null, "A child married");
        s.check(Households.act(s.player(), land, null, child, Deed.CHILD.key()) == null && data.pregnancies.size() == pregnancies, "A child became pregnant");
        s.check(Households.act(s.player(), land, null, child, Deed.KISS.key()) == null, "A child was kissed");
        done(s);
    }

    /** 수장은 인장을 꾸민다. 저장하고 다시 읽어도 같다. */
    @GameTest(template = EMPTY, batch = "worldSignet")
    public static void rulerDecoratesTheSignet(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        String key = Signets.groupOf(s.colony());
        s.check(Signets.isHead(server, s.player(), key), "The founder is not the ruler of the colony");
        Seal wild = Signets.seal(server, key);
        s.check(wild.equals(Signets.seal(server, key)) && !wild.layers().isEmpty(), "The default seal changes");

        Seal mine = new Seal(3, List.of(new Seal.Layer("tower", 14), new Seal.Layer("border", 0)));
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "seal_save");
        tag.putString("key", key);
        tag.put("seal", Seals.write(mine, new CompoundTag()));
        Views.receive(s.player(), tag);
        s.check(Signets.seal(server, key).equals(mine), "The ruler's seal was not saved");

        WorldData copy = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess());
        s.check(copy.seals.get(key).seal.equals(mine), "The seal did not survive a save");
        done(s);
    }

    /** 수장이 아닌 사람의 저장은 무시된다. */
    @GameTest(template = EMPTY, batch = "worldSignet")
    public static void strangerCannotChangeTheSignet(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        Land land = land(s, 900, Scale.TOWN);
        land.owner = UUID.randomUUID();
        String key = Signets.groupOf(land);
        Seal before = Signets.seal(server, key);
        s.check(!Signets.isHead(server, s.player(), key), "A stranger is the ruler");

        CompoundTag tag = new CompoundTag();
        tag.putString("type", "seal_save");
        tag.putString("key", key);
        tag.put("seal", Seals.write(new Seal(14, List.of(new Seal.Layer("cross", 0))), new CompoundTag()));
        Views.receive(s.player(), tag);
        s.check(Signets.seal(server, key).equals(before), "A stranger changed the seal");
        done(s);
    }

    /** 꾸미지 않은 집단의 기본 무늬는 늘 같고, 저장하고 다시 읽어도 같다. */
    @GameTest(template = EMPTY, batch = "worldSignet")
    public static void defaultSealIsAlwaysTheSame(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        Land land = land(s, 900, Scale.TOWN);
        String key = Signets.groupOf(land);
        Seal first = Signets.seal(server, key);
        s.check(first.equals(Seal.wild(land.seed)), "The default seal is not the one from the seed");
        WorldData copy = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess());
        s.check(copy.seals.get(key) == null || copy.seals.get(key).seal == null, "The default seal was written as decorated");
        s.check(Seal.wild(land.seed).equals(first), "The default seal changed after a reload");
        done(s);
    }

    /** 이웃이 정착지로 바뀌어도 무늬는 그대로다. 기본 무늬였어도 굳혀서 옮긴다. */
    @GameTest(template = EMPTY, batch = "worldSignet")
    public static void sealFollowsAGrownNeighbor(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        UUID me = s.player().getUUID();
        BlockPos at = s.player().blockPosition();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        Land land = land(s, 10, Scale.TOWN);
        land.owner = me;
        land.people = 20;
        Land.Plot hall = new Land.Plot("hall", at.getX() + 3, at.getY() - 1, at.getZ() + 3, 11, 11, 1);
        hall.level = 1;
        land.plots.add(hall);
        String name = land.name;
        Lands.meet(server, land, 0);
        Seal before = Signets.seal(server, Signets.groupOf(land));

        press(s, "world", land.id.toString(), "colonize", "");
        IColony made = IColonyManager.getInstance().getColonies(s.level()).stream().filter(c -> c.getName().equals(name)).findFirst().orElse(null);
        s.check(made != null, "No colony was made");
        s.check(Signets.seal(server, Signets.groupOf(made)).equals(before), "The seal changed when the neighbor became a colony");
        IColonyManager.getInstance().deleteColonyByWorld(made.getID(), false, s.level());
        done(s);
    }

    /** 수장은 정착지의 인장을 한 개만 받는다. 두 번 살펴도 늘지 않는다. */
    @GameTest(template = EMPTY, batch = "worldSignet")
    public static void rulerGetsOneSignet(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        String key = Signets.groupOf(s.colony());
        for (int i = 0; i < 2; i++) {
            Signets.sync(server);
            Signets.tickPlayer(server, s.player());
        }
        s.check(signetsOf(s.player(), key).size() == 1, "The ruler did not get exactly one signet");
        done(s);
    }

    /** 다시 새기면 앞의 인장은 지난 인장이 되고, 새 인장은 지난 것이 아니다. */
    @GameTest(template = EMPTY, batch = "worldSignet")
    public static void reengravingMakesTheOldSignetPast(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        String key = Signets.groupOf(s.colony());
        Signets.sync(server);
        Signets.tickPlayer(server, s.player());
        ItemStack old = signetsOf(s.player(), key).get(0);
        s.check(Signets.reengrave(s.player(), key) != null, "The ruler could not engrave again");
        List<ItemStack> all = signetsOf(s.player(), key);
        s.check(all.size() == 2, "Engraving again did not give a second signet");
        s.check(SignetItem.read(old).past(), "The old signet is not past");
        ItemStack fresh = all.get(0) == old ? all.get(1) : all.get(0);
        s.check(!SignetItem.read(fresh).past(), "The new signet is marked past");
        done(s);
    }

    /** 수장이 바뀌면 앞의 인장은 지난 인장이 되고, 새 수장이 새 인장을 받는다. */
    @GameTest(template = EMPTY, batch = "worldSignet")
    public static void rulerChangeMakesTheOldSignetPast(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        String key = Signets.groupOf(s.colony());
        Signets.sync(server);
        Signets.tickPlayer(server, s.player());
        ItemStack old = signetsOf(s.player(), key).get(0);
        // 다른 사람이 가진 것처럼 바꾼 뒤 살펴보면 수장이 다시 가진 것으로 기록된다
        WorldData.get(server).seals.get(key).holder = UUID.randomUUID();
        Signets.sync(server);
        Signets.tickPlayer(server, s.player());
        s.check(SignetItem.read(old).past(), "The old signet is not past after the ruler changed");
        s.check(signetsOf(s.player(), key).size() == 2, "The new ruler did not get a new signet");
        done(s);
    }

    /** 무늬를 바꾸면 가진 인장의 무늬도 바뀐다. */
    @GameTest(template = EMPTY, batch = "worldSignet")
    public static void decoratingChangesTheHeldSignet(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        String key = Signets.groupOf(s.colony());
        Signets.sync(server);
        Signets.tickPlayer(server, s.player());
        Seal mine = new Seal(5, List.of(new Seal.Layer("tower", 14)));
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "seal_save");
        tag.putString("key", key);
        tag.put("seal", Seals.write(mine, new CompoundTag()));
        Views.receive(s.player(), tag);
        s.check(SignetItem.read(signetsOf(s.player(), key).get(0)).seal().equals(mine), "The held signet kept the old seal");
        done(s);
    }

    /** 죽으면 지금의 인장은 떨어지지 않고, 되살아나면 한 개만 돌아온다. */
    @GameTest(template = EMPTY, batch = "worldSignet")
    public static void deathKeepsOneSignet(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        String key = Signets.groupOf(s.colony());
        Signets.sync(server);
        Signets.tickPlayer(server, s.player());
        ItemStack stack = signetsOf(s.player(), key).get(0).copy();
        s.player().getInventory().items.replaceAll(x -> ItemStack.EMPTY);
        List<ItemEntity> drops = new ArrayList<>();
        drops.add(new ItemEntity(s.level(), s.center().getX(), s.center().getY(), s.center().getZ(), stack));
        Signets.keepForDeath(s.player(), drops);
        s.check(drops.isEmpty(), "The signet fell on the ground when the ruler died");
        Signets.returnAfterDeath(s.player());
        s.check(signetsOf(s.player(), key).size() == 1, "The ruler did not get exactly one signet back");
        done(s);
    }

    private static List<ItemStack> signetsOf(ServerPlayer player, String key) {
        List<ItemStack> found = new ArrayList<>();
        for (ItemStack stack : player.getInventory().items) {
            if (SignetItem.is(stack) && SignetItem.read(stack).key().equals(key)) {
                found.add(stack);
            }
        }
        return found;
    }

    /** 조약을 맺으면 받는 사람의 조약서에 두 집단의 무늬가 있다. */
    @GameTest(template = EMPTY, batch = "worldTreaty")
    public static void treatyShowsBothSeals(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        Land land = land(s, 10, Scale.TOWN);
        String keyA = Signets.groupOf(s.colony());
        String keyB = Signets.groupOf(land);
        Treaties.sign(server, Treaties.Kind.PEACE, keyA, keyB);
        // 시험용 플레이어는 접속자 목록에 없어 조약서가 남았다가 건네진다
        Signets.tickPlayer(server, s.player());
        List<ItemStack> papers = treatiesOf(s.player());
        s.check(papers.size() == 1, "The treaty was not given once");
        TreatyItem.Data data = TreatyItem.read(papers.get(0));
        s.check(data.sealA().equals(Signets.seal(server, keyA)) && data.sealB().equals(Signets.seal(server, keyB)), "The treaty lost a seal");
        done(s);
    }

    /** 깨진 조약은 조약서에 깨진 것으로 적힌다. */
    @GameTest(template = EMPTY, batch = "worldTreaty")
    public static void brokenTreatyIsMarked(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        Land land = land(s, 10, Scale.TOWN);
        String keyA = Signets.groupOf(s.colony());
        String keyB = Signets.groupOf(land);
        Treaties.sign(server, Treaties.Kind.PEACE, keyA, keyB);
        // 시험용 플레이어는 접속자 목록에 없어 조약서가 남았다가 건네진다
        Signets.tickPlayer(server, s.player());
        ItemStack paper = treatiesOf(s.player()).get(0);
        s.check(!TreatyItem.read(paper).broken(), "A living treaty is marked broken");
        Treaties.breakOff(server, Treaties.Kind.PEACE, keyA, keyB);
        Treaties.refresh(server, s.player());
        s.check(TreatyItem.read(paper).broken(), "The broken treaty is not marked");
        done(s);
    }

    /** 무늬를 바꿔도 앞선 조약서의 무늬는 그대로다. */
    @GameTest(template = EMPTY, batch = "worldTreaty")
    public static void decorationKeepsTheOldTreatySeal(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        Land land = land(s, 10, Scale.TOWN);
        String keyA = Signets.groupOf(s.colony());
        String keyB = Signets.groupOf(land);
        Treaties.sign(server, Treaties.Kind.PEACE, keyA, keyB);
        // 시험용 플레이어는 접속자 목록에 없어 조약서가 남았다가 건네진다
        Signets.tickPlayer(server, s.player());
        Seal before = TreatyItem.read(treatiesOf(s.player()).get(0)).sealA();
        Seal mine = new Seal(9, List.of(new Seal.Layer("tower", 0)));
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "seal_save");
        tag.putString("key", keyA);
        tag.put("seal", Seals.write(mine, new CompoundTag()));
        Views.receive(s.player(), tag);
        s.check(Signets.seal(server, keyA).equals(mine), "The seal was not decorated");
        s.check(TreatyItem.read(treatiesOf(s.player()).get(0)).sealA().equals(before), "The old treaty changed with the seal");
        done(s);
    }

    /** 봉한 편지는 책의 내용을 잃지 않고, 책은 편지 한 장이 된다. */
    @GameTest(template = EMPTY, batch = "worldTreaty")
    public static void sealedLetterKeepsTheBook(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        String key = Signets.groupOf(s.colony());
        Signets.sync(server);
        Signets.tickPlayer(server, s.player());
        ItemStack signet = signetsOf(s.player(), key).get(0);
        ItemStack book = writtenBook();
        s.check(SealedLetterItem.seal(s.player(), signet, book) == null, "A current signet did not seal the letter");
        s.check(book.isEmpty(), "The book was not used up");
        ItemStack letter = null;
        for (ItemStack stack : s.player().getInventory().items) {
            if (SealedLetterItem.is(stack)) {
                letter = stack;
            }
        }
        s.check(letter != null, "No sealed letter was given");
        ItemStack inside = SealedLetterItem.book(letter, s.level().registryAccess());
        s.check("Dear neighbor".equals(StackData.getText(inside, "title")), "The letter lost the book");
        done(s);
    }

    /** 지난 인장으로는 봉하지 못하고, 책도 줄지 않는다. */
    @GameTest(template = EMPTY, batch = "worldTreaty")
    public static void pastSignetCannotSeal(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        String key = Signets.groupOf(s.colony());
        Signets.sync(server);
        Signets.tickPlayer(server, s.player());
        ItemStack old = signetsOf(s.player(), key).get(0);
        s.check(Signets.reengrave(s.player(), key) != null, "The ruler could not engrave again");
        ItemStack book = writtenBook();
        s.check(SealedLetterItem.seal(s.player(), old, book) != null, "A past signet sealed a letter");
        s.check(book.getCount() == 1, "The book was used up by a past signet");
        done(s);
    }

    /** 정보 묶음에는 사람이 속한 집단의 무늬가 있다. */
    @GameTest(template = EMPTY, batch = "worldTreaty")
    public static void infoCarriesTheRealmSeal(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        Person person = DynastyData.get(server).played(s.player().getUUID());
        ListTag seals = Signets.seals(server, person);
        s.check(seals.size() == 1, "The person's info has no realm seal");
        s.check(seals.getCompound(0).getString("key").equals(Signets.groupOf(person)), "The first seal is not the person's realm");
        done(s);
    }

    private static List<ItemStack> treatiesOf(ServerPlayer player) {
        List<ItemStack> found = new ArrayList<>();
        for (ItemStack stack : player.getInventory().items) {
            if (TreatyItem.is(stack)) {
                found.add(stack);
            }
        }
        return found;
    }

    private static ItemStack writtenBook() {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        StackData.setText(book, "title", "Dear neighbor");
        StackData.setText(book, "author", "Lion");
        book.setCount(1);
        return book;
    }

    /** 접속하지 않은 수장의 조약서는 남았다가 접속할 때 건네진다. */
    @GameTest(template = EMPTY, batch = "worldTreaty")
    public static void papersWaitForTheHead(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        Land land = land(s, 10, Scale.TOWN);
        ItemStack paper = TreatyItem.make(server, UUID.randomUUID(), Treaties.Kind.PEACE, Signets.groupOf(s.colony()), Signets.groupOf(land));
        Person person = DynastyData.get(server).played(s.player().getUUID());
        world(s).papers.add(new WorldData.DuePaper(person.id, StackData.save(s.level().registryAccess(), paper)));
        Signets.tickPlayer(server, s.player());
        s.check(treatiesOf(s.player()).size() == 1, "The waiting treaty was not given on login");
        s.check(world(s).papers.isEmpty(), "The paper stayed after it was given");
        done(s);
    }

    /** 열쇠가 null이면 조약도, 깨짐도 없고 오류도 없다. */
    @GameTest(template = EMPTY, batch = "worldTreaty")
    public static void nullKeysDoNothing(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        int before = world(s).treaties.size();
        Treaties.sign(server, Treaties.Kind.PEACE, null, Signets.groupOf(s.colony()));
        Treaties.sign(server, Treaties.Kind.PEACE, null, null);
        Treaties.breakOff(server, Treaties.Kind.PEACE, null, null);
        s.check(world(s).treaties.size() == before, "A null key made or broke a treaty");
        done(s);
    }

    /** 이름을 올린 모험가의 인장 목록은 정착지 다음에 길드가 온다. */
    @GameTest(template = EMPTY, batch = "worldTreaty")
    public static void adventurerSealEndsWithTheGuild(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        world(s).adventurers.computeIfAbsent(s.player().getUUID(), k -> new Adventurer()).since = 0;
        ListTag seals = Signets.seals(server, DynastyData.get(server).played(s.player().getUUID()));
        s.check(seals.size() == 2 && seals.getCompound(1).getString("key").equals(Signets.GUILD), "The guild seal did not come last");
        done(s);
    }

    /** 조약과 건넬 몫은 저장하고 다시 불러와도 남는다. */
    @GameTest(template = EMPTY, batch = "worldTreaty")
    public static void treatiesAndPapersSurviveASave(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        MinecraftServer server = s.level().getServer();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        Land land = land(s, 10, Scale.TOWN);
        Treaties.sign(server, Treaties.Kind.TRADE, Signets.groupOf(s.colony()), Signets.groupOf(land));
        ItemStack paper = TreatyItem.make(server, UUID.randomUUID(), Treaties.Kind.MARRIAGE, Signets.groupOf(s.colony()), Signets.groupOf(land));
        world(s).papers.add(new WorldData.DuePaper(UUID.randomUUID(), StackData.save(s.level().registryAccess(), paper)));
        WorldData copy = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess());
        s.check(copy.treaties.equals(world(s).treaties) && !copy.treaties.isEmpty(), "The living treaties did not survive a save");
        s.check(copy.papers.equals(world(s).papers) && !copy.papers.isEmpty(), "The waiting papers did not survive a save");
        done(s);
    }

    /** 연대기의 글마다 아이콘이 있다. 비밀 라이벌의 글만 아이콘이 없다. */
    @GameTest(template = EMPTY, batch = "worldStory")
    public static void everyStoryHasAnIconExceptTheSecretRival(GameTestHelper helper) {
        Pattern key = Pattern.compile("\"story\\.colonydynasty\\.([a-z_]+)\"");
        Set<String> keys = new HashSet<>();
        try (InputStream in = WorldGameTests.class.getResourceAsStream("/assets/colonydynasty/lang/ko_kr.json")) {
            if (in == null) {
                helper.fail("The Korean language file is missing");
            }
            Matcher found = key.matcher(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            while (found.find()) {
                keys.add(found.group(1));
            }
        } catch (IOException e) {
            helper.fail("The Korean language file could not be read");
        }
        if (keys.isEmpty()) {
            helper.fail("The language file has no story lines");
        }
        for (String name : keys) {
            Item icon = Stories.icon(new Story(0, name, "", List.of()));
            if (name.equals("secret_rival") ? icon != null : icon == null) {
                helper.fail("The story " + name + " has the wrong icon: " + icon);
            }
        }
        helper.succeed();
    }

    /** 시험장 안에 놓는 우리 병사. 싸움에 넣고 몸을 세운다. 정착지의 전투원이 아니라 시험용 칸이다. */
    private static Trooper placed(Scene s, Battle battle, UUID lord, Battle.Role role, BlockPos at) {
        ICitizenData citizen = guard(s, "Troop " + battle.troops.size(), false);
        Battle.Troop troop = new Battle.Troop(Citizens.key(s.colony()), citizen.getId(), s.person(citizen).id, citizen.getName(), 20, 20);
        troop.role = role;
        troop.state = Battle.State.OUT;
        battle.troops.add(troop);
        Trooper trooper = ModEntities.TROOPER.get().create(s.level());
        s.check(trooper != null, "No trooper");
        trooper.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        trooper.enlist(lord, battle, troop);
        trooper.prepare(role);
        s.level().addFreshEntity(trooper);
        return trooper;
    }

    /** 시험장 안에서 여는 야전 싸움. 싸움은 바로 준비가 끝난 상태이고 적은 아직 없다. */
    /** 플레이어를 어느 정착지에도 들지 않는 들판에 둔다. 앞선 시험의 정착지가 남아 있어도 피한다. */
    private static void afield(Scene s) {
        for (int i = 0; i < 40; i++) {
            BlockPos at = s.center().offset(250, 0, i % 2 == 0 ? i * 20 : -i * 20);
            if (Citizens.at(s.level(), at) == null) {
                s.player().setPos(at.getX(), at.getY(), at.getZ());
                return;
            }
        }
        throw new IllegalStateException("No open field");
    }

    private static Battle field(Scene s, War war) {
        Battle battle = new Battle(Battle.Kind.FIELD, s.level().dimension().location().toString(), s.player().blockPosition().getX(), s.player().blockPosition().getY(), s.player().blockPosition().getZ(), 5);
        battle.phase = Battle.Phase.FIGHT;
        battle.ticks = 0;
        battle.reserve = 5;
        war.battle = battle;
        return battle;
    }

    /** 몸 없이 만든 경비병. 건물이 없어도 직업만 맡는다. */
    private static ICitizenData guard(Scene s, String name, boolean child) {
        ICitizenData citizen = Citizens.create(s.colony(), name, false, child, null);
        citizen.setJob(new JobKnight(citizen));
        return citizen;
    }

    /** 싸움터에 나가는 병사: 경비병 둘이 모두 나가고 아이는 나가지 않는다. 이기면 돌아온다. */
    @GameTest(template = EMPTY, batch = "worldBattle", timeoutTicks = 400)
    public static void battleSendsOneGuardAndBringsThemBack(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        ICitizenData first = guard(s, "Guard One", false);
        ICitizenData second = guard(s, "Guard Two", false);
        ICitizenData child = guard(s, "Young Guard", true);
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        // 정착지에서 떨어진 들판에서 싸운다
        afield(s);
        s.ok(Battles.begin(s.player(), enemy, Battle.Kind.FIELD));
        War war = enemy.relation(me).war;
        s.check(war != null && war.battle != null, "The field battle did not start");
        IColony colony = s.colony();
        int sent = (colony.getTravellingManager().isTravelling(first.getId()) ? 1 : 0) + (colony.getTravellingManager().isTravelling(second.getId()) ? 1 : 0);
        s.check(sent == 2 && !colony.getTravellingManager().isTravelling(child.getId()), "Wrong guards went out: " + sent);
        s.check(war.battle.troops.size() == 2, "Not every guard went out");
        // 저장하고 읽어도 싸움이 이어진다
        WorldData copy = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess());
        Battle saved = copy.lands.get(enemy.id).relation(me).war.battle;
        s.check(saved != null && saved.troops.size() == 2 && saved.start == war.battle.start && saved.phase == war.battle.phase, "The battle was not saved");
        // 준비가 끝나고 적을 다 쓰러뜨리면 이긴다
        for (int i = 0; i < 130; i++) {
            Battles.step(s.player(), enemy, war);
        }
        s.check(war.battle != null && war.battle.phase == Battle.Phase.FIGHT, "The muster did not end");
        war.battle.reserve = 0;
        war.battle.out = 0;
        Battles.step(s.player(), enemy, war);
        s.check(war.battle == null && war.score > 0, "The field was not won: " + war.score);
        s.check(!colony.getTravellingManager().isTravelling(first.getId()) && !colony.getTravellingManager().isTravelling(second.getId()), "The guard did not come home");
        done(s);
    }

    /** 포로 명부는 저장하고 읽어도 남는다. */
    @GameTest(template = EMPTY, batch = "worldBattle", timeoutTicks = 100)
    public static void captivesSurviveSaveAndLoad(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        UUID me = s.player().getUUID();
        WorldData data = world(s);
        data.captives.add(new Captive(UUID.randomUUID(), "Enemy Guard", null, false, me, 3L, false));
        data.captives.add(new Captive(UUID.randomUUID(), "Enemy Lord", UUID.randomUUID(), true, me, 4L, true));
        WorldData copy = WorldData.load(data.save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess());
        s.check(copy.captives.size() == 2, "Captives were not saved");
        Captive guard = copy.captives.get(0);
        s.check(guard.name().equals("Enemy Guard") && guard.person() == null && guard.captor().equals(me) && !guard.ruler(), "Guard was changed");
        Captive lord = copy.captives.get(1);
        s.check(lord.ruler() && lord.female() && lord.day() == 4L && lord.person() != null, "Ruler was changed");
        data.captives.clear();
        done(s);
    }

    /** 부상자는 사흘 동안 부르지 못하고, 병사가 없어도 플레이어가 서 있으면 지지 않으며, 후퇴는 진 것이다. */
    @GameTest(template = EMPTY, batch = "worldBattle", timeoutTicks = 400)
    public static void battleWoundedWaitAndRetreatLoses(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        ICitizenData guard = guard(s, "Hurt Guard", false);
        UUID person = s.person(guard).id;
        long today = Stories.day(s.level().getServer());
        world(s).wounded.put(person, today + 3);
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        afield(s);
        s.ok(Battles.begin(s.player(), enemy, Battle.Kind.FIELD));
        War war = enemy.relation(me).war;
        Battle battle = war.battle;
        s.check(battle.troops.isEmpty() && !s.colony().getTravellingManager().isTravelling(guard.getId()), "A wounded guard went out");
        for (int i = 0; i < 40; i++) {
            Battles.step(s.player(), enemy, war);
        }
        s.check(enemy.relation(me).war == war && war.battle == battle, "Lost while the player stood alone");
        // 후퇴는 진 것이다. 싸움은 끝나고 점수는 절반만 깎인다
        battle.order = Battle.Order.RETREAT;
        Battles.step(s.player(), enemy, war);
        s.check(war.battle == null && war.score == -17, "The retreat was not a half loss: " + war.score);
        // 사흘이 지나면 다시 부를 수 있다
        world(s).wounded.put(person, today);
        s.ok(Battles.begin(s.player(), enemy, Battle.Kind.FIELD));
        s.check(war.battle.troops.size() == 1, "The healed guard could not go out");
        done(s);
    }

    /** 병역은 기본이 징집제라서 어른 남성만 부른다. 총동원제는 여자도 부르고, 바꾼 뒤 사흘 동안은 다시 바꾸지 못한다. 아이는 어느 제도에서도 나오지 않는다. */
    @GameTest(template = EMPTY, batch = "policyCallsAdultMen", timeoutTicks = 400)
    public static void conscriptionDecidesWhoIsCalled(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        var server = s.level().getServer();
        int[] base = Battles.muster(server, me);
        Citizens.create(s.colony(), "Levy Man", false, false, null);
        Citizens.create(s.colony(), "Levy Woman", true, false, null);
        Citizens.create(s.colony(), "Levy Boy", false, true, null);
        int[] levy = Battles.muster(server, me);
        s.check(world(s).policy(me).conscription() == Conscription.LEVY, "The default conscription is not the levy");
        s.check(levy[1] == base[1] + 1 && levy[0] == base[0] && levy[2] == base[2], "The levy called a woman or a child: " + Arrays.toString(levy));
        pressAs(s.player(), "law", "", "conscript_universal", "");
        s.check(world(s).policy(me).conscription() == Conscription.UNIVERSAL, "Total mobilization was not chosen");
        int[] total = Battles.muster(server, me);
        s.check(total[1] == levy[1] + 1, "Total mobilization did not call the woman: " + Arrays.toString(total));
        pressAs(s.player(), "law", "", "conscript_guards", "");
        s.check(world(s).policy(me).conscription() == Conscription.UNIVERSAL, "The conscription changed within three days");
        world(s).policies.put(me, world(s).policy(me).withConscription(Conscription.UNIVERSAL, Stories.day(server) - 3));
        pressAs(s.player(), "law", "", "conscript_guards", "");
        s.check(world(s).policy(me).conscription() == Conscription.GUARDS, "The guards only was not chosen");
        int[] guards = Battles.muster(server, me);
        s.check(guards[1] == 0 && guards[2] == 0, "The guards only called a civilian: " + Arrays.toString(guards));
        done(s);
    }

    /** 모병제는 연구 없이 고를 수 없고, 세금 장부 없이는 가볍거나 무거운 세금을 고를 수 없다. 돈이 없어도 싸움은 열리고, 돈을 못 받은 지원병이 표시된다. */
    @GameTest(template = EMPTY, batch = "policyVolunteersFight", timeoutTicks = 400)
    public static void volunteersNeedResearchAndFightWithoutGold(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        var server = s.level().getServer();
        pressAs(s.player(), "law", "", "conscript_volunteer", "");
        s.check(world(s).policy(me).conscription() == Conscription.LEVY, "Volunteers were chosen without the research");
        pressAs(s.player(), "law", "", "tax_low", "");
        s.check(world(s).policy(me).tax() == Levy.NORMAL, "Light taxes were chosen without the ledgers");
        for (int i = 0; i < 60; i++) {
            Citizens.create(s.colony(), "Volunteer " + i, i % 2 == 0, false, null);
        }
        // 연구는 시험에서 줄 수 없으므로 모병제를 직접 정한다
        world(s).policies.put(me, world(s).policy(me).withConscription(Conscription.VOLUNTEER, -10));
        int volunteers = Battles.muster(server, me)[2];
        s.check(volunteers > 0, "No adult stepped forward");
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        afield(s);
        int paid = Math.min(volunteers, CourtService.gold(s.player()) * 4);
        s.ok(Battles.begin(s.player(), enemy, Battle.Kind.FIELD));
        War war = enemy.relation(me).war;
        s.check(war != null && war.battle != null, "The battle did not open without gold");
        long in = war.battle.troops.stream().filter(troop -> troop.origin == Battle.Origin.VOLUNTEER).count();
        long unpaid = war.battle.troops.stream().filter(troop -> troop.origin == Battle.Origin.VOLUNTEER && troop.unpaid).count();
        s.check(in > 0 && unpaid == in - Math.min(in, paid), "The unpaid volunteers were not marked: " + unpaid + " of " + in);
        done(s);
    }

    /** 징집된 사람은 행복이 떨어지고, 총동원제면 더 떨어진다. 사흘이 지나면 원래대로 돌아온다. */
    @GameTest(template = EMPTY, batch = "policyDraftMood", timeoutTicks = 200)
    public static void draftedPeopleAreUnhappyForThreeDays(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        ICitizenData citizen = Citizens.create(s.colony(), "Drafted", false, false, null);
        UUID person = s.person(citizen).id;
        long today = Stories.day(s.level().getServer());
        double calm = Skills.mood(citizen, 5);
        world(s).drafted.put(person, new Policy.Draft(today + 3, false));
        double levied = Skills.mood(citizen, 5);
        s.check(levied < calm, "Drafting did not lower the mood");
        world(s).drafted.put(person, new Policy.Draft(today + 3, true));
        s.check(Skills.mood(citizen, 5) < levied, "Total mobilization did not lower the mood more");
        world(s).drafted.put(person, new Policy.Draft(today, false));
        s.check(Skills.mood(citizen, 5) == calm, "The mood did not come back after three days");
        done(s);
    }

    /** 제도와 징집 기록은 저장하고 다시 읽어도 남는다. */
    @GameTest(template = EMPTY, batch = "policySaves", timeoutTicks = 200)
    public static void policiesSurviveASave(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        UUID me = s.player().getUUID();
        UUID person = UUID.randomUUID();
        world(s).policies.put(me, new Policy(Conscription.UNIVERSAL, Levy.HIGH, 4, 5, 6));
        world(s).drafted.put(person, new Policy.Draft(9, true));
        world(s).drafting.put("colony-key", 9L);
        WorldData copy = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess());
        Policy policy = copy.policy(me);
        s.check(policy.conscription() == Conscription.UNIVERSAL && policy.tax() == Levy.HIGH && policy.conscriptDay() == 4 && policy.taxDay() == 5 && policy.lawDay() == 6,
                "The policy was not saved: " + policy);
        Policy.Draft draft = copy.drafted.get(person);
        s.check(draft != null && draft.until() == 9 && draft.whole(), "The draft was not saved");
        s.check(copy.drafting.getOrDefault("colony-key", 0L) == 9L, "The drafting was not saved");
        done(s);
    }

    /** 시험장 안에 선 적 병사. */
    private static Soldier foe(Scene s, Land land, Battle battle) {
        Soldier foe = ModEntities.SOLDIER.get().create(s.level());
        s.check(foe != null, "No soldier");
        foe.moveTo(s.center().getX() + 5, s.center().getY(), s.center().getZ() + 5, 0, 0);
        foe.land = land.id;
        foe.enemy = s.player().getUUID();
        foe.battle = battle;
        s.level().addFreshEntity(foe);
        battle.reserve--;
        battle.out++;
        return foe;
    }

    /** 제압: 빈손 세 번, 그물 뒤 두 번, 약 세 번, 덫. 우두머리를 묶으면 이기고 통치자는 산 채로 포로가 된다. */
    @GameTest(template = EMPTY, batch = "worldBattle", timeoutTicks = 400)
    public static void battleTakesCaptives(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        afield(s);
        s.ok(Battles.begin(s.player(), enemy, Battle.Kind.FIELD));
        War war = enemy.relation(me).war;
        Battle battle = war.battle;
        battle.phase = Battle.Phase.FIGHT;
        battle.reserve = 12;
        var fist = s.level().damageSources().playerAttack(s.player());
        Soldier one = foe(s, enemy, battle);
        one.setHealth(3);
        for (int i = 0; i < 3; i++) {
            one.invulnerableTime = 0;
            one.hurt(fist, 5);
        }
        s.check(one.isAlive() && one.down > 0 && one.getHealth() >= 1, "Fists did not knock down: " + one.down + ", " + one.getHealth());
        int out = battle.out;
        one.fall();
        s.check(battle.out == out, "Counted a fallen foe twice");
        Soldier two = foe(s, enemy, battle);
        two.netted();
        s.check(two.held > 0 && two.down == 0, "The net did not hold");
        two.hurt(s.level().damageSources().generic(), 1);
        two.invulnerableTime = 0;
        two.hurt(s.level().damageSources().generic(), 1);
        s.check(two.down > 0, "Two hits in the net did not knock down");
        Soldier three = foe(s, enemy, battle);
        three.drugged(1);
        three.drugged(1);
        s.check(three.down == 0, "Fell too soon");
        three.drugged(1);
        s.check(three.down > 0, "Three doses did not knock down");
        Soldier boss = foe(s, enemy, battle);
        Person ruler = Lands.ruler(s.level().getServer(), enemy);
        boss.boss = true;
        boss.ruler = ruler.id;
        one.bind(me);
        boss.fall();
        boss.bind(me);
        s.check(boss.bound && boss.down == 0, "Not bound");
        Battles.step(s.player(), enemy, war);
        s.check(war.battle == null && war.score == 60, "Binding the leader did not win: " + war.score);
        s.check(world(s).captives.size() >= 2 && world(s).captives.stream().anyMatch(c -> c.ruler() && c.captor().equals(me)), "The ruler is not a captive");
        s.check(Lands.ruler(s.level().getServer(), enemy).id.equals(ruler.id), "The ruler lost the seat");
        int gold = CourtService.gold(s.player());
        s.ok(Diplomacy.act(s.player(), enemy, "captive_ransom"));
        s.check(CourtService.gold(s.player()) > gold && world(s).captives.stream().noneMatch(c -> c.captor().equals(me)), "No ransom came");
        done(s);
    }

    /** 쓰러진 병사는 동료가 5초 붙으면 일어나고, 쓰러진 플레이어는 시간이 지나면 붙잡혔다가 몸값으로 풀려난다. */
    @GameTest(template = EMPTY, batch = "worldBattleDown", timeoutTicks = 600)
    public static void battleFallenRiseAndPlayerIsCaught(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        War war = enemy.relation(me).war;
        Battle battle = field(s, war);
        List<Trooper> mates = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            mates.add(placed(s, battle, me, Battle.Role.MELEE, s.player().blockPosition().offset(i - 2, 0, 1)));
        }
        enemy.relation(me).war = null; // 서버가 따로 진행하지 않게 한다
        Battles.step(s.player(), enemy, war);
        var fallen = mates.get(0);
        fallen.hurt(s.level().damageSources().generic(), 500);
        s.check(fallen.isAlive() && fallen.down > 0, "The mate did not fall");
        // 일어난 다음의 셈은 한 번만 한다. 되풀이하면 앞의 실패가 가려진다
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(fallen.down == 0 && fallen.isAlive(), "Nobody helped: " + fallen.down + ", aid " + fallen.aid)).thenExecute(() -> {
            // 플레이어
            enemy.relation(me).war = war;
            war.battle.phase = Battle.Phase.FIGHT;
            s.check(Downing.onDeath(s.player(), s.level().damageSources().generic()), "The player died");
            Jail jail = world(s).jailed.get(me);
            s.check(jail != null && !jail.captured, "Not down");
            jail.since -= 1300;
            Downing.step(s.player(), jail);
            s.check(jail.captured && war.battle == null && war.score < 0, "Not captured");
            s.refused(Downing.ransom(s.player()));
            for (int i = 0; i < 3; i++) {
                s.player().getInventory().add(new ItemStack(Items.GOLD_INGOT, 64));
            }
            s.ok(Downing.ransom(s.player()));
            s.check(!world(s).jailed.containsKey(me), "Still jailed");
            done(s);
        });
    }

    /** 몸을 가진 병사와 적이 스스로 다가가 싸운다. 어느 쪽이든 먼저 쓰러지면 된다. */
    @GameTest(template = EMPTY, batch = "worldBattleBodies", timeoutTicks = 900)
    public static void battleBodiesFight(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        War war = enemy.relation(me).war;
        Battle battle = field(s, war);
        battle.reserve = 3;
        battle.ticks = 0;
        placed(s, battle, me, Battle.Role.MELEE, s.player().blockPosition().offset(2, 0, 2));
        // 가짜 플레이어는 접속한 것으로 보이지 않아 서버가 싸움을 멈춘다. 이 시험은 직접 진행한다
        enemy.relation(me).war = null;
        for (int i = 0; i < 90; i++) {
            helper.runAfterDelay(i * 10L, () -> {
                if (war.battle == battle) {
                    Battles.step(s.player(), enemy, war);
                    if (battle.out == 0 && battle.reserve > 0) {
                        // 둘레의 청크가 없어 적이 나오지 못했으면 시험장 안에 세운다
                        Soldier foe = ModEntities.SOLDIER.get().create(s.level());
                        foe.moveTo(s.player().blockPosition().getX() + 5, s.player().blockPosition().getY(), s.player().blockPosition().getZ() + 5, 0, 0);
                        foe.land = enemy.id;
                        foe.enemy = me;
                        foe.battle = battle;
                        s.level().addFreshEntity(foe);
                        battle.reserve--;
                        battle.out++;
                    }
                    // 시험장 밖의 청크에서는 몸이 움직이지 않으므로 적을 안으로 옮긴다
                    s.level().getEntities(ModEntities.SOLDIER.get(), foe -> foe.battle == battle && foe.distanceToSqr(s.player().blockPosition().getX(), s.player().blockPosition().getY(), s.player().blockPosition().getZ()) > 100)
                            .forEach(foe -> foe.teleportTo(s.player().blockPosition().getX() + 5, s.player().blockPosition().getY(), s.player().blockPosition().getZ() + 5));
                }
            });
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(battle.reserve + battle.out < battle.start || battle.troops.get(0).state == Battle.State.HURT || battle.troops.get(0).state == Battle.State.DEAD,
                    "Nobody fell: troop " + battle.troops.get(0).state + ", foes " + battle.out + " of " + battle.start);
            ColonyDynasty.LOGGER.info("Battle fell: troop {}, foes left {}", battle.troops.get(0).state, battle.reserve + battle.out);
            done(s);
        });
    }

    /** 우두머리가 쓰러지면 들판의 싸움은 이긴 것이다. */
    @GameTest(template = EMPTY, batch = "worldBattle", timeoutTicks = 400)
    public static void battleLeaderFallWinsTheField(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        afield(s);
        s.ok(Battles.begin(s.player(), enemy, Battle.Kind.FIELD));
        War war = enemy.relation(me).war;
        Battle battle = war.battle;
        // 후계자는 없고, 우두머리 하나만 전장에 남은 상태를 만든다
        battle.heirUsed = true;
        battle.phase = Battle.Phase.FIGHT;
        battle.ticks = 0;
        battle.reserve = 0;
        battle.out = 1;
        Soldier boss = ModEntities.SOLDIER.get().create(s.level());
        s.check(boss != null, "No boss");
        boss.moveTo(s.player().getX(), s.player().getY(), s.player().getZ(), 0, 0);
        boss.land = enemy.id;
        boss.enemy = me;
        boss.battle = battle;
        boss.boss = true;
        s.level().addFreshEntity(boss);
        boss.hurt(s.level().damageSources().generic(), 1000);
        Battles.step(s.player(), enemy, war);
        s.check(war.battle == null && war.score == 35, "The leader did not lose the field: " + war.score);
        done(s);
    }

    /** 분대, 남김, 원정 팀, 지난 구성은 저장하고 읽어도 남는다. */
    @GameTest(template = EMPTY, batch = "worldBattle", timeoutTicks = 100)
    public static void squadsAndPartiesSurviveSaveAndLoad(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        UUID me = s.player().getUUID();
        WorldData data = world(s);
        UUID person = UUID.randomUUID();
        Squad bows = new Squad(7L, "  활 쏘는 사람  ", 3);
        bows.add(person);
        data.squads.computeIfAbsent(me, k -> new ArrayList<>()).add(bows);
        data.stays.computeIfAbsent(me, k -> new HashSet<>()).add(person);
        Party party = new Party(8L, "첫 원정");
        party.favorite = true;
        party.day = 5;
        party.to = "Lion";
        party.people.add(person);
        data.parties.computeIfAbsent(me, k -> new ArrayList<>()).add(party);
        data.lastBattle.put(me, List.of(person));
        data.memoryId = 9;
        WorldData copy = WorldData.load(data.save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess());
        Squad loaded = copy.squads.get(me).get(0);
        s.check(loaded.name.equals("활 쏘는 사람") && loaded.color == 3 && loaded.has(person), "Squad was not saved: " + loaded.name);
        s.check(copy.squadOf(me, person) == 7L && copy.stays.get(me).contains(person), "Squad or stay lost");
        Party kept = copy.parties.get(me).get(0);
        s.check(kept.favorite && kept.day == 5 && kept.to.equals("Lion") && kept.people.contains(person), "Party was not saved");
        s.check(copy.lastBattle.get(me).contains(person) && copy.memoryId == 9, "Last battle or id lost");
        data.squads.clear();
        data.stays.clear();
        data.parties.clear();
        data.lastBattle.clear();
        done(s);
    }

    /** 의무병이 있으면 쓰러진 병사는 2초 만에 일어난다. 의무병은 싸우지 않는다. */
    @GameTest(template = EMPTY, batch = "worldBattleMedic", timeoutTicks = 600)
    public static void battleMedicRaisesTheFallenFast(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        War war = enemy.relation(me).war;
        Battle battle = field(s, war);
        Trooper mate = placed(s, battle, me, Battle.Role.MELEE, s.player().blockPosition().offset(1, 0, 1));
        placed(s, battle, me, Battle.Role.HEALER, s.player().blockPosition().offset(-1, 0, 1));
        enemy.relation(me).war = null;
        long fell = s.level().getGameTime();
        mate.hurt(s.level().damageSources().generic(), 500);
        s.check(mate.isAlive() && mate.down > 0, "The mate did not fall");
        helper.succeedWhen(() -> {
            helper.assertTrue(mate.down == 0 && mate.isAlive(), "The medic did not raise: " + mate.down + ", aid " + mate.aid);
            helper.assertTrue(s.level().getGameTime() - fell < 100, "Raised too slowly: " + (s.level().getGameTime() - fell));
            done(s);
        });
    }

    /** 궁수는 가까운 적을 활로 쏘아 맞힌다. */
    @GameTest(template = EMPTY, batch = "worldBattleArcher", timeoutTicks = 400)
    public static void battleArcherShootsTheFoe(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        War war = enemy.relation(me).war;
        Battle battle = field(s, war);
        placed(s, battle, me, Battle.Role.ARCHER, s.player().blockPosition().offset(1, 0, 0));
        enemy.relation(me).war = null;
        Soldier foe = ModEntities.SOLDIER.get().create(s.level());
        s.check(foe != null, "No soldier");
        foe.moveTo(s.player().blockPosition().getX() + 8, s.player().blockPosition().getY(), s.player().blockPosition().getZ(), 0, 0);
        foe.land = enemy.id;
        foe.enemy = me;
        foe.battle = battle;
        s.level().addFreshEntity(foe);
        battle.out++;
        battle.reserve--;
        float before = foe.getHealth();
        for (int i = 0; i < 30; i++) {
            helper.runAfterDelay(i * 10L, () -> {
                if (war.battle == battle) {
                    Battles.step(s.player(), enemy, war);
                }
            });
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(!foe.isAlive() || foe.getHealth() < before, "The archer did not hit the foe");
            done(s);
        });
    }

    /** 지휘 화면의 명령은 고른 병사만 움직인다. 남의 병사와 먼 자리는 거절한다. */
    @GameTest(template = EMPTY, batch = "worldCommandMove", timeoutTicks = 200)
    public static void commandMovesOnlyTheChosenAndRefusesOthers(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        War war = enemy.relation(me).war;
        Battle battle = field(s, war);
        Trooper chosen = placed(s, battle, me, Battle.Role.MELEE, s.player().blockPosition().offset(1, 0, 1));
        Trooper other = placed(s, battle, me, Battle.Role.MELEE, s.player().blockPosition().offset(-1, 0, 1));
        Trooper stranger = placed(s, battle, UUID.randomUUID(), Battle.Role.MELEE, s.player().blockPosition().offset(2, 0, 2));
        BlockPos spot = s.player().blockPosition().offset(4, 0, 0);
        CompoundTag move = new CompoundTag();
        move.putString("order", "move");
        move.putIntArray("ids", new int[]{chosen.getId()});
        move.putIntArray("spot", new int[]{spot.getX(), spot.getY(), spot.getZ()});
        Commands.order(s.player(), battle, move);
        s.check(chosen.troop.order == Battle.Order.MOVE && chosen.troop.spot != null, "The chosen one did not get the move");
        s.check(other.troop.order == null && other.troop.spot == null, "An unchosen one moved");
        // 남의 병사를 섞으면 명령 전체를 거절한다
        CompoundTag mixed = new CompoundTag();
        mixed.putString("order", "attack");
        mixed.putIntArray("ids", new int[]{other.getId(), stranger.getId()});
        Commands.order(s.player(), battle, mixed);
        s.check(other.troop.order == null && stranger.troop.order == null, "A stranger's soldier was ordered");
        // 전장에서 먼 자리는 거절한다
        CompoundTag far = new CompoundTag();
        far.putString("order", "move");
        far.putIntArray("ids", new int[]{other.getId()});
        far.putIntArray("spot", new int[]{spot.getX() + 400, spot.getY(), spot.getZ()});
        Commands.order(s.player(), battle, far);
        s.check(other.troop.spot == null, "A far spot was accepted");
        done(s);
        helper.succeed();
    }

    /** 분대 명령은 분대 사람들의 따로 받은 명령을 지우고, 전체 명령은 분대까지 지운다. */
    @GameTest(template = EMPTY, batch = "worldCommandSquad", timeoutTicks = 200)
    public static void squadOrderClearsOwnOrdersAndWholeOrderClearsSquads(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        War war = enemy.relation(me).war;
        Battle battle = field(s, war);
        Trooper a = placed(s, battle, me, Battle.Role.MELEE, s.player().blockPosition().offset(1, 0, 1));
        Trooper b = placed(s, battle, me, Battle.Role.ARCHER, s.player().blockPosition().offset(-1, 0, 1));
        a.troop.squad = 5;
        b.troop.squad = 5;
        a.troop.order = Battle.Order.RETREAT;
        s.ok(Battles.orderSquad(s.player(), enemy, 5, Battle.Order.ATTACK));
        s.check(a.troop.order == null && b.troop.order == null, "The squad order kept a soldier's own order");
        s.check(battle.orderOf(5) == Battle.Order.ATTACK, "The squad order was not kept");
        a.troop.order = Battle.Order.ESCORT;
        s.ok(Battles.order(s.player(), enemy, Battle.Order.DEFEND));
        s.check(battle.orders.isEmpty() && a.troop.order == null, "The whole order kept squad or soldier orders");
        s.check(battle.order == Battle.Order.DEFEND, "The whole order was not set");
        done(s);
        helper.succeed();
    }

    /** 찍은 적은 공격 명령을 받은 병사만 노린다. 다른 명령이 오면 잊는다. */
    @GameTest(template = EMPTY, batch = "worldCommandFocus", timeoutTicks = 400)
    public static void commandAttackStrikesTheMarkedFoe(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        War war = enemy.relation(me).war;
        Battle battle = field(s, war);
        Trooper mate = placed(s, battle, me, Battle.Role.MELEE, s.player().blockPosition().offset(1, 0, 1));
        enemy.relation(me).war = null;
        Soldier near = foeAt(s, battle, 4, enemy);
        Soldier marked = foeAt(s, battle, 9, enemy);
        float before = marked.getHealth();
        CompoundTag attack = new CompoundTag();
        attack.putString("order", "attack");
        attack.putIntArray("ids", new int[]{mate.getId()});
        attack.putInt("foe", marked.getId());
        Commands.order(s.player(), battle, attack);
        s.check(mate.focus != null && mate.focus.equals(marked.getUUID()), "The mark was not kept");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(!marked.isAlive() || marked.getHealth() < before || marked.down > 0,
                "The marked foe was not struck: " + marked.getHealth())).thenExecute(() -> {
            CompoundTag defend = new CompoundTag();
            defend.putString("order", "defend");
            defend.putIntArray("ids", new int[]{mate.getId()});
            Commands.order(s.player(), battle, defend);
            s.check(mate.focus == null, "The mark stayed after another order");
            done(s);
        });
    }

    /** 일부 병사의 후퇴는 싸움을 끝내지 않는다. 전체 후퇴만 진 것이 된다. */
    @GameTest(template = EMPTY, batch = "worldCommandRetreat", timeoutTicks = 200)
    public static void partialRetreatDoesNotEndTheFight(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        War war = enemy.relation(me).war;
        Battle battle = field(s, war);
        Trooper leaving = placed(s, battle, me, Battle.Role.MELEE, s.player().blockPosition().offset(1, 0, 1));
        placed(s, battle, me, Battle.Role.MELEE, s.player().blockPosition().offset(-1, 0, 1));
        enemy.relation(me).war = null;
        CompoundTag retreat = new CompoundTag();
        retreat.putString("order", "retreat");
        retreat.putIntArray("ids", new int[]{leaving.getId()});
        Commands.order(s.player(), battle, retreat);
        Battles.step(s.player(), enemy, war);
        s.check(war.battle == battle, "One soldier's retreat ended the fight");
        s.check(leaving.troop.order == Battle.Order.RETREAT && battle.order != Battle.Order.RETREAT, "The retreat was not kept by one soldier");
        done(s);
        helper.succeed();
    }

    /** 병사의 따로 받은 명령과 자리는 저장하고 다시 읽는다. */
    @GameTest(template = EMPTY, batch = "worldCommandSave", timeoutTicks = 100)
    public static void commandOrdersAndSpotsSurviveSaving(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        War war = enemy.relation(me).war;
        Battle battle = field(s, war);
        Trooper mate = placed(s, battle, me, Battle.Role.MELEE, s.player().blockPosition().offset(1, 0, 1));
        mate.troop.order = Battle.Order.MOVE;
        mate.troop.spot = new int[]{11, 64, -7};
        enemy.relation(me).war = null;
        Battle copy = Battles.read(Battles.write(battle));
        s.check(copy.troops.size() == battle.troops.size(), "A soldier was lost");
        Battle.Troop back = copy.troops.get(0);
        s.check(back.order == Battle.Order.MOVE, "The order was not saved");
        s.check(back.spot != null && back.spot[0] == 11 && back.spot[1] == 64 && back.spot[2] == -7, "The spot was not saved");
        helper.succeed();
    }

    /** 고른 병사는 정해 준 자리까지 걸어간다. 고르지 않은 병사는 그대로 있다. */
    @GameTest(template = EMPTY, batch = "worldCommandWalk", timeoutTicks = 400)
    public static void chosenSoldierWalksToTheSpot(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        War war = enemy.relation(me).war;
        Battle battle = field(s, war);
        Trooper walker = placed(s, battle, me, Battle.Role.MELEE, s.player().blockPosition().offset(1, 0, 1));
        Trooper stay = placed(s, battle, me, Battle.Role.MELEE, s.player().blockPosition().offset(-1, 0, -1));
        enemy.relation(me).war = null;
        BlockPos spot = s.player().blockPosition().offset(6, 0, 0);
        CompoundTag move = new CompoundTag();
        move.putString("order", "move");
        move.putIntArray("ids", new int[]{walker.getId()});
        move.putIntArray("spot", new int[]{spot.getX(), spot.getY(), spot.getZ()});
        Commands.order(s.player(), battle, move);
        BlockPos rest = stay.blockPosition();
        helper.succeedWhen(() -> {
            helper.assertTrue(walker.position().distanceTo(Vec3.atCenterOf(spot)) < 3, "The soldier did not reach the spot: " + walker.position());
            helper.assertTrue(stay.blockPosition().distSqr(rest) <= 2, "The idle soldier moved");
            done(s);
        });
    }

    /** 몸이 있는 적을 찾는다. 플레이어에서 dx칸 떨어진 자리에 세운다. */
    private static Soldier foeAt(Scene s, Battle battle, int dx, Land enemy) {
        Soldier foe = ModEntities.SOLDIER.get().create(s.level());
        s.check(foe != null, "No soldier");
        foe.moveTo(s.player().blockPosition().getX() + dx, s.player().blockPosition().getY(), s.player().blockPosition().getZ(), 0, 0);
        foe.land = enemy.id;
        foe.enemy = s.player().getUUID();
        foe.battle = battle;
        s.level().addFreshEntity(foe);
        battle.out++;
        battle.reserve--;
        return foe;
    }

    /** 원정 대원은 어른이고 갈 수 있는 사람만 남는다. 아이와 여행 중인 사람은 고른 결과에서 빠진다. */
    @GameTest(template = EMPTY, batch = "worldBattle", timeoutTicks = 100)
    public static void rosterPickKeepsOnlyCitizensWhoCanGo(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        ICitizenData adult = Citizens.create(s.colony(), "Adult Walker", false, false, null);
        ICitizenData child = Citizens.create(s.colony(), "Small Walker", false, true, null);
        ICitizenData away = Citizens.create(s.colony(), "Away Walker", false, false, null);
        s.colony().getTravellingManager().startTravellingTo(away, s.colony().getCenter(), 1000);
        ListTag picks = new ListTag();
        picks.add(StringTag.valueOf(s.person(adult).id.toString()));
        picks.add(StringTag.valueOf(s.person(child).id.toString()));
        picks.add(StringTag.valueOf(s.person(away).id.toString()));
        picks.add(StringTag.valueOf(UUID.randomUUID().toString()));
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "roster_pick");
        tag.putString("purpose", "voyage");
        tag.put("people", picks);
        Rosters.pick(s.player(), tag);
        java.util.Set<UUID> team = Trade.TEAMS.getOrDefault(s.player().getUUID(), java.util.Set.of());
        s.check(team.equals(java.util.Set.of(s.person(adult).id)), "The team kept the wrong people: " + team.size());
        // 금이 모자라면 떠나지 못하고, 있으면 떠나며 팀이 기억된다
        tag.putString("send", "trek_1");
        s.refused(Rosters.pick(s.player(), tag));
        for (int i = 0; i < 4; i++) {
            s.player().getInventory().add(new ItemStack(Items.GOLD_INGOT, 64));
        }
        s.ok(Rosters.pick(s.player(), tag));
        s.check(world(s).voyages.size() == 1 && Rosters.parties(world(s), s.player()).size() == 1, "The team did not leave or was forgotten");
        world(s).parties.clear();
        // 남김은 고르지 않은 사람만 기억한다. 다쳐서 고를 수 없던 사람은 다음에 데려간다. 분대에는 다친 사람도 남는다
        ICitizenData kept = guard(s, "Kept Guard", false);
        ICitizenData left = guard(s, "Left Guard", false);
        ICitizenData hurt = guard(s, "Sore Guard", false);
        UUID sore = s.person(hurt).id;
        world(s).wounded.put(sore, Stories.day(s.level().getServer()) + 3);
        ListTag fighters = new ListTag();
        fighters.add(StringTag.valueOf(s.person(kept).id.toString()));
        fighters.add(StringTag.valueOf(sore.toString()));
        CompoundTag war = new CompoundTag();
        war.putString("purpose", "battle");
        war.put("people", fighters);
        s.ok(Rosters.pick(s.player(), war));
        s.check(world(s).stays.get(s.player().getUUID()).equals(java.util.Set.of(s.person(left).id)), "The wrong people stay home");
        war.putString("purpose", "squad");
        s.ok(Rosters.pick(s.player(), war));
        s.check(world(s).squads.get(s.player().getUUID()).get(0).has(sore), "The wounded left the squad");
        world(s).stays.clear();
        world(s).squads.clear();
        world(s).wounded.clear();
        Trade.TEAMS.clear();
        done(s);
    }

    // ---- 평화 협상, 속국, 약탈, 섬기기, 명분, 저장 ----

    /** 평화 제안을 만든다. 조건은 필요한 것만 바꿔 쓴다. */
    private static CompoundTag offer(Land enemy, int gold, int giveGold, int truce, ListTag receive, ListTag give) {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "peace_offer");
        tag.putUUID("land", enemy.id);
        tag.putInt("gold", gold);
        tag.putInt("giveGold", giveGold);
        tag.putInt("truce", truce);
        tag.putBoolean("vassal", false);
        tag.putBoolean("captives", false);
        tag.putBoolean("homage", false);
        tag.putBoolean("marriage", false);
        tag.put("receive", receive);
        tag.put("give", give);
        return tag;
    }

    private static ListTag ids(Land... lands) {
        ListTag list = new ListTag();
        for (Land land : lands) {
            list.add(StringTag.valueOf(land.id.toString()));
        }
        return list;
    }

    /** 전쟁을 시작하고 우리가 이기고 있는 것으로 만든다. */
    private static War winning(Scene s, Land enemy, int score) {
        press(s, "world", enemy.id.toString(), "war", "");
        War war = enemy.relation(s.player().getUUID()).war;
        s.check(war != null, "No war with " + enemy.name);
        war.score = score;
        return war;
    }

    @GameTest(template = EMPTY, batch = "worldPeaceOffer", timeoutTicks = 200)
    public static void peaceOfferChangesNothingWhenShortOrWrong(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        // 돈을 셀 때 가방이 가득 차 있으면 일부가 바닥에 떨어지므로 비워 둔다
        s.player().getInventory().clearContent();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        ModConfig.setPlayerKings(true);
        UUID me = s.player().getUUID();
        s.player().getInventory().add(new ItemStack(Items.GOLD_INGOT, 64));
        Land enemy = land(s, 1000, Scale.HAMLET);
        enemy.army = 1000;
        enemy.wealth = 400;
        // 우리가 밀리고 있고 그들의 병사가 많으니 금을 조금 달라고만 해도 거절된다
        War war = winning(s, enemy, -90);
        int gold = CourtService.gold(s.player());
        double wealth = enemy.wealth;
        int opinion = enemy.relation(me).opinion;
        Negotiations.offer(s.player(), offer(enemy, 10, 0, 10, new ListTag(), new ListTag()));
        s.check(enemy.relation(me).war == war && CourtService.gold(s.player()) == gold && enemy.wealth == wealth && enemy.relation(me).opinion == opinion,
                "A short offer changed something");
        // 상대가 줄 수 있는 금을 넘기면 거절된다
        Negotiations.offer(s.player(), offer(enemy, Peace.ransomCap(enemy.wealth) + 1, 0, 10, new ListTag(), new ListTag()));
        s.check(enemy.relation(me).war == war && CourtService.gold(s.player()) == gold, "Asked for more gold than the neighbor has");
        // 우리가 가진 금보다 많이 내면 거절된다
        Negotiations.offer(s.player(), offer(enemy, 0, gold + 1, 10, new ListTag(), new ListTag()));
        s.check(enemy.relation(me).war == war && CourtService.gold(s.player()) == gold, "Paid more gold than we have");
        // 음수와 없는 휴전 날수는 거절된다
        Negotiations.offer(s.player(), offer(enemy, -5, 0, 10, new ListTag(), new ListTag()));
        Negotiations.offer(s.player(), offer(enemy, 0, 0, 7, new ListTag(), new ListTag()));
        s.check(enemy.relation(me).war == war && CourtService.gold(s.player()) == gold, "Accepted a negative gold or a strange truce");
        // 남의 땅을 내주려 하면 거절된다. 이웃이 섬기지 않는 땅을 받으려 해도 거절된다
        Land stranger = land(s, 1400, Scale.TOWN);
        stranger.owner = UUID.randomUUID();
        CompoundTag bad = offer(enemy, 0, 0, 10, new ListTag(), ids(stranger));
        Negotiations.offer(s.player(), bad);
        s.check(stranger.owner != null && !me.equals(stranger.owner) && enemy.relation(me).war == war, "Gave away a land that is not ours");
        Land loose = land(s, 1700, Scale.TOWN);
        Negotiations.offer(s.player(), offer(enemy, 0, 0, 10, ids(loose), new ListTag()));
        s.check(loose.owner == null && loose.liege == null && enemy.relation(me).war == war, "Took a land the neighbor does not hold");
        // 싸우는 중에는 협상할 수 없다
        war.battle = new Battle(Battle.Kind.FIELD, "minecraft:overworld", 0, 0, 0, 0);
        Negotiations.offer(s.player(), offer(enemy, 0, 0, 10, new ListTag(), new ListTag()));
        s.check(enemy.relation(me).war == war && war.battle != null, "Negotiated during a battle");
        war.battle = null;
        // 이웃이 그만큼 금을 낼 수 있고 우리가 이기고 있으면 받아들이고, 땅과 금이 옮긴다
        war.score = 60;
        enemy.army = 1;
        opinion = enemy.relation(me).opinion;
        Negotiations.offer(s.player(), offer(enemy, 10, 0, 10, new ListTag(), new ListTag()));
        Relation relation = enemy.relation(me);
        s.check(relation.war == null && relation.truce == Stories.day(s.level().getServer()) + 10, "The peace was not made");
        // 화폐는 단위가 있어 한두 금괴가 모자랄 수 있다. 기존 금 지급과 같다
        int received = CourtService.gold(s.player()) - gold;
        s.check(received <= 10 && received >= 8 && enemy.wealth == 100, "The gold did not move: " + enemy.wealth + " received " + received);
        s.check(relation.opinion == opinion + 8, "Wrong goodwill after peace: " + (relation.opinion - opinion));
        world(s).captives.clear();
        done(s);
    }

    @GameTest(template = EMPTY, batch = "worldPeaceTerms", timeoutTicks = 200)
    public static void peaceMovesLandsPrisonersAndHomage(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        // 돈을 셀 때 가방이 가득 차 있으면 일부가 바닥에 떨어지므로 비워 둔다
        s.player().getInventory().clearContent();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        ModConfig.setPlayerKings(true);
        UUID me = s.player().getUUID();
        Land enemy = land(s, 1100, Scale.HAMLET);
        enemy.army = 1;
        enemy.wealth = 400;
        War war = winning(s, enemy, 60);
        // 이웃이 거느린 땅 하나를 받고, 우리 땅 하나를 내주며, 포로를 돌려보내고 섬긴다
        Land sub = land(s, 1500, Scale.TOWN);
        sub.liege = enemy.id;
        Land mine = land(s, 1900, Scale.TOWN);
        mine.owner = me;
        mine.taxed = Stories.day(s.level().getServer());
        world(s).captives.add(new Captive(enemy.id, "Soldier of the neighbor", null, false, me, Stories.day(s.level().getServer()), false));
        CompoundTag tag = offer(enemy, 0, 0, 20, ids(sub), ids(mine));
        tag.putBoolean("captives", true);
        tag.putBoolean("homage", true);
        Negotiations.offer(s.player(), tag);
        s.check(enemy.relation(me).war == null, "The peace was not made: " + war.score);
        s.check(sub.owner != null && me.equals(sub.owner) && sub.liege == null && !sub.tributary, "The neighbor's land did not come to us");
        s.check(mine.owner == null && enemy.id.equals(mine.liege) && me.equals(mine.former) && !mine.vassal, "Our land did not go to the neighbor");
        s.check(world(s).captives.stream().noneMatch(c -> c.captor().equals(me)) && enemy.army == 2, "The prisoner did not come home: " + enemy.army);
        s.check(enemy.relation(me).homage && enemy.relation(me).homageDay == Stories.day(s.level().getServer()), "We did not serve the neighbor");
        s.check(enemy.relation(me).truce == Stories.day(s.level().getServer()) + 20, "Wrong truce length");
        done(s);
    }

    @GameTest(template = EMPTY, batch = "worldPeaceVassal", timeoutTicks = 200)
    public static void vassalAndPlunderAfterAFall(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        // 돈을 셀 때 가방이 가득 차 있으면 일부가 바닥에 떨어지므로 비워 둔다
        s.player().getInventory().clearContent();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        ModConfig.setPlayerKings(true);
        UUID me = s.player().getUUID();
        Land lord = land(s, 2600, Scale.TOWN);
        Land vassal = land(s, 2800, Scale.HAMLET);
        vassal.people = 80;
        vassal.growth = 50;
        vassal.liege = lord.id;
        winning(s, vassal, 90).fallen = true;
        press(s, "world", vassal.id.toString(), "vassal", "");
        s.check(me.equals(vassal.owner) && vassal.tributary && vassal.vassal, "The vassal was not made");
        s.check(vassal.loyalty == 40 && vassal.liege == null, "Wrong loyalty or liege: " + vassal.loyalty);
        double expected = vassal.people / 40 * 0.25 * (0.5 + vassal.growth / 100);
        s.check(Math.abs(vassal.tax() - expected) < 1e-9, "The vassal does not pay a quarter tax");
        s.check(vassal.relation(me).war == null, "The war did not end at vassalage");

        Land looted = land(s, 3000, Scale.HAMLET);
        looted.army = 20;
        looted.wealth = 320;
        looted.owner = null;
        int gold = CourtService.gold(s.player());
        winning(s, looted, 90).fallen = true;
        int before = looted.relation(me).opinion;
        press(s, "world", looted.id.toString(), "plunder", "");
        s.check(looted.owner == null && !looted.ruined && looted.relation(me).war == null, "The land did not stay free after the plunder");
        int plunder = CourtService.gold(s.player()) - gold;
        s.check(plunder <= 26 && plunder >= 24, "The plunder gold is wrong: " + plunder);
        s.check(looted.army == 10 && looted.wealth == 160 && looted.relation(me).opinion == before - 35, "The plunder did not weaken the land");
        done(s);
    }

    @GameTest(template = EMPTY, batch = "worldHomage", timeoutTicks = 200)
    public static void homageTributeAndItsEnd(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        // 돈을 셀 때 가방이 가득 차 있으면 일부가 바닥에 떨어지므로 비워 둔다
        s.player().getInventory().clearContent();
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        s.player().getInventory().add(new ItemStack(Items.GOLD_INGOT, 64));
        Land lord = land(s, 3300, Scale.HAMLET);
        lord.army = 10;
        Relation relation = lord.relation(me);
        long today = Stories.day(s.level().getServer());
        relation.homage = true;
        relation.homageDay = today - 10;
        int due = Peace.tribute(s.colony().getCitizenManager().getCurrentCitizenCount());
        int gold = CourtService.gold(s.player());
        Wars.homage(s.player(), world(s), today);
        s.check(gold - CourtService.gold(s.player()) == due && relation.homageDay == today, "Wrong tribute of " + due);
        // 돈이 하나도 없으면 한 푼도 내지 못하고 마음이 준다. 밀려도 한 번만 낸다
        int opinion = relation.opinion;
        s.player().getInventory().clearContent();
        relation.homageDay = today - 25;
        Wars.homage(s.player(), world(s), today);
        s.check(relation.opinion == opinion - 10 && relation.homageDay == today, "Missing gold did not sour the lord");
        // 섬기기를 그만두면 마음이 크게 떨어지고 배신을 기억한다
        s.player().getInventory().add(new ItemStack(Items.GOLD_INGOT, 64));
        relation.homage = true;
        press(s, "world", lord.id.toString(), "homage_end", "");
        s.check(!relation.homage && relation.memories.contains(Relation.Memory.BETRAYED), "Stopping did not remember the betrayal");
        // 섬기는 중에 이웃에게 싸움을 걸면 섬기기는 끝난다
        Land other = land(s, 3600, Scale.HAMLET);
        other.relation(me).homage = true;
        press(s, "world", other.id.toString(), "war", "");
        s.check(other.relation(me).war != null && !other.relation(me).homage, "The war did not end homage");
        done(s);
    }

    @GameTest(template = EMPTY, batch = "worldLandClaim", timeoutTicks = 200)
    public static void lostLandGivesAClaim(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land lost = land(s, 5000, Scale.HAMLET);
        lost.former = me;
        lost.relation(me).opinion = 0;
        press(s, "world", lost.id.toString(), "war", "");
        s.check(lost.relation(me).war != null && lost.relation(me).war.cause == War.Cause.LAND, "The lost land gave no claim");
        // 잃은 땅이 섬기는 이웃에게도 명분이 생긴다
        Land lord = land(s, 6000, Scale.HAMLET);
        Land vassal = land(s, 6500, Scale.TOWN);
        vassal.liege = lord.id;
        vassal.former = me;
        lord.relation(me).opinion = 0;
        press(s, "world", lord.id.toString(), "war", "");
        s.check(lord.relation(me).war != null && lord.relation(me).war.cause == War.Cause.LAND, "The lord of a lost land gave no claim");
        // 명분이 없는 이웃에게 싸움을 걸면 명분 없음이다
        Land stranger = land(s, 7000, Scale.HAMLET);
        stranger.relation(me).opinion = 0;
        press(s, "world", stranger.id.toString(), "war", "");
        s.check(stranger.relation(me).war != null && stranger.relation(me).war.cause == War.Cause.NONE, "A stranger gave a claim");
        done(s);
    }

    @GameTest(template = EMPTY, batch = "worldLandSaved", timeoutTicks = 100)
    public static void newFieldsAreSaved(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        UUID other = UUID.randomUUID();
        Land land = land(s, 4000, Scale.TOWN);
        land.owner = me;
        land.tributary = true;
        land.vassal = true;
        land.loyalty = 77;
        land.former = other;
        Relation relation = land.relation(me);
        relation.homage = true;
        relation.homageDay = 123;
        WorldData copy = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess());
        Land saved = copy.lands.get(land.id);
        Relation back = saved.relation(me);
        s.check(saved.vassal && saved.tributary && saved.loyalty == 77 && other.equals(saved.former), "The land fields were not saved");
        s.check(back.homage && back.homageDay == 123, "The homage was not saved");
        done(s);
    }

    // ---- 공성 무기 ----

    /** 평평한 바닥을 만든다. 발 밑 돌, 그 위는 비운다. 자리를 세우는 시험이 쓴다. */
    private static BlockPos siegeFloor(Scene s, int dx) {
        BlockPos at = s.player().blockPosition().offset(dx, 0, 0);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                BlockPos p = at.offset(x, 0, z);
                s.level().setBlock(p.below(), Blocks.STONE.defaultBlockState(), 3);
                s.level().setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                s.level().setBlock(p.above(), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        return at;
    }

    private static void siegeGoods(ServerPlayer player, int logs, int string, int iron) {
        player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_LOG, logs));
        player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STRING, string));
        player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, iron));
    }

    private static CompoundTag siegeOrder(String type, Object... pairs) {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", type);
        for (int i = 0; i < pairs.length; i += 2) {
            String key = (String) pairs[i];
            Object value = pairs[i + 1];
            if (value instanceof String v) {
                tag.putString(key, v);
            } else if (value instanceof int[] v) {
                tag.putIntArray(key, v);
            } else {
                tag.putInt(key, (Integer) value);
            }
        }
        return tag;
    }

    /** 예약하면 값을 내고, 거두면 대기 중인 것은 값을 다 돌려받는다. 두 번 돌려주지 않는다. */
    @GameTest(template = EMPTY, batch = "worldSiegeReserve", timeoutTicks = 200)
    public static void siegeReserveChargesThenCancelRefundsOnce(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        Battle battle = field(s, enemy.relation(me).war);
        s.player().getInventory().clearContent();
        siegeGoods(s.player(), 30, 0, 8);
        BlockPos spot = siegeFloor(s, 3);
        Commands.engine(s.player(), siegeOrder("engine_place", "kind", "ram", "spot", new int[]{spot.getX(), spot.getY(), spot.getZ()}, "facing", 0));
        s.check(battle.engines.size() == 1, "The ram was not reserved");
        int[] stock = Sieges.stock(s.player());
        s.check(stock[0] == 6 && stock[2] == 0, "The value was not taken: " + stock[0] + " logs, " + stock[2] + " iron");
        Commands.engine(s.player(), siegeOrder("engine_cancel", "id", battle.engines.get(0).id));
        stock = Sieges.stock(s.player());
        s.check(battle.engines.isEmpty() && stock[0] == 30 && stock[2] == 8, "The cancelled ram was not refunded once");
        // 같은 것을 또 거두어도 돌려주지 않는다
        Commands.engine(s.player(), siegeOrder("engine_cancel", "id", 1));
        s.check(Sieges.stock(s.player())[0] == 30, "The refund was paid twice");
        done(s);
        helper.succeed();
    }

    /** 저장하고 읽으면 예약이 그대로 있고, 나와 있던 무기는 다시 기다린다. */
    @GameTest(template = EMPTY, batch = "worldSiegeSave", timeoutTicks = 200)
    public static void siegeSaveKeepsReservationsAndWaitsAgain(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        Battle battle = field(s, enemy.relation(me).war);
        s.player().getInventory().clearContent();
        siegeGoods(s.player(), 60, 8, 16);
        BlockPos spot = siegeFloor(s, 3);
        Commands.engine(s.player(), siegeOrder("engine_place", "kind", "catapult", "spot", new int[]{spot.getX(), spot.getY(), spot.getZ()}, "facing", 2));
        Battle.Siege siege = battle.engines.get(0);
        siege.state = Battle.Siege.State.OUT;
        siege.health = 40;
        Battle back = Battles.read(Battles.write(battle));
        s.check(back.engines.size() == 1, "The reservation was not saved");
        Battle.Siege saved = back.engines.get(0);
        s.check(saved.kind == Engine.CATAPULT && saved.health == 40 && saved.facing == 2, "The engine was read wrong");
        s.check(saved.state == Battle.Siege.State.WAITING, "An out engine did not wait again after reading");
        done(s);
        helper.succeed();
    }

    /** 공성 시험의 싸움. 서버 틱이 거두지 않게 관계에서 떼어 둔다. */
    private record Siegecraft(Scene s, Land enemy, War war, Battle battle, UUID me) {
        /** 매 10틱 싸움을 한 걸음 옮긴다. 적이 없는 시험은 이긴 것으로 끝나므로 무기만 움직인다. */
        void run(GameTestHelper helper, int steps, boolean fighting) {
            for (int i = 1; i <= steps; i++) {
                helper.runAfterDelay(i * 10L, () -> {
                    if (war.battle == battle) {
                        battle.reserve = 0;
                        if (battle.troops.isEmpty() || !fighting) {
                            Sieges.step(s.player(), battle);
                        } else {
                            Battles.step(s.player(), enemy, war);
                        }
                    }
                });
            }
        }

        SiegeEngine body() {
            return s.level().getEntities(EntityTypeTest.forClass(SiegeEngine.class), engine -> engine.battle == battle).stream().findFirst().orElse(null);
        }

        /** 진영을 거치지 않고 그 자리에 세운다. */
        SiegeEngine stand(Engine kind, BlockPos at, int facing) {
            Battle.Siege siege = new Battle.Siege(battle.nextEngine++, kind, new int[]{at.getX(), at.getY(), at.getZ()}, facing, false);
            battle.engines.add(siege);
            SiegeEngine engine = Sieges.spawn(s.level(), battle, siege, at.getX() + 0.5, at.getZ() + 0.5, me, Vec3.atBottomCenterOf(at));
            engine.setState(SiegeEngine.READY);
            return engine;
        }
    }

    private static Siegecraft siegecraft(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        War war = enemy.relation(me).war;
        Battle battle = field(s, war);
        enemy.relation(me).war = null;
        return new Siegecraft(s, enemy, war, battle, me);
    }

    /** 파성추는 밀어 줄 병사가 있어야 자리로 가고, 자리에서 벽을 부순다. */
    @GameTest(template = EMPTY, batch = "worldSiegeRam", timeoutTicks = 900)
    public static void ramComesWithPushersAndBreaksTheWall(GameTestHelper helper) {
        Siegecraft c = siegecraft(helper);
        BlockPos at = c.s.player().blockPosition();
        SiegeEngine ram = c.stand(Engine.RAM, at.offset(3, 0, -3), 0);
        ram.setState(SiegeEngine.MOVING);
        ram.goalZ += 3;
        BlockPos wall = at.offset(3, 0, 2);
        c.s.level().setBlock(wall, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        c.run(helper, 85, false);
        double start = ram.getZ();
        helper.runAfterDelay(60, () -> {
            c.s.check(ram.getZ() == start, "The ram moved with nobody pushing");
            placed(c.s, c.battle, c.me, Battle.Role.MELEE, at.offset(3, 0, -6));
        });
        helper.startSequence().thenIdle(70).thenWaitUntil(() -> helper.assertTrue(c.s.level().getBlockState(wall).isAir(),
                "The wall stands: ram " + ram.position() + " state " + ram.state() + " crew " + ram.crew.size() + " pushers " + Sieges.pushers(ram))).thenExecute(() -> {
            done(c.s);
            Sieges.discardAll(c.s.level().getServer(), c.battle);
        }).thenSucceed();
    }

    /** 진영에서 나온 무기는 거두면 절반을 돌려주고 몸도 사라진다. */
    @GameTest(template = EMPTY, batch = "worldSiegeCamp", timeoutTicks = 200)
    public static void engineOutIsRefundedByHalf(GameTestHelper helper) {
        Siegecraft c = siegecraft(helper);
        c.s.player().getInventory().clearContent();
        siegeGoods(c.s.player(), 10, 0, 0);
        BlockPos spot = siegeFloor(c.s, 3);
        c.s.check(Sieges.place(c.s.player(), c.battle, Engine.LADDER, new int[]{spot.getX(), spot.getY(), spot.getZ()}, 0), "The ladder was not reserved");
        SiegeEngine ladder = c.stand(Engine.LADDER, spot, 0);
        c.battle.engines.remove(ladder.siege);
        ladder.siege = c.battle.engines.get(0);
        ladder.siege.state = Battle.Siege.State.OUT;
        c.s.check(Sieges.stock(c.s.player())[0] == 4, "The ladder did not cost six logs");
        c.s.check(Sieges.cancel(c.s.player(), c.battle, ladder.siege.id), "The ladder was not taken back");
        c.s.check(Sieges.stock(c.s.player())[0] == 7 && ladder.isRemoved(), "Half was not given back");
        // 싸움이 끝나면 남은 것은 치우고 절반을 준다
        c.stand(Engine.LADDER, spot, 0);
        Sieges.discardAll(c.s.level().getServer(), c.battle);
        Sieges.end(c.s.player(), c.battle, true);
        c.s.check(Sieges.stock(c.s.player())[0] == 10 && c.battle.engines.isEmpty() && c.body() == null, "The end did not clear the field");
        done(c.s);
        helper.succeed();
    }

    /** 도끼는 두 배로 아프고, 불은 꺼지며, 같은 편은 때리지 못한다. 명령을 받은 병사는 무기를 놓는다. */
    @GameTest(template = EMPTY, batch = "worldSiegeHurt", timeoutTicks = 200)
    public static void axesHurtEnginesTwice(GameTestHelper helper) {
        Siegecraft c = siegecraft(helper);
        BlockPos at = c.s.player().blockPosition();
        SiegeEngine ram = c.stand(Engine.RAM, at.offset(3, 0, 0), 0);
        Soldier foe = foeAt(c.s, c.battle, 6, c.enemy);
        foe.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        ram.hurt(c.s.level().damageSources().mobAttack(foe), 5);
        c.s.check(ram.siege.health == 115, "A sword blow took " + (120 - ram.siege.health));
        foe.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        ram.hurt(c.s.level().damageSources().mobAttack(foe), 5);
        c.s.check(ram.siege.health == 105, "An axe blow did not count twice: " + ram.siege.health);
        c.s.check(!ram.hurt(c.s.level().damageSources().playerAttack(c.s.player()), 5) && ram.siege.health == 105, "The owner hurt the ram");
        Trooper pusher = placed(c.s, c.battle, c.me, Battle.Role.MELEE, at.offset(3, 0, -2));
        Sieges.step(c.s.player(), c.battle);
        c.s.check(ram.crew.contains(pusher) && pusher.pushing == ram, "Nobody took the ram");
        Battles.command(c.s.player(), c.battle, Battle.Order.DEFEND, new int[]{pusher.getId()}, 0, null, -1);
        Sieges.step(c.s.player(), c.battle);
        c.s.check(ram.crew.isEmpty() && pusher.pushing == null, "The ordered soldier kept the ram");
        ram.hurt(c.s.level().damageSources().mobAttack(foe), 500);
        c.s.check(ram.isRemoved() && ram.siege.state == Battle.Siege.State.LOST, "The ram did not break");
        Sieges.discardAll(c.s.level().getServer(), c.battle);
        foe.discard();
        done(c.s);
        helper.succeed();
    }

    /** 투석기의 돌은 겨눈 적에게 떨어지고 우리 편은 다치지 않는다. */
    @GameTest(template = EMPTY, batch = "worldSiegeStone", timeoutTicks = 600)
    public static void catapultHitsTheFoeOnly(GameTestHelper helper) {
        Siegecraft c = siegecraft(helper);
        BlockPos at = c.s.player().blockPosition();
        // 돌이 천장에 닿지 않게 방의 지붕을 걷는다
        for (int x = -14; x <= 14; x++) {
            for (int z = -2; z <= 2; z++) {
                for (int y = 3; y <= 8; y++) {
                    c.s.level().setBlock(at.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        SiegeEngine[] catapult = {null};
        Soldier[] foe = {null};
        Trooper[] mate = {null};
        float[] before = new float[2];
        helper.runAfterDelay(40, () -> {
            catapult[0] = c.stand(Engine.CATAPULT, at.offset(-12, 0, 0), 6);
            placed(c.s, c.battle, c.me, Battle.Role.MELEE, at.offset(-14, 0, 0));
            foe[0] = foeAt(c.s, c.battle, 13, c.enemy);
            foe[0].setNoAi(true);
            mate[0] = placed(c.s, c.battle, c.me, Battle.Role.HEALER, foe[0].blockPosition().offset(-1, 0, 0));
            mate[0].setNoAi(true);
            before[0] = foe[0].getHealth();
            before[1] = mate[0].getHealth();
        });
        for (int i = 5; i < 58; i++) {
            helper.runAfterDelay(i * 10L, () -> {
                if (catapult[0] != null) {
                    Sieges.step(c.s.player(), c.battle);
                }
            });
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(foe[0] != null && (foe[0].getHealth() < before[0] || !foe[0].isAlive() || foe[0].down > 0),
                    "No stone fell on the foe: " + (catapult[0] == null ? "" : "crew " + catapult[0].crew.size() + " pushers " + Sieges.pushers(catapult[0]) + " tick " + catapult[0].tickCount));
            helper.assertTrue(mate[0].getHealth() == before[1], "The stone hurt our own");
            Sieges.discardAll(c.s.level().getServer(), c.battle);
            foe[0].discard();
            done(c.s);
        });
    }

    /** 병사는 높은 곳의 적에게 사다리로 오른다. */
    @GameTest(template = EMPTY, batch = "worldSiegeLadder", timeoutTicks = 500)
    public static void soldierClimbsTheLadder(GameTestHelper helper) {
        Siegecraft c = siegecraft(helper);
        BlockPos at = c.s.player().blockPosition();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 4; z++) {
                for (int y = 0; y < 5; y++) {
                    c.s.level().setBlock(at.offset(3 + x, y, 2 + z), Blocks.STONE.defaultBlockState(), 3);
                }
            }
        }
        c.stand(Engine.LADDER, at.offset(4, 0, 1), 0);
        Soldier foe = foeAt(c.s, c.battle, 6, c.enemy);
        foe.setNoAi(true);
        foe.moveTo(at.getX() + 4.5, at.getY() + 5, at.getZ() + 5.5);
        Trooper trooper = placed(c.s, c.battle, c.me, Battle.Role.MELEE, at.offset(4, 0, -3));
        c.run(helper, 45, true);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(trooper.getY() >= at.getY() + 5,
                "The soldier did not climb: " + trooper.position().subtract(Vec3.atLowerCornerOf(at)) + " climbing " + (trooper.climbing != null) + " target " + trooper.getTarget() + " foe " + foe.position().subtract(Vec3.atLowerCornerOf(at)))).thenExecute(() -> {
            Sieges.discardAll(c.s.level().getServer(), c.battle);
            foe.discard();
            done(c.s);
        }).thenSucceed();
    }

    /** 규칙이 꺼지면 공성 무기는 블록을 치지 않는다. 규칙은 한 틱 안에서 끄고 바로 다시 켠다. 다른 시험이 같은 틱에 규칙을 보지 않게 하려는 것이다. */
    @GameTest(template = EMPTY, batch = "worldSiegeGriefing", timeoutTicks = 200)
    public static void griefingRuleStopsTheSiegeFromBreakingBlocks(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        Land enemy = land(s, 900, Scale.TOWN);
        s.ok(Wars.declare(s.player(), enemy, false));
        Battle battle = field(s, enemy.relation(me).war);
        BlockPos wall = s.player().blockPosition().offset(0, 0, 2);
        s.level().setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
        var rule = s.level().getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        rule.set(false, s.level().getServer());
        boolean off = Sieges.breakable(s.level(), wall, battle);
        rule.set(true, s.level().getServer());
        boolean on = Sieges.breakable(s.level(), wall, battle);
        s.check(!off && on, "The griefing rule did not decide the wall (off " + off + ", on " + on + ")");
        done(s);
        helper.succeed();
    }

    // ---- 플레이어끼리의 싸움 ----

    /** 가짜 플레이어를 상대로 세운 싸움 둘. 공격한 쪽은 시험의 플레이어이고, 두 쪽은 서로 짝 지어 있다. */
    private record Duel(Scene s, FakePlayer rival, Rivalry rivalry, Battle mine, Battle theirs) {
        /** 싸움을 한 걸음 옮긴다. 두 플레이어가 모두 접속해 있는 것으로 친다. */
        void step() {
            Battles.fightRival(s.level().getServer(), rivalry, s.player(), rival);
        }
    }

    private static Duel duel(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        FakePlayer rival = FakePlayerFactory.get(s.level(), new GameProfile(UUID.randomUUID(), "Duelist"));
        rival.setPos(s.player().getX(), s.player().getY(), s.player().getZ());
        BlockPos at = s.player().blockPosition();
        String dim = s.level().dimension().location().toString();
        Rivalry rivalry = new Rivalry(me, rival.getUUID(), Rivalry.Stake.GOLD);
        rivalry.state = Rivalry.State.WAR;
        Battle mine = new Battle(Battle.Kind.RIVAL, dim, at.getX(), at.getY(), at.getZ(), 1);
        Battle theirs = new Battle(Battle.Kind.RIVAL, dim, at.getX(), at.getY(), at.getZ(), 1);
        for (Battle battle : List.of(mine, theirs)) {
            battle.phase = Battle.Phase.FIGHT;
            battle.ticks = 0;
        }
        mine.rival = theirs;
        theirs.rival = mine;
        mine.lord = rival.getUUID();
        theirs.lord = me;
        theirs.asked = true;
        rivalry.attackerBattle = mine;
        rivalry.defenderBattle = theirs;
        return new Duel(s, rival, rivalry, mine, theirs);
    }

    /** 걸고 거절하면 싸움이 없고, 건 사람의 답만 지워진다. */
    @GameTest(template = EMPTY, batch = "worldDuelRefuse", timeoutTicks = 100)
    public static void duelRefusedStartsNoFight(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        FakePlayer rival = FakePlayerFactory.get(s.level(), new GameProfile(UUID.randomUUID(), "Refused"));
        // 다스리는 곳이 있어야 왕이고, 왕이어야 세계 화면에 나온다
        rival.setPos(s.center().getX() + 1500, s.center().getY(), s.center().getZ());
        s.level().getChunk(rival.blockPosition());
        s.check(IColonyManager.getInstance().createColony(s.level(), rival.blockPosition(), rival, "Refuseton", "Medieval Oak") != null, "No second colony");
        BlockPos at = s.player().blockPosition();
        Rivalry rivalry = new Rivalry(rival.getUUID(), me, Rivalry.Stake.GOLD);
        rivalry.state = Rivalry.State.WAR;
        rivalry.call = new Rivalry.Call(rival.getUUID(), s.level().dimension().location().toString(), at.getX(), at.getY(), at.getZ(),
                s.level().getServer().overworld().getGameTime() + 3600);
        world(s).rivalries.add(rivalry);
        press(s, "world", "player:" + rival.getUUID(), "rally_refuse", "");
        s.check(rivalry.call == null && rivalry.attackerBattle == null && rivalry.defenderBattle == null, "Refusing started a fight");
        s.check(rivalry.state == Rivalry.State.WAR, "Refusing ended the war");
        done(s);
    }

    /** 걸고 응하면 두 쪽에 싸움이 생기고, 시민은 여행을 떠난다. */
    @GameTest(template = EMPTY, batch = "worldDuelAccept", timeoutTicks = 100)
    public static void duelAcceptedSendsCitizensAndEndsWhenRetreated(GameTestHelper helper) {
        Scene s = DynastyGameTests.scene(helper);
        s.ok(PlayerService.found(s.player(), "Lion", false, false));
        UUID me = s.player().getUUID();
        ICitizenData first = guard(s, "Duel Guard", false);
        FakePlayer rival = FakePlayerFactory.get(s.level(), new GameProfile(UUID.randomUUID(), "Accepter"));
        rival.setPos(s.player().getX(), s.player().getY(), s.player().getZ());
        BlockPos at = s.player().blockPosition();
        Rivalry rivalry = new Rivalry(me, rival.getUUID(), Rivalry.Stake.GOLD);
        rivalry.state = Rivalry.State.WAR;
        rivalry.call = new Rivalry.Call(me, s.level().dimension().location().toString(), at.getX(), at.getY(), at.getZ(),
                s.level().getServer().overworld().getGameTime() + 3600);
        world(s).rivalries.add(rivalry);
        Battles.beginRival(s.level().getServer(), rivalry, rival);
        s.check(rivalry.attackerBattle != null && rivalry.defenderBattle != null, "The fight did not start");
        s.check(rivalry.attackerBattle.rival == rivalry.defenderBattle && rivalry.defenderBattle.rival == rivalry.attackerBattle, "The sides were not paired");
        s.check(rivalry.call == null, "The call was kept");
        s.check(s.colony().getTravellingManager().isTravelling(first.getId()) && rivalry.attackerBattle.troops.size() == 1, "The guard did not go out");
        // 이긴 쪽 없이 공격한 쪽이 물러나면 싸움이 끝나고 시민이 돌아온다
        rivalry.attackerBattle.order = Battle.Order.RETREAT;
        Battles.fightRival(s.level().getServer(), rivalry, s.player(), rival);
        s.check(rivalry.attackerBattle == null && rivalry.defenderBattle == null, "The retreat did not end the fight");
        s.check(!s.colony().getTravellingManager().isTravelling(first.getId()), "The guard did not come home");
        s.check(rivalry.score(rival.getUUID()) == 17, "The rival did not gain 17: " + rivalry.war.score);
        done(s);
    }

    /** 맞은편의 병사끼리 서로 친다. 같은 편은 고르지 않고 다치지 않는다. */
    @GameTest(template = EMPTY, batch = "worldDuelFight", timeoutTicks = 800)
    public static void duelSoldiersFightTheRivalNotOurs(GameTestHelper helper) {
        Duel d = duel(helper);
        Scene s = d.s();
        BlockPos at = s.player().blockPosition();
        Trooper mate = placed(s, d.mine(), s.player().getUUID(), Battle.Role.MELEE, at.offset(-4, 0, 0));
        Trooper mine = placed(s, d.mine(), s.player().getUUID(), Battle.Role.MELEE, at.offset(2, 0, 0));
        Trooper enemy = placed(s, d.theirs(), d.rival().getUUID(), Battle.Role.MELEE, at.offset(4, 0, 0));
        float enemyBefore = enemy.getHealth();
        float mateBefore = mate.getHealth();
        for (int i = 1; i <= 60; i++) {
            helper.runAfterDelay(i * 10L, d::step);
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(enemy.getHealth() < enemyBefore || enemy.down > 0 || !enemy.isAlive(), "The rival soldier was not hurt");
            helper.assertTrue(mate.getHealth() == mateBefore && mine.getTarget() != mate, "Our own soldier was hurt or chosen");
            done(s);
        });
    }

    /** 궁수의 화살은 상대 병사를 맞히고 같은 편은 맞히지 않는다. */
    @GameTest(template = EMPTY, batch = "worldDuelArcher", timeoutTicks = 800)
    public static void duelArrowsHitTheRivalOnly(GameTestHelper helper) {
        Duel d = duel(helper);
        Scene s = d.s();
        BlockPos at = s.player().blockPosition();
        Trooper mate = placed(s, d.mine(), s.player().getUUID(), Battle.Role.MELEE, at.offset(3, 0, 2));
        placed(s, d.mine(), s.player().getUUID(), Battle.Role.ARCHER, at.offset(-2, 0, 0));
        Trooper enemy = placed(s, d.theirs(), d.rival().getUUID(), Battle.Role.MELEE, at.offset(8, 0, 0));
        enemy.setNoAi(true);
        float enemyBefore = enemy.getHealth();
        for (int i = 1; i <= 60; i++) {
            helper.runAfterDelay(i * 10L, d::step);
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(enemy.getHealth() < enemyBefore || enemy.down > 0 || !enemy.isAlive(), "No arrow hit the rival soldier");
            helper.assertTrue(mate.getLastDamageSource() == null || !(mate.getLastDamageSource().getDirectEntity() instanceof TrooperArrow), "An arrow hit our own soldier");
            done(s);
        });
    }

    /** 후퇴하면 상대가 17을 얻고 싸움이 사라진다. */
    @GameTest(template = EMPTY, batch = "worldDuelRetreat", timeoutTicks = 100)
    public static void duelRetreatGivesTheRivalSeventeen(GameTestHelper helper) {
        Duel d = duel(helper);
        Scene s = d.s();
        world(s).rivalries.add(d.rivalry());
        d.mine().order = Battle.Order.RETREAT;
        d.step();
        s.check(d.rivalry().attackerBattle == null && d.rivalry().defenderBattle == null, "The retreat did not end the fight");
        s.check(d.rivalry().score(d.rival().getUUID()) == 17 && d.rivalry().score(s.player().getUUID()) == -17, "The retreat was not a half loss: " + d.rivalry().war.score);
        done(s);
    }

    /** 쓰러진 채 60초가 지나면 가두지 않고 일으킨 뒤 싸움에서 진다. */
    @GameTest(template = EMPTY, batch = "worldDuelDown", timeoutTicks = 100)
    public static void duelDownedTooLongLosesWithoutCapture(GameTestHelper helper) {
        Duel d = duel(helper);
        Scene s = d.s();
        UUID me = s.player().getUUID();
        WorldData data = world(s);
        data.rivalries.add(d.rivalry());
        // 쓰러진 뒤 60초(1200틱)가 지난 것으로 둔다
        Jail jail = new Jail(null, s.level().getServer().overworld().getGameTime() - 1200);
        jail.rival = true;
        data.jailed.put(me, jail);
        Downing.step(s.player(), jail);
        s.check(!data.jailed.containsKey(me) && !jail.captured, "The downed player was captured");
        s.check(d.rivalry().attackerBattle == null && d.rivalry().score(d.rival().getUUID()) == 35, "The downed side did not lose: " + d.rivalry().war.score);
        done(s);
    }

    /** 싸움은 저장하고 읽어도 이어지고, 한쪽이 접속을 끊으면 멈췄다가 3600틱 뒤에 그 쪽이 물러난다. */
    @GameTest(template = EMPTY, batch = "worldDuelSave", timeoutTicks = 100)
    public static void duelSavesAndEndsWhenTheAbsentStaysAway(GameTestHelper helper) {
        Duel d = duel(helper);
        Scene s = d.s();
        UUID me = s.player().getUUID();
        MinecraftServer server = s.level().getServer();
        world(s).rivalries.add(d.rivalry());
        Rivalry copy = WorldData.load(world(s).save(new CompoundTag(), s.level().registryAccess()), s.level().registryAccess()).rivalries.get(0);
        s.check(copy.attackerBattle != null && copy.defenderBattle != null && copy.attackerBattle.rival == copy.defenderBattle
                && me.equals(copy.defenderBattle.lord) && d.rival().getUUID().equals(copy.attackerBattle.lord), "The fight was not saved and linked");
        Battles.fightRival(server, d.rivalry(), s.player(), null);
        s.check(d.rivalry().attackerBattle != null && d.rivalry().absentAt >= 0, "The fight did not stop while one side was away");
        d.rivalry().absentAt = server.getTickCount() - 3600;
        Battles.fightRival(server, d.rivalry(), s.player(), null);
        s.check(d.rivalry().attackerBattle == null && d.rivalry().score(me) == 17, "The absent side did not lose: " + d.rivalry().war.score);
        done(s);
    }

    /** 투석기의 돌은 상대 병사를 맞히고 같은 편은 맞히지 않는다. */
    @GameTest(template = EMPTY, batch = "worldDuelStone", timeoutTicks = 600)
    public static void duelCatapultHitsTheRivalOnly(GameTestHelper helper) {
        Duel d = duel(helper);
        Scene s = d.s();
        BlockPos at = s.player().blockPosition();
        // 돌이 천장에 닿지 않게 방의 지붕을 걷는다
        for (int x = -14; x <= 14; x++) {
            for (int z = -2; z <= 2; z++) {
                for (int y = 3; y <= 8; y++) {
                    s.level().setBlock(at.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        SiegeEngine[] catapult = {null};
        Trooper[] foe = {null};
        Trooper[] mate = {null};
        float[] before = new float[2];
        helper.runAfterDelay(40, () -> {
            Battle.Siege siege = new Battle.Siege(d.mine().nextEngine++, Engine.CATAPULT, new int[]{at.getX() - 12, at.getY(), at.getZ()}, 6, false);
            d.mine().engines.add(siege);
            catapult[0] = Sieges.spawn(s.level(), d.mine(), siege, at.getX() - 12 + 0.5, at.getZ() + 0.5, s.player().getUUID(), Vec3.atBottomCenterOf(at.offset(-12, 0, 0)));
            catapult[0].setState(SiegeEngine.READY);
            placed(s, d.mine(), s.player().getUUID(), Battle.Role.MELEE, at.offset(-14, 0, 0));
            foe[0] = placed(s, d.theirs(), d.rival().getUUID(), Battle.Role.MELEE, at.offset(13, 0, 0));
            foe[0].setNoAi(true);
            mate[0] = placed(s, d.mine(), s.player().getUUID(), Battle.Role.HEALER, foe[0].blockPosition().offset(-1, 0, 0));
            mate[0].setNoAi(true);
            before[0] = foe[0].getHealth();
            before[1] = mate[0].getHealth();
        });
        for (int i = 5; i < 58; i++) {
            helper.runAfterDelay(i * 10L, () -> {
                if (catapult[0] != null) {
                    Sieges.step(s.player(), d.mine());
                }
            });
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(foe[0] != null && (foe[0].getHealth() < before[0] || !foe[0].isAlive() || foe[0].down > 0), "No stone fell on the rival soldier");
            helper.assertTrue(mate[0].getHealth() == before[1], "The stone hurt our own");
            Sieges.discardAll(s.level().getServer(), d.mine());
            foe[0].discard();
            done(s);
        });
    }
}
