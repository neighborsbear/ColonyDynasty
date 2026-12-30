package com.neighborsbear.colonydynasty.gametest;

import java.util.stream.Collectors;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.conczin.mca.server.world.data.PlayerSaveData;
import com.neighborsbear.colonydynasty.world.Skills;
import com.neighborsbear.colonydynasty.core.DynastyState;
import com.neighborsbear.colonydynasty.core.Habits;
import com.neighborsbear.colonydynasty.world.Nursery;
import com.neighborsbear.colonydynasty.world.Cradles;
import com.neighborsbear.colonydynasty.world.Adoptions;
import com.neighborsbear.colonydynasty.platform.Ids;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.core.registries.BuiltInRegistries;
import com.neighborsbear.colonydynasty.world.Board;
import com.neighborsbear.colonydynasty.world.Schooling;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Faction;
import com.neighborsbear.colonydynasty.core.Lines;
import com.neighborsbear.colonydynasty.core.Personality;
import com.neighborsbear.colonydynasty.core.Trait;
import com.neighborsbear.colonydynasty.core.Whim;
import com.neighborsbear.colonydynasty.world.Whims;
import com.neighborsbear.colonydynasty.core.Youth;
import java.lang.reflect.Method;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Field;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import com.minecolonies.core.entity.ai.minimal.EntityAICitizenChild;
import com.minecolonies.api.blocks.ModBlocks;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.entity.citizen.Skill;
import com.minecolonies.api.tileentities.AbstractTileEntityColonyBuilding;
import com.minecolonies.api.util.WorldUtil;
import com.minecolonies.core.colony.buildings.modules.WorkerBuildingModule;
import com.minecolonies.core.colony.managers.ReproductionManager;
import com.mojang.authlib.GameProfile;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.compat.McaBridge;
import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.Court;
import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.Deed;
import com.neighborsbear.colonydynasty.core.Genome;
import com.neighborsbear.colonydynasty.core.Heredity;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Servant;
import com.neighborsbear.colonydynasty.core.Petition;
import com.neighborsbear.colonydynasty.core.RealmDeed;
import com.neighborsbear.colonydynasty.platform.Ids;
import com.neighborsbear.colonydynasty.platform.ItemActions;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModItems;
import com.neighborsbear.colonydynasty.world.Archive;
import com.neighborsbear.colonydynasty.world.CourtService;
import com.neighborsbear.colonydynasty.world.DynastyData;
import com.neighborsbear.colonydynasty.world.Families;
import com.neighborsbear.colonydynasty.world.DynastyService;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import com.neighborsbear.colonydynasty.world.Looks;
import com.neighborsbear.colonydynasty.world.PersonHolder;
import com.neighborsbear.colonydynasty.world.PlayerService;
import com.neighborsbear.colonydynasty.world.Realm;
import com.neighborsbear.colonydynasty.world.SocialService;
import com.neighborsbear.colonydynasty.world.Texts;
import com.neighborsbear.colonydynasty.world.Views;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.HashMap;
import com.neighborsbear.colonydynasty.world.Whereabouts;
import net.minecraft.server.MinecraftServer;
import java.util.List;
import java.util.UUID;

/** 게임 안 자동 테스트. ./gradlew runGameTestServer 로 돌린다. 배포 jar에는 들어가지 않는다.
 * 옆 테스트의 정착지가 땅을 먼저 차지하지 않도록 batch를 나눠 하나씩 돌린다. */
@GameTestHolder(ColonyDynasty.MOD_ID)
@PrefixGameTestTemplate(false)
public class DynastyGameTests {
    static final String EMPTY = "gametest_empty";
    /** 시험장 지붕의 높이. */
    private static final int ROOF = 10;
    private static int players;

    /** 테스트마다 새로 만드는 정착지. */
    record Scene(GameTestHelper helper, ServerLevel level, FakePlayer player, IColony colony, DynastyData data, BlockPos center) {
        ICitizenData citizen(String name, boolean female) {
            ICitizenData citizen = Citizens.create(colony, name, female, false, null);
            Citizens.spawn(colony, citizen, center.offset(2, 0, 2));
            return citizen;
        }

        Person person(ICitizenData citizen) {
            return Citizens.person(data, citizen);
        }

        House house() {
            return data.state.houseOf(Citizens.key(colony));
        }

        void check(boolean condition, String message) {
            if (!condition) {
                // 정착지가 남으면 뒤의 시험이 모두 실패한다
                IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, level);
                helper.fail(message);
            }
        }

        void ok(DynastyService.Result result) {
            check(result.success(), "Expected success: " + result.message());
        }

        void refused(DynastyService.Result result) {
            check(!result.success(), "Expected refusal: " + result.message());
        }

