package com.neighborsbear.colonydynasty.gametest;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IVisitorData;
import com.minecolonies.api.entity.ModEntities;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.visitor.VisitorCitizen;
import com.mojang.authlib.GameProfile;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.client.BoardScreen;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Omen;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Route;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.core.Voyage;
import com.neighborsbear.colonydynasty.core.Want;
import com.neighborsbear.colonydynasty.core.War;
import com.neighborsbear.colonydynasty.platform.Ids;
import com.neighborsbear.colonydynasty.platform.ModItems;
import com.neighborsbear.colonydynasty.world.Board;
import com.neighborsbear.colonydynasty.world.Lands;
import com.neighborsbear.colonydynasty.world.PackLlama;
import com.neighborsbear.colonydynasty.world.PlayerService;
import com.neighborsbear.colonydynasty.world.SocialService;
import com.neighborsbear.colonydynasty.world.Soldier;
import com.neighborsbear.colonydynasty.world.Townsman;
import com.neighborsbear.colonydynasty.world.Trade;
import com.neighborsbear.colonydynasty.world.TradeShip;
import com.neighborsbear.colonydynasty.world.Wars;
import com.neighborsbear.colonydynasty.world.WorldData;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.LongStream;

import static com.neighborsbear.colonydynasty.gametest.ClientTour.aim;
import static com.neighborsbear.colonydynasty.gametest.ClientTour.aimAt;
import static com.neighborsbear.colonydynasty.gametest.ClientTour.check;
import static com.neighborsbear.colonydynasty.gametest.ClientTour.clearChat;
import static com.neighborsbear.colonydynasty.gametest.ClientTour.client;
import static com.neighborsbear.colonydynasty.gametest.ClientTour.closeScreen;
import static com.neighborsbear.colonydynasty.gametest.ClientTour.data;
import static com.neighborsbear.colonydynasty.gametest.ClientTour.expectScreen;
import static com.neighborsbear.colonydynasty.gametest.ClientTour.hold;
import static com.neighborsbear.colonydynasty.gametest.ClientTour.level;
import static com.neighborsbear.colonydynasty.gametest.ClientTour.player;
import static com.neighborsbear.colonydynasty.gametest.ClientTour.press;
import static com.neighborsbear.colonydynasty.gametest.ClientTour.rightClick;
import static com.neighborsbear.colonydynasty.gametest.ClientTour.server;
import static com.neighborsbear.colonydynasty.gametest.ClientTour.shot;
import static com.neighborsbear.colonydynasty.gametest.ClientTour.type;

/** 진짜 지형에서 이웃 마을, 외교, 전쟁, 국가, 원정, 대관식을 차례로 보여 준다. ./gradlew runTour -Ptour=world */
final class WorldTour {
    static final long SEED = 20240512L;

    /** Rural Routes의 무역소가 있는 자리. */
    private static BlockPos post;
    private static BlockPos village;
    private static Land land;
    private static IColony colony;

    private WorldTour() {
    }

    private static WorldData world() {
        return WorldData.get(level().getServer());
    }