        void done() {
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, level);
            helper.succeed();
        }
    }

    static Scene scene(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(BlockPos.ZERO);
        for (int x = -16; x <= 48; x += 16) {
            for (int z = -16; z <= 48; z += 16) {
                awaitChunk(helper, corner.offset(x, 0, z));
            }
        }
        // 시험장은 땅속에 있다. 자갈이나 용암이 들어와 시민의 길을 막지 않게 돌로 감싼다
        for (int x = -1; x <= 32; x++) {
            for (int z = -1; z <= 32; z++) {
                for (int y = 1; y <= ROOF; y++) {
                    boolean shell = x < 0 || z < 0 || x > 31 || z > 31 || y == 1 || y == ROOF;
                    level.setBlock(corner.offset(x, y, z), (shell ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
                }
            }
        }
        BlockPos center = helper.absolutePos(new BlockPos(16, 2, 16));
        String name = "Tester" + players++;
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.setPos(center.getX(), center.getY(), center.getZ());
        // 시간이 다 되어 실패한 앞의 시험은 정착지를 치우지 못한다
        IColony left = IColonyManager.getInstance().getColonyByPosFromWorld(level, center);
        if (left != null) {
            IColonyManager.getInstance().deleteColonyByWorld(left.getID(), false, level);
        }
        IColony colony = IColonyManager.getInstance().createColony(level, center, player, "Testville", "Medieval Oak");
        if (colony == null) {
            helper.fail("Colony was not created");
        }
        colony.getCitizenManager().setMaxCitizens(50);
        return new Scene(helper, level, player, colony, DynastyData.get(level.getServer()), center);
    }

    /** MineColonies가 불러온 것으로 볼 때까지 청크를 기다린다. 그 전에 세운 건물은 블록 엔티티를 찾지 못한다. */
    private static void awaitChunk(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        level.getChunkAt(pos);
        long end = System.nanoTime() + 10_000_000_000L;
        while (!WorldUtil.isBlockLoaded(level, pos)) {
            if (System.nanoTime() > end) {
                helper.fail("Chunk was not loaded at " + pos);
            }
            if (!level.getChunkSource().pollTask()) {
                Thread.yield();
            }
        }
    }

    private static Genome genome(int base, int grade) {
        return new Genome(new int[]{base, base, base, base}, new int[]{grade, grade, grade, grade});
    }

    /** 재능을 정해 놓은 시민. */
    static ICitizenData gifted(Scene s, String name, boolean female, int base, int grade) {
        ICitizenData citizen = s.citizen(name, female);
        UUID id = UUID.randomUUID();
        Person person = s.data.state.addWild(id, name, female, false, genome(base, grade));
        person.colony = Citizens.key(s.colony);
        ((PersonHolder) citizen).colonydynasty$setPerson(id);
        return citizen;
    }

    private static IBuilding home(Scene s, BlockPos pos) {
        return hut(s, pos, ModBlocks.blockHutHome.defaultBlockState());
    }

    static IBuilding hut(Scene s, BlockPos pos, BlockState block) {
        s.level.setBlockAndUpdate(pos, block);
        AbstractTileEntityColonyBuilding entity = (AbstractTileEntityColonyBuilding) s.level.getBlockEntity(pos);
        IBuilding building = s.colony.getServerBuildingManager().addNewBuilding(entity, s.level);
        building.setBuildingLevel(5);
        return building;
    }

    /** 실제 MineColonies 출생이 재능, 가문, 외형으로 이어진다. */
    @GameTest(template = EMPTY, batch = "birthInheritsBloodline")
    public static void birthInheritsBloodline(GameTestHelper helper) {
        Scene s = scene(helper);
        ICitizenData father = gifted(s, "Adam Oak", false, 95, 3);
        ICitizenData mother = gifted(s, "Eve Birch", true, 95, 3);
        s.ok(DynastyService.found(father, null));
        s.check(s.house().name.equals("Oak"), "House name was " + s.house().name);
        s.ok(DynastyService.marry(father, mother));
        IBuilding home = home(s, s.center.offset(6, 0, 6));
        var living = home.getFirstModuleOccurance(com.minecolonies.core.colony.buildings.modules.LivingBuildingModule.class);
        living.assignCitizen(father);
        living.assignCitizen(mother);
        s.colony.getCitizenManager().setMaxCitizens(50);

        int before = s.house().prestige;
        ((ReproductionManager) s.colony.getReproductionManager()).trySpawnChild();
        ICitizenData child = s.colony.getCitizenManager().getCitizens().stream().filter(ICitizenData::isChild).findFirst().orElse(null);
        s.check(child != null, "No child was born");
        Person person = s.person(child);
        s.check(person.parents().toList().containsAll(List.of(s.person(father).id, s.person(mother).id)), "Wrong parents");
        s.check(s.house().id.equals(person.house) && person.houseGeneration == 2, "Child is not in the house");
        s.check(s.house().prestige > before, "No prestige for the birth");
        s.check(child.getCitizenSkillHandler().getLevel(Skill.Strength) >= 10, "Weak child: " + child.getCitizenSkillHandler().getLevel(Skill.Strength));
        s.check(child.getName().endsWith(" Oak"), "The child does not carry the house name: " + child.getName());
        s.check(person.id.equals(s.data.state.heir(s.house()).id), "The child is not the heir");

        // 아이의 외형은 두 부모의 유전자 사이에서 나온다
        CompoundTag a = Looks.of(s.data, s.level, father);
        CompoundTag b = Looks.of(s.data, s.level, mother);
        CompoundTag c = Looks.of(s.data, s.level, child);
        for (String gene : List.of("GeneSize", "GeneMelanin", "GeneSkin", "GeneEumelanin")) {
            float low = Math.min(a.getFloat(gene), b.getFloat(gene)) - 0.11f;
            float high = Math.max(a.getFloat(gene), b.getFloat(gene)) + 0.11f;
            s.check(c.contains(gene) && c.getFloat(gene) >= low && c.getFloat(gene) <= high, gene + " was not inherited: " + a.getFloat(gene) + ", " + b.getFloat(gene) + " -> " + c.getFloat(gene));
        }
        s.check(c.getString("Clothes").contains("child"), "The child wears " + c.getString("Clothes"));
        s.check(c.equals(Looks.of(s.data, s.level, child)), "Looks change every time");
        // 일터가 없으면 MineColonies가 직업을 바로 거둬 간다
        IBuilding farm = hut(s, s.center.offset(-6, 0, 6), ModBlocks.blockHutFarmer.defaultBlockState());
        s.check(farm.getFirstModuleOccurance(WorkerBuildingModule.class).assignCitizen(mother), "The farm did not hire");
        String clothes = Looks.of(s.data, s.level, mother).getString("Clothes");
        s.check(clothes.contains("farmer"), "The farmer wears " + clothes);

        int prestige = s.house().prestige;
        child.setIsChild(false);
        s.check(s.house().prestige == prestige + 5, "Coming of age gave no prestige");
        s.check(Texts.overview(s.colony, s.data.state, s.house()).size() >= 7, "Overview is incomplete");
        s.check(Texts.members(s.colony, s.data.state, s.house()).size() == 3, "Members list is wrong");
        s.done();
    }

    /** 시민의 신원은 저장, 불러오기, 시민 id 재사용을 견딘다. */
    @GameTest(template = EMPTY, batch = "identitySurvivesSaving")
    public static void identitySurvivesSaving(GameTestHelper helper) {
        Scene s = scene(helper);
        ICitizenData citizen = s.citizen("Ida Ash", true);
        s.ok(DynastyService.found(citizen, "Ashford"));
        Person person = s.person(citizen);
        CompoundTag saved = citizen.serializeNBT(s.level.registryAccess());
        ICitizenData other = s.citizen("Otto Elm", false);
        other.deserializeNBT(s.level.registryAccess(), saved);
        s.check(person.id.equals(((PersonHolder) other).colonydynasty$getPerson()), "Person id was not saved with the citizen");

        DynastyData copy = DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess());
        House house = copy.state.houseOf(Citizens.key(s.colony));
        Person loaded = copy.state.person(person.id);
        s.check(house != null && house.name.equals("Ashford") && person.id.equals(house.ruler), "House was not saved");
        s.check(loaded.name.equals("Ida Ash") && loaded.female && loaded.genome.total() == person.genome.total()
                && loaded.colony.equals(person.colony) && loaded.houseGeneration == 1, "Person was not saved");
        s.done();
    }

    /** 호감도 기록은 같은 날 같은 까닭을 합치고, 저장했다가 다시 읽어도 남는다. */
    @GameTest(template = EMPTY, batch = "opinionLogMerges")
    public static void opinionLogMerges(GameTestHelper helper) {
        Scene s = scene(helper);
        Bond.clock = 3;
        UUID player = UUID.randomUUID();
        UUID person = UUID.randomUUID();
        Bond bond = new Bond(0);
        bond.change(5, "deed.colonydynasty.gift");
        bond.change(3, "deed.colonydynasty.gift");
        s.check(bond.notes.size() == 1 && bond.notes.get(0).amount() == 8 && bond.notes.get(0).times() == 2, "Same day notes did not merge");
        s.data.bonds.computeIfAbsent(player, k -> new HashMap<>()).put(person, bond);
        DynastyData copy = DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess());
        Bond loaded = copy.bonds.get(player).get(person);
        s.check(loaded.notes.size() == 1 && loaded.notes.get(0).times() == 2 && loaded.notes.get(0).why().equals("deed.colonydynasty.gift"), "Notes were not saved");
        s.data.bonds.remove(player);
        s.done();
    }

    /** 실제 일로 연 혼례와 장례 사건은 세워지고, 답하면 끝난다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "courtEventsStandAndEnd")
    public static void courtEventsStandAndEnd(GameTestHelper helper) {
        Scene s = scene(helper);
        ICitizenData king = s.citizen("Rex Oak", false);
        s.ok(DynastyService.found(king, "Oakford"));
        Person bride = s.person(s.citizen("Ida Ash", true));
        Person groom = s.person(s.citizen("Otto Elm", false));
        Person dead = s.person(s.citizen("Mae Fir", true));
        House house = s.house();
        s.check(CourtService.raise(s.data, s.colony, CourtEvent.WEDDING, bride, groom) && house.court != null, "Wedding court did not open");
        s.check(CourtService.stands(s.data, s.colony, house), "Wedding court did not stand");
        s.ok(CourtService.answer(s.data, s.colony, house, s.player, 1, 0));
        s.check(house.court == null, "Answering the wedding did not end the court");
        dead.alive = false;
        s.check(CourtService.raise(s.data, s.colony, CourtEvent.MOURNING, bride, dead) && CourtService.stands(s.data, s.colony, house), "Mourning court did not stand");
        s.ok(CourtService.answer(s.data, s.colony, house, s.player, 1, 0));
        s.check(house.court == null, "Answering the mourning did not end the court");
        s.done();
    }

    /** 가문도 플레이어도 없는 아이는 배움의 때가 되어도 떼지 않는다. */
    @GameTest(template = EMPTY, batch = "playerlessChildNotWeaned")
    public static void playerlessChildNotWeaned(GameTestHelper helper) {
        Scene s = scene(helper);
        ICitizenData child = s.citizen("Lia Fern", true);
        child.setIsChild(true);
        s.check(!Schooling.wean(child), "A playerless child without a house was weaned");
        s.done();
    }

    /** 이름을 누를 수 있게 바꾼 글에는 누름 동작이 붙는다. */
    @GameTest(template = EMPTY, batch = "whereaboutsLinksNames")
    public static void whereaboutsLinksNames(GameTestHelper helper) {
        Scene s = scene(helper);
        ICitizenData citizen = s.citizen("Ida Ash", true);
        s.ok(DynastyService.found(citizen, "Ashford"));
        Component out = Whereabouts.link(s.data, s.colony, Component.translatable("message.colonydynasty.promised", "Ida Ash"));
        Object arg = ((TranslatableContents) out.getContents()).getArgs()[0];
        s.check(arg instanceof Component named && named.getStyle().getClickEvent() != null, "The name was not clickable");
        s.done();
    }

    /** 통치자가 실제로 죽으면 후계자가 즉위하고, 후계자가 없으면 공위가 된다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "deathPassesTheCrown")
    public static void deathPassesTheCrown(GameTestHelper helper) {
        Scene s = scene(helper);
        ICitizenData ruler = s.citizen("Rex Oak", false);
        s.ok(DynastyService.found(ruler, null));
        Person rulerPerson = s.person(ruler);
        UUID heirId = UUID.randomUUID();
        Person heir = s.data.state.addChild(heirId, "Finn Oak", false, genome(50, 0), rulerPerson, null);
        heir.charm = 1;
        heir.colony = Citizens.key(s.colony);
        ICitizenData heirCitizen = Citizens.create(s.colony, "Finn Oak", false, false, heirId);
        Citizens.spawn(s.colony, heirCitizen, s.center.offset(3, 0, 3));

        helper.runAfterDelay(5, () -> {
            ruler.getEntity().orElseThrow().die(s.level.damageSources().genericKill());
            s.check(!rulerPerson.alive, "Ruler is still alive in the records");
            s.check(heirId.equals(s.house().ruler), "The heir was not crowned");
            s.data.state.addPrestige(s.house(), 100 - s.house().prestige);
            heirCitizen.getEntity().orElseThrow().die(s.level.damageSources().genericKill());
            s.check(s.house().ruler == null && s.house().prestige == 70, "Crisis was wrong: " + s.house().prestige);
            s.ok(DynastyService.found(s.citizen("New Pine", true), null));
            s.check(s.house().name.equals("Pine"), "A new dynasty was not founded");
            s.done();
        });
    }

    /** 플레이어가 시민과 친해져 결혼하고 아이를 얻는다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "playerMarriesAndHasChild")
    public static void playerMarriesAndHasChild(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Lion", false, false));
        s.refused(PlayerService.found(s.player, "Tiger", false, false));
        Person me = s.data.played(s.player.getUUID());
        s.check(s.house().founder.equals(me.id) && s.house().ruler == null && s.data.state.regent(s.house()) == me, "The founder is not the regent");
        ICitizenData love = gifted(s, "Mira Reed", true, 60, 1);
        ICitizenData kid = Citizens.create(s.colony, "Tim Reed", false, true, null);
        Citizens.spawn(s.colony, kid, s.center.offset(3, 0, 3));

        helper.runAfterDelay(5, () -> {
            s.colony.getCitizenManager().setMaxCitizens(50);
            // 아이에게는 청혼과 입맞춤, 아이 가지기가 아예 나오지 않는다. 구애는 나이와 상관없다
            for (Deed deed : List.of(Deed.KISS, Deed.PROPOSE, Deed.CHILD)) {
                s.check(SocialService.obstacle(s.data, s.player, kid, deed).getString().isEmpty(), deed + " is offered for a child");
            }
            Bond bond = SocialService.bond(s.data, me, s.person(love));
            s.check(SocialService.obstacle(s.data, s.player, love, Deed.PROPOSE) != null, "Proposal allowed without affection");
            SocialService.act(s.player, love, Deed.CHAT);
            s.check(bond.talks == 1 && bond.opinion >= 0, "Chatting did nothing");
            s.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 2));
            SocialService.act(s.player, love, Deed.GIFT);
            s.check(bond.opinion >= 5 && s.player.getMainHandItem().getCount() == 1, "The gift had no effect");
            s.check(SocialService.obstacle(s.data, s.player, love, Deed.GIFT) != null, "Two gifts in a day");

            bond.opinion = 70;
            s.check(SocialService.obstacle(s.data, s.player, love, Deed.PROPOSE) != null, "Proposal allowed without a contract");
            s.player.getInventory().add(new ItemStack(ModItems.CONTRACT.get()));
            SocialService.act(s.player, love, Deed.PROPOSE);
            s.check(s.person(love).id.equals(me.partner) && me.id.equals(s.person(love).partner), "They are not married");
            s.check(!s.player.getInventory().contains(new ItemStack(ModItems.CONTRACT.get())), "The contract was not used up");
            s.refused(DynastyService.marry(love, gifted(s, "Rival Reed", false, 40, 0)));
            s.check(SocialService.withoutPlayersPartners(List.of(love, kid)).equals(List.of(kid)), "The spouse can still marry citizens");

            int fond = bond.opinion;
            bond.opinion = Bond.CHILD - 1;
            s.check(SocialService.obstacle(s.data, s.player, love, Deed.CHILD) != null, "A child is allowed with a low opinion");
            bond.opinion = fond;
            SocialService.act(s.player, love, Deed.CHILD);
            s.check(s.data.pregnancies.size() == 1, "No child is expected");
            s.data.pregnancies.replaceAll(p -> new DynastyData.Pregnancy(p.player(), p.spouse(), 0));
            PlayerService.tick(s.level.getServer());
            Person child = s.data.state.childrenOf(me.id).get(0);
            ICitizenData citizen = Citizens.find(s.colony, child.id);
            s.check(citizen != null && citizen.isChild() && citizen.getName().endsWith(" Lion") && citizen.getEntity().isPresent(), "The child is not a citizen of the house");
            s.check(child.parents().toList().contains(s.person(love).id) && child.houseGeneration == 2, "Wrong parents");
            s.check(s.house().ruler == null, "A child took the throne from the regent");
            citizen.setIsChild(false);
            s.check(child.id.equals(s.house().ruler), "The grown child was not crowned");
            Views.openTree(s.player, child);
            Views.sendCitizen(s.player, love, null);
            s.done();
        });
    }

    /** 가문의 아이는 아기 시절이 지나면 배우고, 다 배우면 어른이 된다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "childrenAreTaught")
    public static void childrenAreTaught(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Lion", false, false));
        Person me = s.data.played(s.player.getUUID());
        ICitizenData teacher = gifted(s, "Mira Reed", true, 80, 0);
        UUID id = UUID.randomUUID();
        Person child = s.data.state.addChild(id, "Ada Lion", true, genome(50, 0), me, null);
        child.adult = false;
        child.colony = Citizens.key(s.colony);
        ICitizenData kid = Citizens.create(s.colony, "Ada Lion", true, true, id);
        ICitizenData other = Citizens.create(s.colony, "Tim Reed", false, true, null);
        Citizens.spawn(s.colony, kid, s.center.offset(2, 0, 2));
        Citizens.spawn(s.colony, other, s.center.offset(3, 0, 3));
        helper.runAfterDelay(5, () -> {
            s.check(SocialService.obstacle(s.data, s.player, kid, Deed.RAISE) != null && child.youth == null, "An infant can be taught");
            s.check(SocialService.obstacle(s.data, s.player, other, Deed.RAISE).getString().isEmpty(), "Someone else's child can be taught");
            // MineColonies가 아이를 키우는 그대로 불러 본다
            s.check(!grow(kid) && kid.isChild() && child.youth != null, "The infant skipped childhood");
            s.check(!grow(kid) && kid.isChild(), "MineColonies ended the childhood");
            s.check(grow(other) && !other.isChild(), "A common child does not grow up");
            s.check(SocialService.obstacle(s.data, s.player, kid, Deed.RAISE) == null, "The child cannot be taught");

            long total = ModConfig.youthDays() * Life.DAY;
            Person tutor = s.person(teacher);
            child.youth.lesson = Aptitude.WIT;
            child.youth.tutor = tutor.id;
            PlayerService.tick(s.level.getServer());
            double once = child.learned[Aptitude.WIT.ordinal()];
            s.check(Math.abs(once - Youth.gain(80, PlayerService.INTERVAL, total)) < 1e-9 && child.learned[0] == 0, "Learned " + once);
            s.check(child.effective(Aptitude.WIT) == 50 && child.genome.effective(Aptitude.WIT) == 50, "Learned too fast");

            // 자라는 동안의 일
            child.youth.time = (long) (total * Youth.EVENTS[0]);
            PlayerService.tick(s.level.getServer());
            s.check(s.house().court == null && child.youth.events == 0, "Something happened while nobody was online");
            s.check(CourtService.open(s.data, s.colony, s.house(), CourtEvent.BEATEN) && s.house().court.people().equals(List.of(id)), "Nothing happened to the child");
            CourtEvent.Choice choice = CourtEvent.BEATEN.choices.get(0);
            double before = child.learned[0] + child.learned[1] + child.learned[2] + child.learned[3];
            s.ok(CourtService.answer(s.data, s.colony, s.house(), s.player, 0, 0));
            double after = child.learned[0] + child.learned[1] + child.learned[2] + child.learned[3];
            s.check(Math.abs(after - before - choice.growth().points()) < 1e-9, "The answer taught nothing");
            s.check(choice.growth().nature() == null || child.personality() == choice.growth().nature(), "The answer did not change the child");

            child.learned[Aptitude.WIT.ordinal()] = 15.5;
            child.nature = Personality.SHY;
            Person read = DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess()).state.person(id);
            s.check(read.youth != null && read.youth.time == child.youth.time && read.youth.lesson == Aptitude.WIT && tutor.id.equals(read.youth.tutor)
                    && read.effective(Aptitude.WIT) == 65 && read.personality() == Personality.SHY, "The childhood was not saved");

            Board.open(s.player, Board.Tab.YOUTH);
            int levels = kid.getCitizenSkillHandler().getLevel(Skill.Creativity);
            child.youth.time = total;
            PlayerService.tick(s.level.getServer());
            s.check(!kid.isChild() && !kid.getEntity().orElseThrow().isBaby() && child.adult && child.youth == null, "The child did not come of age");
            s.check("wit_2".equals(child.epithet) && kid.getCitizenSkillHandler().getLevel(Skill.Creativity) == Math.min(99, levels + 3), "Nickname " + child.epithet + ", levels " + levels + " to " + kid.getCitizenSkillHandler().getLevel(Skill.Creativity));
            s.check(s.house().court == null || !s.house().court.event().youth, "A childhood event outlived the childhood");
            s.done();
        });
    }

    /** MineColonies에서 다 자란 아이로 만들고 어른이 되는지 본다. */
    private static boolean grow(ICitizenData child) {
        try {
            EntityAICitizenChild ai = new EntityAICitizenChild((EntityCitizen) child.getEntity().orElseThrow());
            Field time = EntityAICitizenChild.class.getDeclaredField("aiActiveTime");
            time.setAccessible(true);
            time.setInt(ai, 1000000);
            Method grow = EntityAICitizenChild.class.getDeclaredMethod("tryGrowUp");
            grow.setAccessible(true);
            grow.invoke(ai);
            return !child.isChild();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
    }

    /** 시민이 플레이어를 따라오고, 기다리고, 돌려보내면 하던 일로 돌아간다. */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "citizensFollow")
    public static void citizensFollow(GameTestHelper helper) {
        Scene s = scene(helper);
        ICitizenData friend = s.citizen("Fay Reed", true);
        helper.runAfterDelay(10, () -> {
            Entity entity = friend.getEntity().orElseThrow();
            SocialService.act(s.player, friend, Deed.FOLLOW);
            s.check(SocialService.obstacle(s.data, s.player, friend, Deed.FOLLOW) != null && SocialService.obstacle(s.data, s.player, friend, Deed.RELEASE) == null, "Not following");
            s.player.setPos(s.center.getX() - 12, s.center.getY(), s.center.getZ() - 12);
            helper.runAfterDelay(200, () -> {
                s.check(entity.distanceTo(s.player) < 7, "The citizen did not follow: " + entity.distanceTo(s.player));
                SocialService.act(s.player, friend, Deed.STAY);
                s.player.setPos(s.center.getX() + 2, s.center.getY(), s.center.getZ() + 2);
                // 걷던 시민은 다음에 할 일을 고를 때 멈춘다
                helper.runAfterDelay(60, () -> {
                    BlockPos before = entity.blockPosition();
                    helper.runAfterDelay(60, () -> {
                        s.check(entity.blockPosition().closerThan(before, 2), "The citizen did not wait: " + before + " " + entity.blockPosition());
                        s.player.setPos(entity.getX(), entity.getY(), entity.getZ());
                        SocialService.act(s.player, friend, Deed.RELEASE);
                        s.check(SocialService.obstacle(s.data, s.player, friend, Deed.FOLLOW) == null, "Not released");
                        s.done();
                    });
                });
            });
        });
    }

    /** 플레이어는 죽지 않고도 다 자란 자손의 삶으로 옮겨 가고, 원래 사람은 시민으로 남는다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "livingPlayerMovesToAChild")
    public static void livingPlayerMovesToAChild(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Lion", false, false));
        Person first = s.data.played(s.player.getUUID());
        ICitizenData stranger = s.citizen("Sam Stone", false);
        UUID id = UUID.randomUUID();
        Person next = s.data.state.addChild(id, "Leo Lion", false, genome(70, 1), first, null);
        next.colony = Citizens.key(s.colony);
        ICitizenData child = Citizens.create(s.colony, "Leo Lion", false, true, id);
        // 더 멀면 엔티티를 받지 않는 청크에 걸릴 수 있다
        Citizens.spawn(s.colony, child, s.center.offset(2, 0, 2));
        helper.runAfterDelay(5, () -> {
            s.check(SocialService.obstacle(s.data, s.player, stranger, Deed.BECOME).getString().isEmpty(), "A stranger can be taken over");
            Component young = SocialService.obstacle(s.data, s.player, child, Deed.BECOME);
            s.check(young == null, "A child cannot be taken over");
            s.check(SocialService.obstacle(s.data, s.player, child, Deed.FLIRT) == null, "A child should be offered dating");
            s.check(SocialService.obstacle(s.data, s.player, child, Deed.PROPOSE).getString().isEmpty(), "A child is offered a proposal");
            child.setIsChild(false);
            s.check(next.id.equals(s.house().ruler), "The grown child does not rule");
            Component answer = SocialService.act(s.player, child, Deed.BECOME);
            ICitizenData left = Citizens.find(s.colony, first.id);
            s.check(s.data.played(s.player.getUUID()) == next && next.player && Citizens.find(s.colony, id) == null, "The player did not move: " + answer);
            s.check(first.alive && !first.player && left != null && left.getEntity().isPresent(), "The old self did not stay");
            s.check(first.id.equals(s.house().ruler), "The throne stayed empty");

            // 수명이 있으면 옮겨 간 사람이 바로 다스린다
            s.ok(PlayerService.setMortal(s.player, true));
            Person last = s.data.state.addChild(UUID.randomUUID(), "Lia Lion", true, genome(60, 0), next, null);
            last.colony = next.colony;
            ICitizenData daughter = Citizens.create(s.colony, "Lia Lion", true, false, last.id);
            Citizens.spawn(s.colony, daughter, s.player.blockPosition());
            helper.runAfterDelay(5, () -> {
                int prestige = s.house().prestige;
                SocialService.act(s.player, daughter, Deed.BECOME);
                s.check(last.id.equals(s.house().ruler) && s.house().prestige == prestige && next.alive, "The mortal player did not take the throne");
                s.done();
            });
        });
    }

    /** 수명이 있는 플레이어는 늙어 죽으면 후계자를 이어받는다. 방식은 나중에도 바꿀 수 있다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "mortalPlayerBecomesTheHeir")
    public static void mortalPlayerBecomesTheHeir(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Lion", false, true));
        Person first = s.data.played(s.player.getUUID());
        s.check(first.id.equals(s.house().ruler), "The mortal player does not rule");
        UUID id = UUID.randomUUID();
        Person heir = s.data.state.addChild(id, "Leo Lion", true, genome(100, 3), first, null);
        heir.colony = Citizens.key(s.colony);
        ICitizenData citizen = Citizens.create(s.colony, "Leo Lion", true, false, id);
        Citizens.spawn(s.colony, citizen, s.center.offset(5, 0, 5));
        helper.runAfterDelay(5, () -> {
            CompoundTag look = Looks.of(s.data, s.level, citizen);
            float health = s.player.getMaxHealth();
            first.age = Long.MAX_VALUE / 2;
            PlayerService.succeed(s.player);
            s.check(!first.alive && s.data.played(s.player.getUUID()) == heir && heir.id.equals(s.house().ruler), "The player did not become the heir");
            s.check(Citizens.find(s.colony, id) == null, "The heir is still a separate citizen");
            s.check(s.player.getMaxHealth() > health, "The heir's gifts have no effect");
            CompoundTag worn = McaBridge.playerLook(s.player);
            s.check(worn != null && worn.getString("Skin").equals(look.getString("Skin")) && McaBridge.isFemale(s.player), "The player does not look like the heir");
            s.check("Leo Lion".equals(PlayerService.displayName(s.player)), "Wrong name");

            // 후계자가 없으면 먼 친척이 되고 위신을 잃는다
            s.house().prestige = 100;
            heir.charm = 1;
            heir.influence = 0;
            PlayerService.succeed(s.player);
            Person relative = s.data.played(s.player.getUUID());
            s.check(relative != heir && relative.id.equals(s.house().ruler) && s.house().prestige == 70, "No distant relative");

            s.ok(PlayerService.setMortal(s.player, false));
            s.check(s.house().ruler == null && s.data.state.regent(s.house()) == relative && s.player.getMaxHealth() == 20, "Immortality did not work");
            s.ok(PlayerService.setMortal(s.player, true));
            s.check(relative.id.equals(s.house().ruler), "Mortality did not work");
            DynastyData copy = DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess());
            s.check(copy.roles.get(s.player.getUUID()).mortal && copy.played(s.player.getUUID()).player && copy.looks.containsKey(heir.id), "The role was not saved");
            s.done();
        });
    }

    /** 오래전에 죽은 사람은 기록이 줄지만 가계도와 초상화에 필요한 것은 그대로다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "oldRecordsAreArchived")
    public static void oldRecordsAreArchived(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Lion", false, false));
        Person first = s.data.played(s.player.getUUID());
        Person dead = s.data.state.addChild(UUID.randomUUID(), "Old Lion", true, new Genome(new int[]{100, 1, 57, 33}, new int[]{3, -1, 0, 2}), first, null);
        Person child = s.data.state.addChild(UUID.randomUUID(), "Young Lion", false, genome(50, 0), dead, null);
        dead.age = 12345;
        dead.partner = first.id;
        CompoundTag before = Looks.of(s.data, s.level, dead).copy();
        SocialService.bond(s.data, first, dead).change(30, "reason.colonydynasty.command");

        s.data.state.die(dead, ModConfig.rules());
        dead.died = 0;
        int empty = size(s);
        for (int i = 0; i < 200; i++) {
            Person old = s.data.state.addWild(UUID.randomUUID(), "Old Reed " + i, i % 2 == 0, false, Heredity.wild(new java.util.Random(i), 40));
            Looks.of(s.data, s.level, old);
            s.data.state.die(old, ModConfig.rules());
            old.died = 0;
        }
        int full = (size(s) - empty) / 200;

        Archive.run(s.data, 1000, 100);
        s.check(Archive.run(s.data, 1000 + 99 * Life.DAY, 100) == 0 && !dead.archived, "Archived too early");
        s.check(Archive.run(s.data, 1000 + 100 * Life.DAY, 0) == 0, "Archived although disabled");
        s.check(Archive.run(s.data, 1000 + 100 * Life.DAY, 100) >= 1 && dead.archived, "Not archived");
        s.check(!s.data.bonds.getOrDefault(first.id, java.util.Map.of()).containsKey(dead.id), "The bond was kept");
        s.check(!first.archived && !child.archived, "Living people were archived");

        DynastyData copy = DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess());
        Person read = copy.state.person(dead.id);
        s.check(read.name.equals("Old Lion") && read.female && !read.alive && read.archived && read.adult == dead.adult && read.age == 12345 && read.died == 1000
                && read.order == dead.order && read.depth == dead.depth && first.id.equals(read.parentA) && first.id.equals(read.partner)
                && read.house.equals(dead.house) && read.houseGeneration == 2, "The archived record changed");
        s.check(read.genome.pack() == dead.genome.pack() && read.genome.total() == dead.genome.total(), "The aptitudes changed");
        s.check(copy.state.childrenOf(first.id).contains(read) && copy.state.kinfolk(copy.state.person(child.id), 1000).contains(copy.state.person(first.id)), "The family tree broke");
        CompoundTag after = copy.looks.get(dead.id);
        for (String key : after.getAllKeys()) {
            s.check(after.get(key).equals(before.get(key)), "The portrait changed: " + key);
        }
        for (String key : List.of("Skin", "Clothes", "HairStyle", "HairBase", "GeneSize", "GeneMelanin", "EyeColor")) {
            s.check(after.getString(key).equals(before.getString(key)) && (after.contains(key) || before.getString(key).isEmpty()), "The portrait lost " + key);
        }
        int slim = (size(s) - empty) / 200;
        System.out.println("Archived record: " + full + " -> " + slim + " bytes on disk");
        s.check(slim * 10 < full * 7, "The record is still large: " + full + " -> " + slim);

        // 되살아나면 보통 기록으로 돌아간다
        dead.alive = true;
        Archive.run(s.data, 1000 + 101 * Life.DAY, 100);
        s.check(!dead.archived && dead.died == 0, "A revived person stayed archived");
        s.done();
    }

    /** 저장 파일의 크기. */
    private static int size(Scene s) {
        try {
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            net.minecraft.nbt.NbtIo.writeCompressed(s.data.save(new CompoundTag(), s.level.registryAccess()), bytes);
            return bytes.size();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** 가문 사람은 늙어 죽고, 가문 밖의 시민은 늙지 않는다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "membersDieOfOldAge")
    public static void membersDieOfOldAge(GameTestHelper helper) {
        Scene s = scene(helper);
        ICitizenData ruler = s.citizen("Rex Oak", false);
        ICitizenData commoner = s.citizen("Bo Mill", false);
        s.ok(DynastyService.found(ruler, null));
        Person old = s.person(ruler);
        Person other = s.person(commoner);
        helper.runAfterDelay(5, () -> {
            old.age = 1000 * Life.DAY;
            PlayerService.tick(s.level.getServer());
            s.check(!old.alive, "The ruler did not die of old age");
            s.check(other.alive && other.age == 0, "A commoner aged");
            helper.runAfterDelay(40, () -> {
                s.check(Citizens.find(s.colony, old.id) == null, "The dead ruler is still a citizen");
                s.done();
            });
        });
    }

    /** 가까운 친척과 이미 결혼한 사람은 거절한다. */
    @GameTest(template = EMPTY, batch = "marriageRules")
    public static void marriageRules(GameTestHelper helper) {
        Scene s = scene(helper);
        ICitizenData a = gifted(s, "Ann Reed", true, 40, 0);
        ICitizenData b = gifted(s, "Bob Reed", false, 40, 0);
        ICitizenData c = s.citizen("Cid Reed", false);
        UUID id = UUID.randomUUID();
        s.data.state.addChild(id, "Cid Reed", false, genome(40, 0), s.person(a), s.person(b)).colony = Citizens.key(s.colony);
        ((PersonHolder) c).colonydynasty$setPerson(id);
        s.refused(DynastyService.marry(a, a));
        s.refused(DynastyService.marry(a, c));
        ItemStack contract = new ItemStack(ModItems.CONTRACT.get());
        ItemActions.use(s.player, contract, a.getEntity().orElseThrow());
        ItemActions.use(s.player, contract, b.getEntity().orElseThrow());
        s.check(contract.isEmpty() && a.getPartner() == b && b.getPartner() == a, "The contract did not marry them");
        s.refused(DynastyService.marry(a, s.citizen("Dan Hill", false)));

        // 시민끼리는 남매를 맺지 않는다. 먼 친척은 막지 않지만 거절하기도 하고, 맺어지면 민심과 위신을 잃는다
        s.ok(PlayerService.found(s.player, "Lion", false, false));
        Person me = s.data.played(s.player.getUUID());
        s.house().prestige = 500;
        ICitizenData watcher = s.citizen("Wyn Hill", true);
        int refused = 0;
        int wed = 0;
        ICitizenData uncle = sibling(s, "Uri Lion", false, me);
        s.refused(DynastyService.marry(uncle, sibling(s, "Una Lion", true, me), s.player));
        for (int i = 0; i < 40; i++) {
            ICitizenData one = sibling(s, "Kin" + i + " Lion", false, me);
            ICitizenData two = sibling(s, "Sis" + i + " Lion", true, s.person(uncle));
            int prestige = s.house().prestige;
            int opinion = SocialService.bond(s.data, me, s.person(watcher)).opinion;
            if (DynastyService.marry(one, two, s.player).success()) {
                wed++;
                s.check(s.house().prestige < prestige || prestige == 0, "No prestige was lost");
                s.check(SocialService.bond(s.data, me, s.person(watcher)).opinion < opinion || opinion == -100, "Nobody minded");
                s.check(s.person(watcher).feelings.getOrDefault(s.person(one).id, 0) + s.person(watcher).feelings.getOrDefault(s.person(two).id, 0) < 0, "The couple is not shunned");
            } else {
                refused++;
                s.check(!DynastyService.marry(one, two, s.player).success(), "They changed their minds within a day");
            }
        }
        s.check(refused > 0 && wed > 3, "Refused " + refused + ", married " + wed);
        s.done();
    }

    /** 부모 한 명만 같은 사람. */
    private static ICitizenData sibling(Scene s, String name, boolean female, Person parent) {
        UUID id = UUID.randomUUID();
        s.data.state.addChild(id, name, female, genome(50, 0), parent, null).colony = Citizens.key(s.colony);
        return Citizens.create(s.colony, name, female, false, id);
    }

    private static ICitizenData kid(Scene s, String name, Person a, Person b) {
        UUID id = UUID.randomUUID();
        Person person = s.data.state.addChild(id, name, true, genome(50, 0), a, b);
        person.colony = Citizens.key(s.colony);
        person.adult = false;
        ICitizenData citizen = Citizens.create(s.colony, name, true, true, id);
        Citizens.spawn(s.colony, citizen, s.center);
        return citizen;
    }

    /** 입양: 플레이어와 시민의 가정, 조부모, 허락, 저장, 후계자가 되었을 때의 반발. */
    @GameTest(template = EMPTY, batch = "adoption")
    public static void adoption(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Lion", false, false));
        Person me = s.data.played(s.player.getUUID());
        ICitizenData ann = gifted(s, "Ann Reed", true, 40, 0);
        ICitizenData bob = gifted(s, "Bob Hill", false, 40, 0);
        ICitizenData child = kid(s, "Ivy Reed", s.person(ann), null);
        Person ivy = s.person(child);
        s.check(!Adoptions.orphan(s.data, child), "A child with a mother is no orphan");
        SocialService.bond(s.data, me, ivy).opinion = 50;
        s.check(SocialService.obstacle(s.data, s.player, child, Deed.ADOPT) != null, "Adopted without the mother's consent");
        SocialService.bond(s.data, me, s.person(ann)).opinion = 80;
        s.check(SocialService.obstacle(s.data, s.player, child, Deed.ADOPT) == null, "The mother agreed");

        // 부모를 잃으면 할머니가 먼저 나선다
        Person gran = s.person(gifted(s, "Gwen Reed", true, 40, 0));
        Person lost = s.data.state.addChild(UUID.randomUUID(), "Lou Reed", false, genome(40, 0), gran, null);
        lost.alive = false;
        ICitizenData orphan = kid(s, "Oda Reed", lost, null);
        s.check(Adoptions.orphan(s.data, orphan), "No orphan");
        s.check(Adoptions.foster(s.data, orphan), "Nobody took the orphan");
        s.check(gran.id.equals(s.person(orphan).guardianA) && lost.id.equals(s.person(orphan).parentA), "Not the grandmother");

        // 플레이어가 입양하면 가문의 아이가 되고, 저장해도 남는다
        SocialService.act(s.player, child, Deed.ADOPT);
        s.check(me.id.equals(ivy.guardianA) && s.house().id.equals(ivy.house) && child.getName().equals("Ivy Lion"), "Not adopted: " + child.getName());
        Person again = DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess()).state.person(ivy.id);
        s.check(me.id.equals(again.guardianA) && s.person(ann).id.equals(again.parentA), "The adoption was not saved");
        s.check(SocialService.obstacle(s.data, s.player, child, Deed.PROPOSE) != null, "A parent proposed");

        // 핏줄을 두고 후계자로 지명하면 반발이 더 크다
        s.house().prestige = 500;
        int opinion = SocialService.bond(s.data, me, s.person(bob)).opinion;
        SocialService.act(s.player, child, Deed.HEIR);
        int mild = 500 - s.house().prestige;
        s.check(mild > 0 && SocialService.bond(s.data, me, s.person(bob)).opinion < opinion, "Nobody minded");
        ICitizenData son = sibling(s, "Leo Lion", false, me);
        s.house().chosenHeir = null;
        s.house().prestige = 500;
        SocialService.act(s.player, child, Deed.HEIR);
        s.check(500 - s.house().prestige > mild && s.person(son).feelings.getOrDefault(ivy.id, 0) < 0, "The passed over son did not mind");
        s.done();
    }

    /** 고용인의 급여와 일. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "servants")
    public static void servants(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Lion", false, false));
        Person me = s.data.played(s.player.getUUID());
        Person nurse = s.person(gifted(s, "Ann Reed", true, 80, 0));
        ICitizenData mine = kid(s, "Ada Lion", me, null);
        s.data.state.joinHouse(s.person(mine), s.house());
        nurse.service = Servant.NURSE;
        nurse.master = s.player.getUUID();
        Person again = DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess()).state.person(nurse.id);
        s.check(again.service == Servant.NURSE && nurse.master.equals(again.master), "The service was not saved");
        s.check(Looks.of(s.data, s.level, Citizens.find(s.colony, nurse.id)).getString("Clothes").equals("colonydynasty:skins/clothing/normal/nurse.png"), "No uniform");
        PlayerService.tick(s.level.getServer());
        s.check(Arrays.stream(s.person(mine).learned).sum() > 0, "The nurse taught nothing");
        s.check(Servant.MAID.wage(80, Personality.WARM) < Servant.MAID.wage(0, Personality.WARM) && Servant.MAID.wage(0, Personality.GREEDY) > Servant.MAID.wage(0, Personality.WARM), "Wages");
        s.done();
    }

    /** 묘비에 이름을 새기고 가족이 애도하며 찾아간다. */
    @GameTest(template = EMPTY, timeoutTicks = 600, batch = "graves")
    public static void graves(GameTestHelper helper) {
        Scene s = scene(helper);
        s.level.setDayTime(3000);
        ICitizenData dead = s.citizen("Old Reed", false);
        ICitizenData widow = s.citizen("Ann Reed", true);
        ICitizenData stranger = s.citizen("Bob Hill", false);
        ICitizenData next = s.citizen("Cid Hill", false);
        s.ok(DynastyService.marry(dead, widow));
        Person gone = s.person(dead);
        BlockPos tomb = s.center.offset(4, 0, 0);
        s.level.setBlockAndUpdate(tomb.below(), Blocks.STONE.defaultBlockState());
        s.level.setBlockAndUpdate(tomb, BuiltInRegistries.BLOCK.get(Ids.of("mca", "upright_headstone")).defaultBlockState());
        DynastyService.onDeath(dead);
        DynastyService.onDeath(next);
        s.check(gone.grave != null && BlockPos.of(gone.grave).equals(tomb) && McaBridge.isTomb(s.level, tomb, "Old Reed"), "Not buried");
        s.check(s.person(next).grave == null, "Two people in one grave");
        s.check(DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess()).state.person(gone.id).grave.equals(gone.grave), "The grave was not saved");
        s.check(widow.getCitizenMournHandler().shouldMourn() && !stranger.getCitizenMournHandler().shouldMourn(), "The wrong people mourn");
        widow.getCitizenMournHandler().setMourning(true);
        AbstractEntityCitizen body = widow.getEntity().orElseThrow();
        body.teleportTo(tomb.getX() - 9, tomb.getY(), tomb.getZ());
        PlayerService.tick(s.level.getServer());
        helper.succeedWhen(() -> {
            if (!body.blockPosition().closerThan(tomb, 5)) {
                helper.fail("The widow did not visit the grave: " + body.position());
            }
            s.level.removeBlock(tomb, false);
            IColonyManager.getInstance().deleteColonyByWorld(s.colony.getID(), false, s.level);
        });
    }

    /** 보육원과 품에 안은 아기. */
    @GameTest(template = EMPTY, timeoutTicks = 600, batch = "nurseryAndCradle")
    public static void nurseryAndCradle(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Lion", false, false));
        Person me = s.data.played(s.player.getUUID());
        s.level.setDayTime(3000);
        BlockPos chest = s.center.offset(2, 0, 2);
        s.level.setBlockAndUpdate(chest, ModItems.TOY_CHEST.get().defaultBlockState());
        Nursery.place(s.player, chest);
        s.check(chest.equals(Nursery.at(s.colony)), "No nursery");
        ICitizenData found = Nursery.foundling(s.data, s.colony, chest);
        s.check(found.isChild() && !found.getName().isBlank() && Adoptions.orphan(s.data, found) && Nursery.attends(s.data, found), "No foundling: " + found.getName());
        ICitizenData mine = kid(s, "Ada Lion", me, null);
        s.data.state.joinHouse(s.person(mine), s.house());
        s.check(!Nursery.attends(s.data, mine), "My child went to the nursery on its own");
        s.person(mine).nursed = true;
        s.check(Nursery.attends(s.data, mine) && DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess()).state.person(s.person(mine).id).nursed, "My child is not at the nursery");

        AbstractEntityCitizen baby = mine.getEntity().orElseThrow();
        s.player.setPos(baby.getX(), baby.getY(), baby.getZ());
        SocialService.bond(s.data, me, s.person(mine)).opinion = 30;
        SocialService.act(s.player, mine, Deed.CARRY);
        s.check(Cradles.carried(s.player) == baby && Cradles.cradled(baby), "The baby is not in the arms");
        s.player.positionRider(baby);
        s.check(baby.getY() < s.player.getY() + 1.2 && baby.distanceTo(s.player) < 1.2, "The baby sits on the head: " + baby.position() + " " + s.player.position());
        Entity crib = crib(s, 2);
        s.check(Cradles.uses(s.player, crib), "The crib is of no use");
        Cradles.use(s.player, crib);
        s.check(baby.getVehicle() == crib && Cradles.carried(s.player) == null, "The baby is not in the crib");
        Cradles.use(s.player, crib);
        s.check(Cradles.carried(s.player) == baby, "The baby was not lifted");
        Cradles.putDown(s.player, s.player.position().add(1, 0, 0));
        s.check(!baby.isPassenger(), "The baby was not put down");

        // 밤이 되면 스스로 요람을 찾아간다. 두 아이가 하나씩 차지한다
        Entity second = crib(s, -2);
        AbstractEntityCitizen other = found.getEntity().orElseThrow();
        s.level.setDayTime(15000);
        helper.succeedWhen(() -> {
            if (!Cradles.isCrib(baby.getVehicle()) || !Cradles.isCrib(other.getVehicle())) {
                helper.fail("The babies did not find the cribs: " + baby.position() + " " + other.position());
            }
            s.level.setDayTime(3000);
            crib.discard();
            second.discard();
            IColonyManager.getInstance().deleteColonyByWorld(s.colony.getID(), false, s.level);
        });
    }

    private static Entity crib(Scene s, int x) {
        Entity crib = BuiltInRegistries.ENTITY_TYPE.get(Ids.of("mca", "crib")).create(s.level);
        crib.setPos(s.center.getX() + x + 0.5, s.center.getY(), s.center.getZ() + 0.5);
        s.level.addFreshEntity(crib);
        return crib;
    }

    /** 성격과 특성: 저장, 유전, 몸에 미치는 영향, 스스로 벌이는 일. */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "natureAndWhims")
    public static void natureAndWhims(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Lion", false, false));
        Person me = s.data.played(s.player.getUUID());
        ICitizenData ann = gifted(s, "Ann Reed", true, 40, 0);
        ICitizenData bob = gifted(s, "Bob Hill", false, 40, 0);
        ICitizenData cid = gifted(s, "Cid Moss", false, 40, 0);
        Person a = s.person(ann);
        Person b = s.person(bob);
        Person c = s.person(cid);

        // 성격이 8가지이던 때의 월드를 읽어도 성격은 그대로다
        CompoundTag old = s.data.save(new CompoundTag(), s.level.registryAccess());
        old.remove("personalities");
        for (Person person : List.of(a, b, c)) {
            s.check(DynastyData.load(old, s.level.registryAccess()).state.person(person.id).personality() == Personality.of(person.id, Personality.FIRST), "An old personality changed");
        }

        // 특성은 외형에 저장되고 자식에게 이어진다
        for (Trait trait : Arrays.stream(Trait.values()).filter(t -> t.kind == Trait.Kind.MCA).toList()) {
            s.data.looks.put(a.id, McaBridge.withTrait(s.level, McaBridge.newLook(s.level, true, null, null), trait.key()));
            s.check(Looks.traits(s.data, a).contains(trait), "MCA does not know " + trait + ": " + s.data.looks.get(a.id).getCompound("Traits"));
        }
        CompoundTag strong = McaBridge.withTrait(s.level, McaBridge.newLook(s.level, true, null, null), "tough");
        CompoundTag plain = McaBridge.newLook(s.level, false, null, null);
        int tough = 0;
        int wild = 0;
        for (int i = 0; i < 200; i++) {
            tough += McaBridge.traits(McaBridge.newLook(s.level, true, strong, plain)).contains("tough") ? 1 : 0;
            wild += McaBridge.traits(McaBridge.newLook(s.level, true, null, null)).isEmpty() ? 0 : 1;
        }
        s.check(tough > 30, "Only " + tough + " of 200 children inherited the trait");
        s.check(wild > 2 && wild < 150, wild + " of 200 strangers have traits");

        s.data.looks.put(a.id, strong);
        a.nature = Personality.WARM;
        b.nature = Personality.CRABBY;
        c.nature = Personality.STERN;
        float before = ann.getEntity().orElseThrow().getMaxHealth();
        PlayerService.tick(s.level.getServer());
        PlayerService.tick(s.level.getServer());
        s.check(ann.getEntity().orElseThrow().getMaxHealth() == before + 6, "Tough changed health from " + before + " to " + ann.getEntity().orElseThrow().getMaxHealth());

        // 못 먹는 선물
        s.data.looks.put(a.id, McaBridge.withTrait(s.level, plain, "vegetarian"));
        s.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COOKED_BEEF, 2));
        s.player.moveTo(ann.getEntity().orElseThrow().position());
        Bond bond = SocialService.bond(s.data, me, a);
        int opinion = bond.opinion;
        String said = SocialService.act(s.player, ann, Deed.GIFT).toString();
        s.check(said.contains("diet_vegetarian") && bond.opinion < opinion && s.player.getMainHandItem().getCount() == 1, "A vegetarian took the beef: " + said);
        s.data.looks.put(a.id, McaBridge.withTrait(s.level, plain, "infertile"));
        s.check(SocialService.withoutPlayersPartners(List.of(ann, bob)).equals(List.of(bob)), "The infertile can have children");

        // 스스로 벌이는 일
        for (Whim whim : Whim.values()) {
            for (Person actor : List.of(a, b, c)) {
                s.check(Whims.act(s.data, s.colony, actor, whim) != null, whim + " did not happen");
            }
        }
        List.of(a, b, c).forEach(p -> p.feelings.clear());
        int love = Faction.affinity(a, b);
        a.feel(b, 30);
        s.check(Faction.affinity(a, b) == Math.min(100, love + 30), "Feelings do not count");
        b.feel(c, -60);
        c.feel(b, -60);
        int hate = Faction.affinity(b, c) + Faction.affinity(c, b);
        Whims.act(s.data, s.colony, a, Whim.MEND);
        s.check(Faction.affinity(b, c) + Faction.affinity(c, b) == hate + 50, "They were not reconciled");
        Person read = DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess()).state.person(b.id);
        s.check(read.feelings.equals(b.feelings) && read.personality() == Personality.CRABBY, "Feelings were not saved");
        Views.sendCitizen(s.player, ann, null);

        // 대사 시험: 어떤 처지에서도 고를 수 있다
        for (Lines.Speaker speaker : Lines.Speaker.values()) {
            for (String key : List.of("chat.good", "story.bad", "gift.bad", "nothing")) {
                for (int i = 0; i < 20; i++) {
                    Lines.pick(speaker, key, ann.getRandom());
                }
            }
        }
        s.done();
    }

    /** 재능이 높을수록 경험치를 더 얻는다. */
    @GameTest(template = EMPTY, batch = "giftedCitizensLearnFaster")
    public static void giftedCitizensLearnFaster(GameTestHelper helper) {
        Scene s = scene(helper);
        ICitizenData gifted = gifted(s, "Gia Sky", true, 100, 3);
        ICitizenData slow = gifted(s, "Sam Mud", false, 10, -1);
        Skills.clear();
        for (ICitizenData citizen : List.of(gifted, slow)) {
            citizen.getCitizenSkillHandler().init(1);
            citizen.getCitizenSkillHandler().addXpToSkill(Skill.Mana, 0.5, citizen);
        }
        double fast = gifted.getCitizenSkillHandler().getSkills().get(Skill.Mana).getExperience();
        double weak = slow.getCitizenSkillHandler().getSkills().get(Skill.Mana).getExperience();
        s.check(Math.abs(fast - 0.85) < 1e-6 && Math.abs(weak - 0.255) < 1e-6, "Experience was " + fast + " and " + weak);
        s.done();
    }

    /** 명령어와 조합법. */
    @GameTest(template = EMPTY, batch = "commands")
    public static void commands(GameTestHelper helper) {
        Scene s = scene(helper);
        ICitizenData ruler = s.citizen("Cora Vale", true);
        s.ok(DynastyService.found(ruler, null));
        var commands = s.level.getServer().getCommands();
        var source = s.player.createCommandSourceStack().withPermission(2);
        commands.performPrefixedCommand(source, "dynasty law merit");
        commands.performPrefixedCommand(source, "dynasty name House of Vale");
        commands.performPrefixedCommand(source, "dynasty prestige 600");
        commands.performPrefixedCommand(source, "dynasty");
        commands.performPrefixedCommand(source, "dynasty members");
        commands.performPrefixedCommand(source, "dynasty inspect " + ruler.getId());
        House house = s.house();
        s.check(house.law.key().equals("merit") && house.name.equals("House of Vale") && house.prestige == 600
                && house.rank().key().equals("duchy"), "Commands had no effect");
        for (String name : List.of("dynasty_charter", "marriage_contract", "dynasty_chronicle")) {
            s.check(s.level.getRecipeManager().byKey(Ids.of(ColonyDynasty.MOD_ID, name)).isPresent(), "Missing recipe " + name);
        }
        s.done();
    }

    /** MCA는 외형만 맡는다. 마을 주민은 바닐라로 남고, 설정을 켰을 때만 MCA 주민으로 바뀐다. */
    @GameTest(template = EMPTY, batch = "villagersStayVanilla", timeoutTicks = 200)
    public static void villagersStayVanilla(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(16, 2, 16));
        helper.setBlock(16, 1, 16, Blocks.STONE);
        spawnVillagers(helper, pos);
        helper.runAfterDelay(40, () -> {
            List<String> kept = villagers(helper, pos);
            ModConfig.setMcaVillagers(true);
            spawnVillagers(helper, pos);
            helper.runAfterDelay(40, () -> {
                List<String> changed = villagers(helper, pos);
                ModConfig.setMcaVillagers(false);
                helper.getLevel().getEntitiesOfClass(AbstractVillager.class, new AABB(pos).inflate(12)).forEach(Entity::discard);
                if (!kept.equals(List.of("minecraft", "minecraft"))) {
                    helper.fail("Villagers changed while the setting was off: " + kept);
                } else if (!changed.equals(List.of("mca", "mca", "minecraft", "minecraft"))) {
                    helper.fail("The setting did not bring MCA villagers back: " + changed);
                }
                helper.succeed();
            });
        });
    }

    private static void spawnVillagers(GameTestHelper helper, BlockPos pos) {
        EntityType.VILLAGER.spawn(helper.getLevel(), pos, MobSpawnType.NATURAL);
        EntityType.VILLAGER.spawn(helper.getLevel(), pos, MobSpawnType.STRUCTURE);
    }

    private static List<String> villagers(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getEntitiesOfClass(AbstractVillager.class, new AABB(pos).inflate(12)).stream()
                .map(villager -> EntityType.getKey(villager.getType()).getNamespace()).sorted().toList();
    }

    /** 궁정 사건이 열리고, 답에 따라 금, 위신, 호감도, 후계자, 혼인이 바뀐다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "courtEvents")
    public static void courtEvents(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Lion", false, false));
        Person me = s.data.played(s.player.getUUID());
        for (CourtEvent event : CourtEvent.values()) {
            s.check(event.guest || !CourtService.open(s.data, s.colony, s.house(), event), "An event without anyone in the colony: " + event);
        }
        ICitizenData[] kids = new ICitizenData[3];
        for (int i = 0; i < 3; i++) {
            UUID id = UUID.randomUUID();
            s.data.state.addChild(id, "Kid" + i + " Lion", false, genome(60, 0), me, null).colony = Citizens.key(s.colony);
            kids[i] = Citizens.create(s.colony, "Kid" + i + " Lion", false, false, id);
            Citizens.spawn(s.colony, kids[i], s.center.offset(2, 0, 2));
        }
        ICitizenData wife = gifted(s, "Mira Reed", true, 60, 0);
        ICitizenData lover = gifted(s, "Lena Ash", true, 60, 0);
        helper.runAfterDelay(5, () -> {
            House house = s.house();
            s.data.state.fillThrone(house);
            Person ruler = s.person(kids[0]);
            s.check(ruler.id.equals(house.ruler), "The eldest does not rule");
            house.prestige = 100;

            // 후원: 금이 모자라면 못 하고, 내면 레벨과 호감도가 오른다
            s.check(CourtService.open(s.data, s.colony, house, CourtEvent.PATRONAGE), "No patronage");
            Court asked = house.court;
            Person petitioner = s.data.state.person(asked.people().get(0));
            Bond bond = SocialService.bond(s.data, me, petitioner);
            int opinion = bond.opinion;
            s.refused(CourtService.answer(s.data, s.colony, house, s.player, 0, 0));
            s.check(house.court == asked, "A refused answer closed the event");
            FakePlayer stranger = FakePlayerFactory.get(s.level, new GameProfile(UUID.randomUUID(), "Stranger"));
            s.refused(CourtService.answer(s.data, s.colony, house, stranger, 2, 0));
            s.check(house.court == asked, "A stranger answered the event");
            s.player.getInventory().add(new ItemStack(Items.GOLD_INGOT, 7));
            int[] before = levels(Citizens.find(s.colony, petitioner.id));
            DynastyData copy = DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess());
            s.check(asked.equals(copy.state.houseOf(Citizens.key(s.colony)).court), "The event was not saved");
            s.ok(CourtService.answer(s.data, s.colony, house, s.player, 0, 0));
            s.check(s.player.getInventory().countItem(Items.GOLD_INGOT) == 1, "Wrong price");
            s.check(house.court == null && house.courtTicks > 0 && house.prestige == 105 && bond.opinion == opinion + 20, "Patronage had the wrong effect");
            s.check(Arrays.stream(levels(Citizens.find(s.colony, petitioner.id))).sum() > Arrays.stream(before).sum(), "No skills were gained");
            s.refused(CourtService.answer(s.data, s.colony, house, s.player, 0, 0));

            // 병: 잘못되면 약해지고 늙는다
            s.check(CourtService.open(s.data, s.colony, house, CourtEvent.ILLNESS), "No illness");
            Person patient = s.data.state.person(house.court.people().get(0));
            s.check(house.id.equals(patient.house), "Someone outside the house is ill");
            long age = patient.age;
            s.ok(CourtService.answer(s.data, s.colony, house, s.player, 1, 0.99));
            s.check(patient.age == age + 20 * Life.DAY && patient.alive, "The illness had no effect");

            // 상속 다툼: 도전자가 지명 후계자가 된다
            s.check(CourtService.open(s.data, s.colony, house, CourtEvent.INHERITANCE), "No dispute");
            UUID claimant = house.court.people().get(0);
            s.check(house.court.people().get(1).equals(s.data.state.heir(house).id) && !claimant.equals(house.ruler), "Wrong dispute");
            s.ok(CourtService.answer(s.data, s.colony, house, s.player, 1, 0));
            s.check(claimant.equals(house.chosenHeir) && s.data.state.heir(house).id.equals(claimant), "The challenger is not the heir");

            // 불륜: 배우자가 있어야 하고, 맺어 주면 짝이 바뀐다
            s.check(!CourtService.open(s.data, s.colony, house, CourtEvent.AFFAIR), "An affair without a marriage");
            s.ok(DynastyService.marry(kids[0], wife));
            s.check(CourtService.open(s.data, s.colony, house, CourtEvent.AFFAIR), "No affair");
            Court affair = house.court;
            Person cheater = s.data.state.person(affair.people().get(0));
            Person left = s.data.state.person(affair.people().get(1));
            Person partner = s.data.state.person(affair.people().get(2));
            s.check(cheater.partner.equals(left.id) && partner.partner == null, "Wrong people in the affair");
            s.ok(CourtService.answer(s.data, s.colony, house, s.player, 2, 0));
            s.check(partner.id.equals(cheater.partner) && cheater.id.equals(partner.partner) && left.partner == null
                    && Citizens.find(s.colony, left.id).getPartner() == null, "The couples did not change");

            // 얽힌 사람이 없어지면 사건도 없던 일이 된다
            s.check(CourtService.open(s.data, s.colony, house, CourtEvent.PATRONAGE), "No second patronage");
            ICitizenData gone = Citizens.find(s.colony, house.court.people().get(0));
            Citizens.remove(gone, s.level, s.center);
            s.refused(CourtService.answer(s.data, s.colony, house, s.player, 1, 0));
            s.check(house.court == null, "An event outlived its people");
            s.done();
        });
    }

    @GameTest(template = EMPTY, batch = "realm", timeoutTicks = 200)
    public static void kingAndCitizens(GameTestHelper helper) {
        Scene s = scene(helper);
        ICitizenData[] folk = new ICitizenData[3];
        for (int i = 0; i < 3; i++) {
            folk[i] = gifted(s, "Folk" + i + " Reed", i == 0, 60, 0);
        }
        helper.runAfterDelay(5, () -> {
            String key = Citizens.key(s.colony);
            FakePlayer guest = FakePlayerFactory.get(s.level, new GameProfile(UUID.randomUUID(), "Guest"));
            guest.setPos(s.center.getX(), s.center.getY(), s.center.getZ());
            UUID id = guest.getUUID();
            var permissions = s.colony.getPermissions();

            // 왕조가 없으면 청원할 곳이 없고, 시민이 아니면 가문도 열 수 없다
            s.refused(Realm.act(guest, s.colony, id, RealmDeed.SETTLE));
            s.ok(PlayerService.found(s.player, "Lion", false, false));
            s.refused(PlayerService.found(guest, "Wolf", false, true));
            s.ok(Realm.act(guest, s.colony, id, RealmDeed.SETTLE));
            s.refused(Realm.act(guest, s.colony, id, RealmDeed.SETTLE));
            House lion = s.house();
            s.check(lion.petition(id) != null && !Realm.member(s.data, id, s.colony), "The petition was not filed");
            House copy = DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess()).state.houseOf(key);
            s.check(copy.petitions.equals(lion.petitions), "The petition was not saved");

            // 남이 대신 답할 수 없다
            s.refused(Realm.act(guest, s.colony, id, RealmDeed.ACCEPT));
            s.refused(Realm.act(guest, s.colony, s.player.getUUID(), RealmDeed.BANISH));
            s.ok(Realm.act(s.player, s.colony, id, RealmDeed.ACCEPT));
            Person me = s.data.played(id);
            s.check(Realm.member(s.data, id, s.colony) && lion.petitions.isEmpty() && permissions.getRank(id).equals(permissions.getRankFriend()), "The guest did not settle");

            // 대신
            s.ok(Realm.act(guest, s.colony, id, RealmDeed.OFFICE));
            s.ok(Realm.act(s.player, s.colony, id, RealmDeed.ACCEPT));
            s.check(Citizens.canManage(guest, s.colony) && !Realm.isKing(guest, s.colony), "The guest is not a minister");
            s.refused(DynastyService.found(folk[2], "Bear"));

            // 귀족 가문은 왕조를 바꾸지 않는다
            s.ok(PlayerService.found(guest, "Wolf", false, true));
            House wolf = s.data.state.house(me.house);
            s.check(wolf.noble && s.house() == lion && Realm.led(s.data, guest, s.colony) == wolf && Realm.led(s.data, s.player, s.colony) == lion, "Wrong houses");
            copy = DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess()).state.house(wolf.id);
            s.check(copy.noble && id.equals(copy.lord), "The noble house was not saved");

            // 왕가 사람과 결혼하려면 왕의 허락이 있어야 한다
            Person princess = s.person(folk[0]);
            princess.house = lion.id;
            SocialService.bond(s.data, me, princess).opinion = 90;
            guest.getInventory().add(new ItemStack(ModItems.CONTRACT.get()));
            String said = SocialService.act(guest, folk[0], Deed.PROPOSE).getString();
            s.check(me.partner == null && lion.petition(id) != null && lion.petition(id).kind() == Petition.Kind.MARRIAGE, "Married without a blessing: " + said + ", " + me.partner + ", " + lion.petition(id) + ", " + SocialService.obstacle(s.data, guest, folk[0], Deed.PROPOSE));
            s.ok(Realm.act(s.player, s.colony, id, RealmDeed.ACCEPT));
            SocialService.act(guest, folk[0], Deed.PROPOSE);
            s.check(princess.id.equals(me.partner) && s.data.state.royal(lion, me), "The blessed marriage was refused");

            // 반란: 꺼져 있으면 할 수 없고, 시민의 마음이 승패를 정한다
            s.refused(Realm.act(guest, s.colony, id, RealmDeed.REBEL));
            lion.prestige = 1000;
            wolf.prestige = 100;
            Person king = s.data.played(s.player.getUUID());
            me.charm = 1;
            me.influence = 0;
            me.renown = 0;
            king.charm = 1;
            king.influence = 0;
            king.renown = 0;
            for (ICitizenData citizen : folk) {
                SocialService.bond(s.data, me, s.person(citizen)).opinion = 10;
                SocialService.bond(s.data, king, s.person(citizen)).opinion = 30;
            }
            Realm.rise(s.data, s.colony, lion, guest);
            s.check(DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess()).state.house(lion.id).rebellion.player.equals(id), "The rebellion was not saved");
            s.check(!Realm.resolve(s.data, s.colony, lion, guest), "An unpopular rebel won");
            s.check(lion.rebellion == null && Realm.isKing(s.player, s.colony) && wolf.prestige == 100 - DynastyState.familyReduce(30, s.data.state.familyShare(me), ModConfig.rules().familyShield()) && !Citizens.canManage(guest, s.colony)
                    && s.data.roles.get(id).truce > 0, "The defeat had no effect");
            for (ICitizenData citizen : folk) {
                SocialService.bond(s.data, me, s.person(citizen)).opinion = 80;
            }
            me.charm = 1;
            me.influence = 0;
            me.renown = 0;
            king.charm = 1;
            king.influence = 0;
            king.renown = 0;
            int left = wolf.prestige;
            Realm.rise(s.data, s.colony, lion, guest);
            s.check(Realm.resolve(s.data, s.colony, lion, guest), "A beloved rebel lost");
            s.check(Realm.isKing(guest, s.colony) && s.house() == wolf && lion.noble && wolf.prestige == 1000 - DynastyState.familyReduce(300, s.data.state.familyShare(me), ModConfig.rules().familyShield()) && lion.prestige == left
                    && permissions.getRank(s.player.getUUID()).equals(permissions.getRankFriend()), "The throne did not change hands");

            // 왕위를 돌려준다. 옛 왕은 자기 귀족 가문을 이끌고 있다
            s.check(Realm.led(s.data, s.player, s.colony) == lion, "The old king lost the house");
            Realm.enthrone(s.data, s.colony, wolf, s.player, false);
            s.check(Realm.isKing(s.player, s.colony) && s.house() == lion && Citizens.canManage(guest, s.colony), "The abdication failed");

            // 왕이 되지 못하게 막아 두면 왕위가 다른 플레이어에게 가지 않는다. 세우는 것은 따로 막는다
            s.data.roles.get(s.player.getUUID()).mortal = true;
            s.data.roles.get(id).truce = 0;
            ModConfig.setRebellion(true);
            ModConfig.setPlayerKings(false);
            boolean founds = Realm.mayFound(guest);
            ModConfig.setPlayerFounding(false);
            boolean blocked = !Realm.mayFound(guest);
            ModConfig.setPlayerFounding(true);
            Result abdicated = Realm.act(s.player, s.colony, id, RealmDeed.ABDICATE);
            Result named = Realm.act(s.player, s.colony, id, RealmDeed.SUCCESSOR);
            Result rebelled = Realm.act(guest, s.colony, id, RealmDeed.REBEL);
            ModConfig.setPlayerKings(true);
            ModConfig.setRebellion(false);
            s.refused(abdicated);
            s.refused(named);
            s.refused(rebelled);
            s.check(founds && blocked && Realm.isKing(s.player, s.colony), "The throne changed hands although it is turned off");
            s.data.roles.get(s.player.getUUID()).mortal = false;

            // 떠나고 추방한다
            s.ok(Realm.act(s.player, s.colony, id, RealmDeed.BANISH));
            s.check(!Realm.member(s.data, id, s.colony) && !Citizens.canManage(guest, s.colony), "The guest was not banished");
            s.refused(Realm.act(guest, s.colony, id, RealmDeed.GOLD));
            s.done();
        });
    }

    /** 빙의한 아이가 스스로 배운다. 스승을 골라 가르치게 하고, 스승 없이 자라도, 정착지가 없어도 어른이 된다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "aChildPlayerLearns")
    public static void aChildPlayerLearns(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Lion", false, false));
        Person first = s.data.played(s.player.getUUID());
        UUID id = UUID.randomUUID();
        Person next = s.data.state.addChild(id, "Leo Lion", false, genome(70, 1), first, null);
        next.adult = false;
        next.colony = Citizens.key(s.colony);
        ICitizenData child = Citizens.create(s.colony, "Leo Lion", false, true, id);
        Citizens.spawn(s.colony, child, s.center.offset(2, 0, 2));
        long total = ModConfig.youthDays() * Life.DAY;
        helper.runAfterDelay(5, () -> {
            PlayerService.handOver(s.player, child);
            s.check(s.data.played(s.player.getUUID()) == next && !next.adult, "The player did not become the child");
            next.youth = new Youth();

            // 배울 재능을 정하면 스승 버튼이 나오고, 스승을 정하기 전에는 혼자 배우기 버튼이 없다
            next.youth.lesson = Aptitude.WIT;
            // 배우는 아이는 안기지 않는다
            s.check(SocialService.obstacle(s.data, s.player, child, Deed.HOLD).getString().isEmpty(), "A learning child can be held");
            var offered = Schooling.acts(s.data, s.player, s.colony, next);
            s.check(offered.stream().anyMatch(a -> a.key().startsWith("lesson/")), "No lesson can be chosen");
            s.check(offered.stream().anyMatch(a -> a.key().equals("tutor/" + first.id)), "The old body is not offered as a tutor");
            s.check(offered.stream().noneMatch(a -> a.key().equals("alone/")), "Learning alone is offered without a choice");
            Board.open(s.player, Board.Tab.YOUTH);

            // 옛 몸을 스승으로 두고 스스로 배우면 배우는 것과 함께 보낸 시간이 늘어난다
            next.youth.tutor = first.id;
            s.check(Schooling.acts(s.data, s.player, s.colony, next).stream().anyMatch(a -> a.key().equals("alone/")), "No way to learn alone");
            double learned = next.learned[Aptitude.WIT.ordinal()];
            long together = next.youth.together;
            for (int i = 0; i < 3; i++) {
                Schooling.self(s.data, next, PlayerService.INTERVAL);
            }
            s.check(next.learned[Aptitude.WIT.ordinal()] > learned && next.youth.together > together, "The child learned nothing from the tutor");

            // 버릇을 고치려고 두고 끝까지 자라면 어른이 되고 기록이 남지 않는다
            next.youth.aim = Trait.LAZY;
            Schooling.self(s.data, next, total - next.youth.time);
            s.check(next.adult && next.youth == null && next.epithet != null, "The player did not come of age");

            // 정착지가 없는 아이도 혼자 배워 어른이 된다
            Person loner = s.data.state.addChild(UUID.randomUUID(), "Lone Lion", false, genome(60, 0), first, null);
            loner.adult = false;
            loner.youth = new Youth();
            loner.youth.lesson = Aptitude.WIT;
            loner.colony = null;
            Schooling.self(s.data, loner, total);
            s.check(loner.adult && loner.youth == null && loner.learned[Aptitude.WIT.ordinal()] > 0, "A child without a settlement did not grow up");
            s.done();
        });
    }

    private static int[] levels(ICitizenData citizen) {
        return Arrays.stream(Skill.values()).mapToInt(citizen.getCitizenSkillHandler()::getLevel).toArray();
    }

    /** 특성, 카리스마와 영향력, 플레이어의 능력 레벨. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "traitsAndStanding")
    public static void traitsAndStanding(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Heron", false, true));
        Person me = s.data.played(s.player.getUUID());
        ICitizenData son = s.citizen("Sam Heron", false);
        Person heir = s.person(son);
        heir.house = me.house;

        // 버릇은 닷새면 몸에 배고, 반대로 살면 사라진다
        s.check(me.traits().isEmpty(), "A new player has traits");
        for (int i = 0; i < 4; i++) {
            s.check(me.live(Trait.LAZY, Habits.DAY) == 0, "A habit came too early");
        }
        s.check(me.live(Trait.LAZY, Habits.DAY) == 1 && me.has(Trait.LAZY), "Laziness did not stick");
        me.gain(Trait.DILIGENT);
        s.check(!me.has(Trait.LAZY) && me.has(Trait.DILIGENT), "Lazy and diligent at once");
        int lost = 0;
        for (int i = 0; i < 5; i++) {
            lost += me.live(Trait.DILIGENT, -Habits.DAY);
        }
        s.check(lost == -1 && !me.has(Trait.DILIGENT), "A habit did not fade");

        // 카리스마는 추문을, 영향력은 진 싸움을 막는다
        me.charm = 100;
        s.check(DynastyState.soften(100, me, true) == 30 && DynastyState.soften(100, me, false) == 90, "Charisma does not soften a scandal");
        me.influence = 100;
        me.renown = 1;
        s.check(DynastyState.soften(100, me, true) == 0 && DynastyState.soften(100, me, false) == 0, "The greatest still lose prestige");

        // 저장했다가 읽어도 같다
        heir.gain(Trait.STEADFAST);
        // 타고난 특성이면 버릇으로 쌓이지 않는다
        heir.lose(Trait.HONEST);
        heir.live(Trait.HONEST, 0.4);
        DynastyData copy = DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess());
        Person read = copy.state.person(heir.id);
        s.check(read.has(Trait.STEADFAST) && Math.abs(read.habit(Trait.HONEST) - 0.4) < 1e-9 && copy.state.person(me.id).influence == 100, "Traits were not saved");

        // 시민의 능력 레벨을 이어받고, 돌아갈 때 돌려준다
        for (Skill skill : Skill.values()) {
            son.getCitizenSkillHandler().incrementLevel(skill, 40 - son.getCitizenSkillHandler().getLevel(skill));
        }
        double before = Skills.of(me).get("Mana");
        PlayerService.handOver(s.player, son);
        s.check(Skills.of(heir).get("Dexterity") == 40, "The levels were lost: " + Skills.of(heir));
        ICitizenData left = Citizens.find(s.colony, me.id);
        s.check(left != null && left.getCitizenSkillHandler().getLevel(Skill.Mana) == (int) before, "The old life did not keep its levels");
        PlayerService.tick(s.level.getServer());
        s.check(Skills.help(s.colony, Aptitude.FINESSE) > 0.2, "The player does not help the colony");
        s.check(Skills.work(left, 10, true) > 10 && Skills.mood(left, 5) > 5, "The colony does not feel the help");
        me.gain(Trait.LAZY);
        s.check(Skills.work(left, 10, false) == 2, "Lazy people work as hard as others");
        s.done();
    }

    /** 불임인 플레이어가 불임이 아닌 사람으로 빙의하면 아이를 가질 수 있다. 아이로 빙의해도 외형과 특성은 그 아이의 것이다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "newBodyNewTraits")
    public static void newBodyNewTraits(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Wren", false, true));
        Person me = s.data.played(s.player.getUUID());
        McaBridge.wear(s.player, McaBridge.withTrait(s.level, McaBridge.newLook(s.level, false, null, null), "infertile"), 1);
        s.data.looks.put(me.id, McaBridge.withTrait(s.level, McaBridge.newLook(s.level, false, null, null), "infertile"));
        s.check(McaBridge.traits(McaBridge.playerLook(s.player)).contains("infertile"), "The player is not infertile to begin with");
        for (boolean child : new boolean[]{false, true}) {
            ICitizenData next = Citizens.create(s.colony, child ? "Tiny Wren" : "Bea Wren", true, child, null);
            Citizens.spawn(s.colony, next, s.center.offset(2, 0, 2));
            Person person = s.person(next);
            person.adult = !child;
            person.house = me.house;
            s.data.looks.put(person.id, McaBridge.newLook(s.level, true, null, null));
            s.data.looks.get(person.id).remove("Traits");
            PlayerService.handOver(s.player, next);
            s.check(s.data.played(s.player.getUUID()) == person && !McaBridge.traits(McaBridge.playerLook(s.player)).contains("infertile"), "The old body's traits stayed" + (child ? " on a child" : ""));
            s.check(!Looks.traits(s.data, person).contains(Trait.INFERTILE), "The new life is infertile");
            s.check(!child || !person.adult, "A child became an adult at once");
        }
        s.done();
    }

    /** MCA의 첫 화면에서 적은 이름이 사람의 이름이 된다. 빈 이름으로 외형을 입혀도 그 이름은 남는다. 끝나면 정착지를 지운다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "mcaNameIsTheirName")
    public static void mcaNameIsTheirName(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Wren", false, true));
        Person me = s.data.played(s.player.getUUID());
        CompoundTag look = McaBridge.newLook(s.level, false, null, null);
        look.putString("CustomName", "\"Ruth\"");
        McaBridge.wear(s.player, look, 1);
        s.check(McaBridge.playerName(s.player).equals("Ruth"), "The chosen MCA name is not the player's name");
        McaBridge.wear(s.player, McaBridge.newLook(s.level, false, null, null), 1);
        s.check(McaBridge.playerName(s.player).equals("Ruth"), "Wearing a look without a name erased the chosen name");
        PlayerService.showLook(s.player);
        s.check(me.name.equals("Ruth"), "The person kept the old name: " + me.name);
        s.done();
    }

    /** 아기로 빙의하면 몸도 아기로 보이고, 배우며 자라면 단계가 바뀌고, 어른이 되면 어른의 몸이 된다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "aChildPlayerLooksYoung")
    public static void aChildPlayerLooksYoung(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Lion", false, false));
        Person first = s.data.played(s.player.getUUID());
        UUID id = UUID.randomUUID();
        Person next = s.data.state.addChild(id, "Lea Lion", true, genome(70, 1), first, null);
        next.adult = false;
        next.colony = Citizens.key(s.colony);
        ICitizenData child = Citizens.create(s.colony, "Lea Lion", true, true, id);
        Citizens.spawn(s.colony, child, s.center.offset(2, 0, 2));
        long total = ModConfig.youthDays() * Life.DAY;
        helper.runAfterDelay(5, () -> {
            PlayerService.handOver(s.player, child);
            CompoundTag baby = PlayerSaveData.get(s.player).getEntityData();
            s.check(baby.getInt("AgeState") == AgeState.BABY.ordinal(), "A baby player does not look like a baby");
            s.check(baby.getInt("GrowthAmount") == baby.getInt("Age"), "The growth and the age disagree");

            // 절반쯤 배우면 단계가 아기보다 뒤가 된다
            next.youth = new Youth();
            next.youth.lesson = Aptitude.WIT;
            Schooling.self(s.data, next, total / 2);
            PlayerService.showLook(s.player);
            int half = PlayerSaveData.get(s.player).getEntityData().getInt("AgeState");
            s.check(half != AgeState.BABY.ordinal() && half != AgeState.ADULT.ordinal(), "The child does not grow while learning: " + half);

            // 다 자라면 어른의 몸이 된다
            Schooling.self(s.data, next, total - next.youth.time);
            PlayerService.showLook(s.player);
            s.check(next.adult, "The player did not come of age");
            CompoundTag grown = PlayerSaveData.get(s.player).getEntityData();
            s.check(grown.getInt("AgeState") == AgeState.ADULT.ordinal(), "The grown player does not look like an adult");
            s.check(grown.getInt("GrowthAmount") == grown.getInt("Age") && grown.getInt("Age") == 0, "The old growth stayed on the adult");
            s.done();
        });
    }

    /** 모든 설정은 글로 적어 다시 읽을 수 있고, 잘못된 글은 거절된다. 두 언어 파일에는 모든 설정의 이름과 설명이 있다. */
    @GameTest(template = EMPTY, timeoutTicks = 100, batch = "everySettingCanBeRead")
    public static void everySettingCanBeRead(GameTestHelper helper) {
        for (String path : ModConfig.paths()) {
            helper.assertTrue(ModConfig.parse(path, ModConfig.text(ModConfig.value(path))) != null, "cannot read the value of " + path);
            helper.assertTrue(ModConfig.parse(path, ModConfig.text(ModConfig.fallback(path))) != null, "cannot read the default of " + path);
        }
        helper.assertTrue(ModConfig.parse("life.playerDays", "-1") == null, "a value below the range was accepted");
        helper.assertTrue(ModConfig.parse("life.playerDays", "abc") == null, "text was accepted as a number");
        helper.assertTrue(ModConfig.parse("no.such.setting", "1") == null, "an unknown path was accepted");
        for (String lang : new String[] {"en_us", "ko_kr"}) {
            try (InputStream stream = DynastyGameTests.class.getResourceAsStream("/assets/colonydynasty/lang/" + lang + ".json")) {
                helper.assertTrue(stream != null, "missing language file " + lang);
                JsonObject text = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                for (String path : ModConfig.paths()) {
                    helper.assertTrue(text.has("config.colonydynasty." + path), lang + " has no name for " + path);
                    helper.assertTrue(text.has("config.colonydynasty." + path + ".tip"), lang + " has no tip for " + path);
                }
            } catch (java.io.IOException error) {
                helper.fail("cannot read language file " + lang);
            }
        }
        helper.succeed();
    }

    /** 불임 치료제는 불임인 사람을 낫게 하고 약을 하나 쓴다. 불임이 아니면 글만 보이고 약은 줄지 않는다. 나은 사람의 특성에는 불임치료가 보인다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "medicineCuresInfertility")
    public static void medicineCuresInfertility(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Wren", false, true));
        Person me = s.data.played(s.player.getUUID());
        McaBridge.wear(s.player, McaBridge.withTrait(s.level, McaBridge.newLook(s.level, false, null, null), "infertile"), 1);
        s.data.looks.put(me.id, McaBridge.withTrait(s.level, McaBridge.newLook(s.level, false, null, null), "infertile"));
        s.check(SocialService.infertile(s.data, me), "The player is not infertile to begin with");
        // 연구와 제작법이 데이터에 있다
        s.check(DynastyGameTests.class.getResource("/data/colonydynasty/researches/fertility.json") != null, "The fertility research is missing");
        s.check(DynastyGameTests.class.getResource("/data/colonydynasty/crafterrecipes/alchemist/cure_draught.json") != null, "The alchemist recipe is missing");

        ItemStack stack = new ItemStack(ModItems.CURE.get(), 2);
        ItemActions.use(s.player, stack, s.player);
        s.check(me.cured && !SocialService.infertile(s.data, me), "The medicine did not cure the player");
        s.check(stack.getCount() == 1, "The medicine was not used up once");
        s.check(Looks.traits(s.data, me).contains(Trait.TREATED) && !Looks.traits(s.data, me).contains(Trait.INFERTILE), "The cure does not show on the traits");
        // 저장하고 다시 읽어도 나은 채다
        DynastyData again = DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess());
        Person back = again.state.person(me.id);
        s.check(back.cured && !SocialService.infertile(again, back) && Looks.traits(again, back).contains(Trait.TREATED), "The cure was lost on a save");

        // 이미 나은 사람에게는 약이 줄지 않는다
        ItemActions.use(s.player, stack, s.player);
        s.check(stack.getCount() == 1, "The medicine was used on someone who is not infertile");
        s.done();
    }

    /** 혼인 기록: 두 배우자, 사별, 재혼, 이혼이 글에 나오고, 저장하고 읽어도 같다. 아이에게는 혼인 줄이 없다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "marriageLines")
    public static void marriageLines(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Lion", false, false));
        Person me = s.data.played(s.player.getUUID());
        Person ann = s.person(gifted(s, "Ann Reed", true, 60, 1));
        Person mira = s.person(gifted(s, "Mira Reed", true, 60, 2));
        me.spouses.add(ann.id);
        ann.partner = me.id;
        me.spouses.add(mira.id);
        mira.partner = me.id;
        s.check(marriageStatus(s, me).equals("text.colonydynasty.marriage_married") && marriageText(s, me).contains("Ann Reed") && marriageText(s, me).contains("Mira Reed"), "Two spouses are not both shown");

        // 한 명이 죽으면 전 배우자로 옮겨지고 기혼으로 남는다
        s.data.state.die(ann, ModConfig.rules());
        s.check(marriageStatus(s, me).equals("text.colonydynasty.marriage_married") && marriageText(s, me).contains("Ann Reed"), "The widow was not kept as a former spouse");

        // 이혼하면 두 사람 모두 이혼이다
        s.data.state.part(me, mira);
        s.check(marriageStatus(s, me).equals("text.colonydynasty.marriage_divorced") && marriageStatus(s, mira).equals("text.colonydynasty.marriage_divorced"), "A divorce is not shown on both");

        // 시민이 사별 뒤 다시 혼인하면 재혼이다
        Person husband = s.person(gifted(s, "Ned Reed", false, 60, 3));
        Person wife = s.person(gifted(s, "Eve Reed", true, 60, 4));
        Person next = s.person(gifted(s, "Frank Reed", false, 60, 5));
        wife.partner = husband.id;
        husband.partner = wife.id;
        s.data.state.die(husband, ModConfig.rules());
        s.data.state.marry(wife, next);
        s.check(marriageStatus(s, wife).equals("text.colonydynasty.marriage_again") && marriageText(s, wife).contains("Ned Reed"), "A remarriage is not shown");

        // 두 배우자 가운데 한 명과 이혼해도, 혼인 뒤에 다시 맺은 상대가 아니면 기혼이다
        Person hana = s.person(gifted(s, "Hana Reed", true, 60, 7));
        Person ivan = s.person(gifted(s, "Ivan Reed", false, 60, 8));
        Person jun = s.person(gifted(s, "Jun Reed", false, 60, 9));
        s.data.state.marry(hana, ivan);
        hana.spouses.add(jun.id);
        jun.spouses.add(hana.id);
        s.data.state.part(hana, ivan);
        s.check(marriageStatus(s, hana).equals("text.colonydynasty.marriage_married"), "A divorce from one of two spouses is not still married");

        // 예전 월드에서 이어받은 이혼이나 사별 기록은 재혼으로 치지 않는다
        Person kai = s.person(gifted(s, "Kai Reed", false, 60, 10));
        Person lia = s.person(gifted(s, "Lia Reed", true, 60, 11));
        kai.past.add(new Person.Past(lia.id, lia.name, true, true));
        s.data.state.marry(kai, s.person(gifted(s, "Mo Reed", true, 60, 12)));
        s.check(marriageStatus(s, kai).equals("text.colonydynasty.marriage_married"), "An inherited record counted as a remarriage");

        // 아이에게는 혼인 줄이 없다
        Person kid = s.person(gifted(s, "Tim Reed", false, 60, 6));
        kid.adult = false;
        s.check(Texts.marriage(s.data.state, kid, null).isEmpty(), "A child has a marriage line");

        // 저장하고 읽어도 같다
        DynastyData again = DynastyData.load(s.data.save(new CompoundTag(), s.level.registryAccess()), s.level.registryAccess());
        s.check(marriageText(again.state, again.state.person(me.id)).equals(marriageText(s, me)), "The marriage lines changed on a save");
        s.check(marriageText(again.state, again.state.person(wife.id)).equals(marriageText(s, wife)), "The remarriage changed on a save");
        s.done();
    }

    /** 가족 몫과 발전과제. 가족뿐인 정착지는 위신이 줄지 않고, 발전과제는 당사자 플레이어에게만 간다. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "familyKeepsPrestige")
    public static void familyKeepsPrestige(GameTestHelper helper) {
        Scene s = scene(helper);
        s.ok(PlayerService.found(s.player, "Lion", false, false));
        DynastyState state = s.data.state;
        Person me = s.data.played(s.player.getUUID());
        Person wife = state.addWild(UUID.randomUUID(), "Wren Lion", true, false, genome(40, 0));
        me.partner = wife.id;
        wife.partner = me.id;
        Person child = state.addChild(UUID.randomUUID(), "Leo Lion", false, genome(40, 0), me, wife);
        Person adopted = state.addWild(UUID.randomUUID(), "Ada Lion", true, false, genome(40, 0));
        adopted.guardianA = me.id;
        Person stranger = state.addWild(UUID.randomUUID(), "Stranger Hill", false, false, genome(40, 0));

        // 가족은 배우자와 입양한 아이까지 센다. 남이 한 명이 섞이면 몫이 1보다 작다
        List<Person> family = List.of(me, wife, child, adopted);
        List<Person> mixed = List.of(me, wife, child, adopted, stranger);
        s.check(state.family(me, family).size() == 3, "Spouse or adopted child is not counted as family");
        s.check(state.familyShare(me, family) == 1.0, "An all-family settlement has no full share");
        s.check(!state.family(me, mixed).contains(stranger), "A stranger was counted as family");
        s.check(DynastyState.familyReduce(8, state.familyShare(me, family), 1.0) == 0, "All family did not lose 0 prestige");
        s.check(DynastyState.familyReduce(8, state.familyShare(me, mixed), 1.0) == 2, "A mixed settlement lost the wrong prestige");
        s.check(DynastyState.familyReduce(8, state.familyShare(me, mixed), 0.0) == 8, "The shield 0 still reduced the loss");
        s.check(DynastyState.familyReduce(8, state.familyShare(me, List.of(me, stranger)), 1.0) == 8, "A lone stranger reduced the loss");
        s.check(state.familyShare(me, List.of(me)) == 0, "A settlement of one has a share");

        // 발전과제는 당사자 플레이어만 받는다. NPC가 당사자면 같은 정착지의 플레이어도 받지 않는다
        MinecraftServer server = s.level.getServer();
        DynastyData.Role firstRole = s.data.roles.get(s.player.getUUID());
        UUID second = UUID.randomUUID();
        DynastyData.Role secondRole = new DynastyData.Role();
        secondRole.person = stranger.id;
        s.data.roles.put(second, secondRole);
        Families.grantFor(server, s.data, child);
        s.check(!firstRole.family && !secondRole.family, "An NPC party gave the advancement");
        Families.grantFor(server, s.data, stranger);
        s.check(!firstRole.family && secondRole.family, "The advancement went to the wrong player");
        Families.grantFor(server, s.data, me);
        s.check(firstRole.family && secondRole.family, "The party player did not get the advancement");
        s.done();
    }

    private static String marriageStatus(Scene s, Person person) {
        return ((TranslatableContents) Texts.marriage(s.data.state, person, null).get(0).getContents()).getKey();
    }

    private static String marriageText(Scene s, Person person) {
        return marriageText(s.data.state, person);
    }

    private static String marriageText(DynastyState state, Person person) {
        return Texts.marriage(state, person, null).stream().map(Component::getString).collect(Collectors.joining("|"));
    }
}