    private static int top(int x, int z) {
        level().getChunk(x >> 4, z >> 4);
        return level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /** 마을 가운데에서 이만큼 떨어진 곳에, 땅에서 up만큼 위에 선다. */
    private static void stand(int wait, int dx, int dz, int up) {
        server(wait, () -> {
            int x = land.x + dx;
            int z = land.z + dz;
            player().getAbilities().flying = up > 0;
            player().onUpdateAbilities();
            player().teleportTo(level(), x + 0.5, top(x, z) + up, z + 0.5, 0, 0);
        });
    }

    private static void lookAt(int dx, int dz, int up) {
        server(2, () -> {
            Vec3 pos = new Vec3(land.x + dx, land.y + up, land.z + dz);
            Minecraft.getInstance().execute(() -> ClientTour.face(pos));
        });
    }

    private static Townsman folk(int slot) {
        return level().getEntitiesOfClass(Townsman.class, new AABB(new BlockPos(land.x, land.y, land.z)).inflate(120)).stream()
                .filter(t -> !(t instanceof Soldier) && t.slot == slot && land.id.equals(t.land)).findFirst().orElseThrow();
    }

    private static void visit(int slot) {
        server(5, () -> {
            Townsman townsman = folk(slot);
            townsman.setNoAi(true);
            BlockPos pos = townsman.blockPosition();
            // 앞이 트인 쪽에 선다
            BlockPos front = List.of(pos.south(2), pos.north(2), pos.east(2), pos.west(2)).stream()
                    .filter(p -> level().getBlockState(p).isAir() && level().getBlockState(p.above()).isAir()).findFirst().orElse(pos.south(2));
            // 긴 풀이 클릭을 가로채지 않게 베어 둔다
            for (BlockPos each : BlockPos.betweenClosed(pos.offset(-3, 0, -3), pos.offset(3, 2, 3))) {
                if (level().getBlockState(each).canBeReplaced()) {
                    level().setBlock(each, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            player().teleportTo(level(), front.getX() + 0.5, townsman.getY(), front.getZ() + 0.5, 0, 0);
        });
        aim(() -> folk(slot));
    }

    private static void board(String command, String name) {
        client(5, () -> Minecraft.getInstance().player.connection.sendCommand("dynasty " + command));
        expectScreen("the board opens: " + command, BoardScreen.class);
        shot(15, name);
    }

    private static void select(int row) {
        client(5, () -> ((BoardScreen) Minecraft.getInstance().screen).select(row));
    }

    static void script() {
        server(60, () -> {
            level().setDayTime(3000);
            BlockPos spawn = level().getSharedSpawnPos();
            long start = System.nanoTime();
            var plains = level().registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(BuiltinStructures.VILLAGE_PLAINS);
            var source = level().getChunkSource();
            // 고른 땅에 선 마을을 고른다
            int best = Integer.MAX_VALUE;
            for (int i = 0; i < 6; i++) {
                var found = source.getGenerator().findNearestMapStructure(level(), HolderSet.direct(plains), spawn.offset(i % 3 * 900 - 900, 0, i / 3 * 900), 40, false);
                if (found == null) {
                    continue;
                }
                List<Integer> heights = new ArrayList<>();
                for (int dx = -60; dx <= 60; dx += 20) {
                    for (int dz = -60; dz <= 60; dz += 20) {
                        heights.add(source.getGenerator().getBaseHeight(found.getFirst().getX() + dx, found.getFirst().getZ() + dz, Heightmap.Types.OCEAN_FLOOR_WG, level(), source.randomState()));
                    }
                }
                int rough = Collections.max(heights) - Collections.min(heights) + (Collections.min(heights) < level().getSeaLevel() ? 30 : 0);
                if (rough < best) {
                    best = rough;
                    village = found.getFirst();
                }
            }
            ColonyDynasty.LOGGER.info("TOUR village {} from {} in {} ms", village, spawn, (System.nanoTime() - start) / 1_000_000);
            player().getAbilities().flying = true;
            player().onUpdateAbilities();
            player().teleportTo(level(), village.getX(), 130, village.getZ(), 0, 40);
        });
        check("a vanilla village became a neighbor", () -> {
            land = world().lands.values().stream().min(Comparator.comparingDouble(l -> l.distance(village.getX(), village.getZ()))).orElse(null);
            ColonyDynasty.LOGGER.info("TOUR lands {}", world().lands.values().stream().map(l -> l.name + " " + l.scale + " " + l.x + "," + l.y + "," + l.z).toList());
            return land != null && land.distance(village.getX(), village.getZ()) < 120;
        });
        check("it was generated with colony buildings", () -> land.plots.stream().anyMatch(p -> p.level > 0));
        client(1, () -> Minecraft.getInstance().options.renderDistance().set(12));
        // 가까운 곳에는 작은 마을만 있다. 큰 마을의 모습을 보기 위해 도시로 바꾸고 발전도를 올려 둔다
        server(1, () -> {
            boolean small = land.scale.ordinal() <= Scale.TOWN.ordinal();
            ColonyDynasty.LOGGER.info("TOUR {} the nearest village is small: {}", small ? "PASS" : "FAIL", land.scale);
            Land first = land;
            world().lands.remove(first.id);
            // 도시로 다시 올리면 id가 달라진다. 먼저 나와 있던 사람을 두면 장부에 없는 사람과 이야기하게 된다
            level().getEntitiesOfClass(Townsman.class, new AABB(new BlockPos(first.x, first.y, first.z)).inflate(120)).stream()
                    .filter(t -> first.id.equals(t.land)).forEach(Townsman::discard);
            land = Lands.register(level(), first.x, first.z, Scale.CITY);
            land.plots.addAll(first.plots);
            land.searched = first.searched;
            land.style = first.style;
            land.growth = 72;
            land.people = land.scale.people * 0.9;
        });
        stand(100, 0, 58, 34);
        lookAt(0, 0, 0);
        shot(60, "30_village_before");
        client(2600, () -> { });
        server(1, () -> ColonyDynasty.LOGGER.info("TOUR plots {} searched {} style {}", land.plots.stream().map(p -> p.kind + p.level + "@" + p.x + "," + p.y + "," + p.z).toList(), land.searched, land.style));
        check("buildings were raised", () -> land.plots.stream().filter(p -> p.level > 0).count() >= 6);
        stand(5, 0, 58, 34);
        lookAt(0, 0, 0);
        shot(40, "31_village_after");
        stand(5, 46, 0, 16);
        lookAt(0, 0, 4);
        shot(40, "32_village_side");

        // 사람과 이야기하고 거래한다
        visit(1);
        shot(60, "33_trader");
        hold(() -> ItemStack.EMPTY);
        rightClick();
        expectScreen("a neighbor talks", BoardScreen.class);
        shot(15, "34_folk_talk");
        press(3, "act.colonydynasty.chat");
        press(10, "act.colonydynasty.trade");
        expectScreen("the trader trades", MerchantScreen.class);
        shot(12, "35_folk_trade");
        closeScreen();
        visit(0);
        server(10, () -> Board.openFolk(player(), folk(0)));
        shot(15, "36_ruler_talk");
        select(1);
        shot(15, "37_land");
        press(3, "act.colonydynasty.join");
        shot(12, "38_joined");
        press(3, "act.colonydynasty.work");
        shot(12, "39_errand");
        closeScreen();
        clearChat();
        server(5, () -> {
            world().homes.clear();
            data().played(player().getUUID()).colony = null;
        });

        // 정착지를 세우고 이웃들을 만난다
        server(5, () -> {
            // 둘레가 트인 곳을 고른다
            BlockPos center = null;
            for (int i = 0; i < 40 && center == null; i++) {
                int x = land.x + 260 + 24 * i;
                int y = top(x, land.z);
                boolean open = level().getBlockState(new BlockPos(x, y - 1, land.z)).is(Blocks.GRASS_BLOCK);
                for (int j = 0; j < 8 && open; j++) {
                    int px = x + (int) (Math.cos(j * Math.PI / 4) * 20);
                    int pz = land.z + (int) (Math.sin(j * Math.PI / 4) * 20);
                    open = Math.abs(top(px, pz) - y) < 5 && level().getBlockState(new BlockPos(px, top(px, pz) - 1, pz)).is(Blocks.GRASS_BLOCK);
                }
                center = open ? new BlockPos(x, y, land.z) : null;
            }
            center = center == null ? new BlockPos(land.x + 420, top(land.x + 420, land.z), land.z) : center;
            player().teleportTo(level(), center.getX(), center.getY(), center.getZ(), 0, 0);
        });
        server(100, () -> {
            colony = IColonyManager.getInstance().createColony(level(), player().blockPosition(), player(), "에버하트 마을", "Medieval Oak");
            colony.getCitizenManager().setMaxCitizens(50);
            PlayerService.found(player(), "에버하트", false, false);
            String[] names = {"가론 밀러", "도리스 밀러", "헨릭 애시", "마야 리드", "토빈 문", "엘사 그레이", "로웬 에버하트"};
            for (int i = 0; i < names.length; i++) {
                ICitizenData citizen = Citizens.create(colony, names[i], i % 2 == 1, false, null);
                Citizens.spawn(colony, citizen, player().blockPosition().offset(i, 0, 3));
                Person person = Citizens.person(data(), citizen);
                if (i == 6) {
                    person.house = data().state.houseOf(Citizens.key(colony)).id;
                    person.houseGeneration = 2;
                } else if (i > 1) {
                    SocialService.bond(data(), data().played(player().getUUID()), person).opinion = -70;
                }
            }
            player().getInventory().add(new ItemStack(Items.GOLD_INGOT, 64));
            Scale[] scales = {Scale.HAMLET, Scale.CITY, Scale.REALM, Scale.EMPIRE, Scale.TOWN};
            int[] opinions = {40, 62, -45, 5, 20};
            for (int i = 0; i < scales.length; i++) {
                Land other = Lands.register(level(), land.x + 900 * (i + 1), land.z - 500 * i, scales[i]);
                other.known = true;
                other.relation(player().getUUID()).opinion = opinions[i];
            }
            land.relation(player().getUUID()).opinion = 45;
        });
        closeScreen();
        board("offices", "40_court");
        select(1);
        shot(12, "41_office");
        board("world", "42_world");
        press(3, "act.colonydynasty.envoy");
        press(10, "act.colonydynasty.route_new");
        press(10, "act.colonydynasty.royal_marriage");
        shot(12, "43_diplomacy");
        // 배가 뜰 물을 만든다
        server(20, () -> {
            BlockPos center = colony.getCenter();
            for (BlockPos each : BlockPos.betweenClosed(center.offset(-32, -2, -32), center.offset(32, 14, 21))) {
                level().setBlock(each, (each.getY() < center.getY() ? Blocks.GRASS_BLOCK : Blocks.AIR).defaultBlockState(), 2);
            }
            for (BlockPos each : BlockPos.betweenClosed(center.offset(-13, -3, 22), center.offset(13, 12, 80))) {
                level().setBlock(each, (each.getY() < center.getY() - 2 ? Blocks.STONE : each.getY() < center.getY() ? Blocks.WATER : Blocks.AIR).defaultBlockState(), 2);
            }
        });
        board("voyage", "44_voyage");
        select(2);
        press(12, "act.colonydynasty.sail_1");
        shot(12, "45_voyage_out");
        closeScreen();

        // 길 위의 상단과 배. 떠난 지 20초쯤 된 때로 맞춘다
        clearChat();
        server(5, () -> player().teleportTo(level(), colony.getCenter().getX() + 4, colony.getCenter().getY() + 1, colony.getCenter().getZ() + 4, 0, 0));
        server(100, () -> {
            Route route = world().routes.get(0);
            level().getServer().getWorldData().overworldData().setGameTime((route.due - Route.days(Trade.length(level().getServer(), route))) * Life.DAY + 60);
            Voyage v = world().voyages.get(0);
            long now = level().getGameTime();
            world().voyages.set(0, new Voyage(v.id(), v.player(), v.colony(), v.kind(), v.reach(), v.people(), now - 400, now + 40000, v.seed()));
        });
        client(100, () -> { });
        check("a caravan is on the road", () -> !level().getEntitiesOfClass(PackLlama.class, player().getBoundingBox().inflate(90)).isEmpty());
        server(5, () -> {
            PackLlama llama = level().getEntitiesOfClass(PackLlama.class, player().getBoundingBox().inflate(90)).get(0);
            player().teleportTo(level(), llama.getX() - 1, top(llama.getBlockX() - 1, llama.getBlockZ() + 5), llama.getZ() + 5, 0, 0);
        });
        aim(() -> level().getEntitiesOfClass(PackLlama.class, player().getBoundingBox().inflate(40)).stream().findFirst().orElse(null));
        shot(30, "59_caravan");
        server(60, () -> player().teleportTo(level(), colony.getCenter().getX() + 9, colony.getCenter().getY() + 1, colony.getCenter().getZ() + 58, 0, 0));
        check("a ship is at sea", () -> !level().getEntitiesOfClass(TradeShip.class, new AABB(colony.getCenter()).inflate(130)).isEmpty());
        server(5, () -> {
            var ship = level().getEntitiesOfClass(TradeShip.class, new AABB(colony.getCenter()).inflate(130)).get(0);
            player().getAbilities().flying = true;
            player().onUpdateAbilities();
            player().teleportTo(level(), ship.getX() + 7, ship.getY() + 3, ship.getZ() + 7, 0, 0);
        });
        aim(() -> level().getEntitiesOfClass(TradeShip.class, new AABB(colony.getCenter()).inflate(130)).stream().findFirst().orElse(null));
        shot(12, "60_ship");
        server(1, () -> {
            var ship = level().getEntitiesOfClass(TradeShip.class, new AABB(colony.getCenter()).inflate(130)).get(0);
            ColonyDynasty.LOGGER.info("TOUR ship {} crew {} center {}", ship.position(), ship.getPassengers().size(), colony.getCenter());
        });
        client(100, () -> { });
        server(5, () -> {
            var ship = level().getEntitiesOfClass(TradeShip.class, new AABB(colony.getCenter()).inflate(130)).get(0);
            ColonyDynasty.LOGGER.info("TOUR ship {} five seconds later", ship.position());
        });

        // 선술집의 방문자
        server(40, () -> {
            player().teleportTo(level(), colony.getCenter().getX(), colony.getCenter().getY(), colony.getCenter().getZ(), 0, 0);
            IVisitorData visitor = (IVisitorData) colony.getVisitorManager().createAndRegisterCivilianData();
            visitor.setRecruitCosts(new ItemStack(Items.GOLD_INGOT, 4));
            // 마을 회관이 없어 MineColonies가 세워 주지 않으므로 직접 세운다
            VisitorCitizen body = (VisitorCitizen) ModEntities.VISITOR.create(level());
            body.setUUID(visitor.getUUID());
            BlockPos at = colony.getCenter().offset(0, 0, -3);
            body.setPos(at.getX() + 0.5, top(at.getX(), at.getZ()), at.getZ() + 0.5);
            body.setNoAi(true);
            level().addFreshEntity(body);
            body.setCitizenId(visitor.getId());
            body.getCitizenColonyHandler().setColonyId(colony.getID());
            body.getCitizenColonyHandler().registerWithColony(colony.getID(), visitor.getId());
        });
        aim(() -> level().getEntitiesOfClass(AbstractEntityCitizen.class, player().getBoundingBox().inflate(12)).stream().filter(c -> c.getCitizenData() instanceof IVisitorData).findFirst().orElse(null));
        hold(() -> ItemStack.EMPTY);
        rightClick();
        shot(20, "61_rumor_window");
        closeScreen();
        shot(5, "62_rumor");

        // 다른 플레이어의 나라에 전쟁을 신청한다
        server(20, () -> {
            var wolf = FakePlayerFactory.get(level(), new GameProfile(UUID.randomUUID(), "늑대"));
            BlockPos pos = colony.getCenter().offset(0, 0, 420);
            level().getChunk(pos);
            wolf.setPos(pos.getX(), top(pos.getX(), pos.getZ()), pos.getZ());
            IColonyManager.getInstance().createColony(level(), wolf.blockPosition(), wolf, "늑대 마을", "Medieval Oak");
        });
        board("world", "63_rivals");
        client(5, () -> {
            BoardScreen screen = (BoardScreen) Minecraft.getInstance().screen;
            screen.select(world().lands.values().stream().filter(l -> l.known).toList().size());
        });
        shot(12, "64_rival");
        press(3, "act.colonydynasty.challenge_gold");
        shot(12, "65_challenge");
        check("the challenge waits for an answer", () -> world().rivalries.size() == 1);
        closeScreen();
        server(5, () -> world().rivalries.clear());

        // 전쟁
        clearChat();
        server(5, () -> {
            land.relation(player().getUUID()).allied = false;
            land.relation(player().getUUID()).opinion = -40;
            Wars.declare(player(), land, false);
            land.army = Math.max(land.army, 40);
            int soldiers = Wars.raid(player(), land);
            // 멀리서 걸어오는 병사를 화면 앞으로 당긴다
            int i = 0;
            for (Soldier soldier : level().getEntitiesOfClass(Soldier.class, player().getBoundingBox().inflate(160))) {
                BlockPos at = player().blockPosition().offset(-3 + 2 * i, 0, -8 - i % 2 * 2);
                soldier.teleportTo(at.getX(), top(at.getX(), at.getZ()), at.getZ());
                i++;
            }
            ColonyDynasty.LOGGER.info("TOUR soldiers {}", soldiers);
        });
        aim(() -> level().getEntitiesOfClass(Soldier.class, player().getBoundingBox().inflate(120)).stream().min(Comparator.comparingDouble(s -> s.distanceToSqr(player()))).orElse(null));
        shot(12, "46_raid");
        server(1, () -> level().getEntitiesOfClass(Soldier.class, player().getBoundingBox().inflate(160)).forEach(s -> s.discard()));
        board("world", "47_war");
        server(5, () -> {
            War war = land.relation(player().getUUID()).war;
            for (int i = 0; i < 60 && !war.fallen; i++) {
                war.score = Math.max(war.score, 70);
                land.army = 1;
                Wars.battle(player(), land, war);
            }
        });
        check("the neighbor fell", () -> land.relation(player().getUUID()).war.fallen);
        shot(5, "48_victory_title");
        board("world", "49_fallen");
        press(3, "act.colonydynasty.annex");
        shot(3, "50_annex_confirm");
        press(3, "gui.yes");
        check("the neighbor is ours", () -> player().getUUID().equals(land.owner));
        server(5, () -> world().lands.values().stream().filter(l -> l.scale == Scale.HAMLET && l != land).findFirst().orElseThrow().owner = player().getUUID());
        board("nation", "51_nation_before");
        client(3, () -> Minecraft.getInstance().screen.setFocused(Minecraft.getInstance().screen.children().stream().filter(c -> c instanceof EditBox).findFirst().orElseThrow()));
        type("에버하트");
        press(3, "act.colonydynasty.found_nation");
        shot(12, "52_nation");
        check("the nation was founded", () -> world().nations.size() == 1);
        closeScreen();
        shot(8, "53_nation_title");

        // 대관식
        clearChat();
        server(20, () -> {
            BlockPos pos = player().blockPosition();
            for (BlockPos each : BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(3, 4, 5))) {
                level().setBlockAndUpdate(each, each.getY() < pos.getY() ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
            level().setBlockAndUpdate(pos.offset(0, 0, 2), ModItems.THRONE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
            // 투어는 창을 바로 없애서 서버에는 거래 창이 열린 채 남는다. 닫아야 머리의 왕관이 화면에 전해진다
            player().closeContainer();
            player().setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.CROWN.get()));
            Vec3 throne = Vec3.atCenterOf(pos.offset(0, 0, 2)).add(0, -0.2, 0);
            Minecraft.getInstance().execute(() -> ClientTour.face(throne));
        });
        shot(20, "54_throne");
        rightClick();
        server(5, () -> {
            Vec3 ahead = player().getEyePosition().add(0, 0, -20);
            Minecraft.getInstance().execute(() -> {
                ClientTour.face(ahead);
                Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            });
        });
        shot(8, "55_coronation");
        client(1, () -> ColonyDynasty.LOGGER.info("TOUR head {}", Minecraft.getInstance().player.getItemBySlot(EquipmentSlot.HEAD)));
        shot(100, "55b_throne_sit");
        check("the king was crowned", () -> data().state.houseOf(Citizens.key(colony)).anointed != null);
        client(5, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        server(5, () -> player().stopRiding());
        board("story", "56_story");
        closeScreen();

        // 파괴한 마을
        server(5, () -> {
            land.owner = null;
            land.relation(player().getUUID()).war = new War(War.Cause.BORDER, false);
            Wars.decide(player(), land, "raze");
        });
        stand(5, 46, 0, 16);
        lookAt(0, 0, 4);
        client(1200, () -> { });
        shot(20, "57_ruins");
        check("the avenger is on the way", () -> world().omens.stream().anyMatch(o -> o.kind() == Omen.Kind.AVENGER));
        board("life", "58_life");
        closeScreen();

        // 먼 곳에서 땅과 함께 만들어진 큰 나라. 건물을 더 짓기 전의 모습이다
        server(5, () -> {
            var villages = level().registryAccess().registryOrThrow(Registries.STRUCTURE).getTag(StructureTags.VILLAGE).orElseThrow();
            for (int i = 0; i < 12; i++) {
                double angle = i * Math.PI / 6;
                var found = level().getChunkSource().getGenerator().findNearestMapStructure(level(), villages, new BlockPos((int) (Math.cos(angle) * 9000), 64, (int) (Math.sin(angle) * 9000)), 20, false);
                if (found == null) {
                    continue;
                }
                level().getChunk(found.getFirst());
                Lands.discoverNow();
                land = world().lands.values().stream().min(Comparator.comparingDouble(l -> l.distance(found.getFirst().getX(), found.getFirst().getZ()))).orElseThrow();
                ColonyDynasty.LOGGER.info("TOUR far {} {} {} buildings {} at {}", land.name, land.scale, land.style, land.plots.size(), found.getFirst());
                if (land.scale.ordinal() >= Scale.CITY.ordinal()) {
                    break;
                }
            }
        });
        stand(5, 0, 80, 60);
        lookAt(0, 0, 0);
        stand(200, 0, 80, 45);
        lookAt(0, 0, 0);
        shot(20, "66_far_nation");
        stand(5, 0, 34, 12);
        lookAt(0, 0, 4);
        shot(20, "67_far_nation_close");

        // 바라는 것: 망원경으로 보고 와서 이야기해 준다
        server(5, () -> {
            var relation = land.relation(player().getUUID());
            relation.opinion = 10;
            relation.favor(0).turn = LongStream.range(0, 2000).filter(i -> Want.of(land.seed, 0, i).what().equals("axolotl")).findFirst().orElseThrow();
            land.known = true;
        });
        visit(1);
        server(10, () -> Board.openFolk(player(), folk(1)));
        select(1);
        shot(15, "68_wish");
        closeScreen();
        stand(5, 0, 30, 6);
        server(20, () -> {
            Mob axolotl = EntityType.AXOLOTL.create(level());
            axolotl.setPos(player().getX() + 6, player().getY(), player().getZ());
            axolotl.setNoAi(true);
            axolotl.setNoGravity(true);
            level().addFreshEntity(axolotl);
        });
        hold(() -> new ItemStack(Items.SPYGLASS));
        aim(() -> level().getEntitiesOfClass(Axolotl.class, player().getBoundingBox().inflate(16)).stream().findFirst().orElse(null));
        // 모드는 Wants.INTERVAL마다 살핀다. 키를 누르고 있지 않으면 클라이언트가 망원경을 바로 내린다
        client(10, () -> Minecraft.getInstance().options.keyUse.setDown(true));
        client(50, () -> { });
        check("the spyglass found the animal", () -> land.relation(player().getUUID()).favor(0).seen);
        client(5, () -> Minecraft.getInstance().options.keyUse.setDown(false));
        visit(1);
        server(10, () -> Board.openFolk(player(), folk(1)));
        select(2);
        press(10, "act.colonydynasty.wish_grant");
        shot(15, "69_wish_granted");
        check("the wish was granted", () -> land.relation(player().getUUID()).favor(0).turn < 0);
        closeScreen();

        // Rural Routes가 함께 있으면 마을의 무역소에서 거래한다
        if (BuiltInRegistries.BLOCK.containsKey(Ids.of("ruralroutes", "trade_station"))) {
            server(5, () -> {
                for (int cx = -7; cx <= 7; cx++) {
                    for (int cz = -7; cz <= 7; cz++) {
                        level().getChunk((land.x >> 4) + cx, (land.z >> 4) + cz).getBlockEntitiesPos().stream()
                                .filter(p -> level().getBlockState(p).is(BuiltInRegistries.BLOCK.get(Ids.of("ruralroutes", "trade_station")))).findFirst().ifPresent(p -> post = p);
                    }
                }
            });
            check("the village has a trade post", () -> post != null);
            server(60, () -> {
                player().getAbilities().flying = true;
                player().onUpdateAbilities();
                player().teleportTo(level(), post.getX() + 14, post.getY() + 9, post.getZ() + 14, 0, 0);
            });
            client(2, () -> ClientTour.face(post.getCenter()));
            hold(() -> ItemStack.EMPTY);
            shot(60, "70_trade_post");
            server(10, () -> player().teleportTo(level(), post.getX() + 0.5, post.getY() + 1.2, post.getZ() + 0.5, 0, 0));
            server(20, () -> player().gameMode.useItemOn(player(), level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(post.getCenter(), Direction.UP, post, false)));
            check("the trade post opens", () -> Minecraft.getInstance().screen != null);
            shot(20, "71_trade_post_open");
            closeScreen();
        }
        ClientTour.finish();
    }
}
