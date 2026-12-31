package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.core.colony.jobs.JobHealer;
import com.minecolonies.core.colony.jobs.guard.JobRanger;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Formation;
import com.neighborsbear.colonydynasty.core.Battle;
import com.neighborsbear.colonydynasty.core.Engine;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Conscription;
import com.neighborsbear.colonydynasty.core.Policy;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.Service;
import com.neighborsbear.colonydynasty.core.Rivalry;
import com.neighborsbear.colonydynasty.core.War;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModEntities;
import com.neighborsbear.colonydynasty.platform.ModItems;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** 전쟁의 싸움을 전장에서 치른다. 우리 병사는 플레이어 곁에 모이고, 적은 이웃 쪽에서 몰려온다. */
public final class Battles {
    /** 이만큼의 틱마다 싸움이 한 걸음 나아간다. */
    static final int STEP = 10;
    /** 플레이어가 전장 이 칸 안에 있어야 싸운다. 지휘 화면의 자리도 이 안이어야 한다. */
    static final double REACH = 160;
    /** 전장을 떠난 채 이 틱이 지나면 후퇴로 본다. 60초다. */
    private static final long AWAY = 1200;
    /** 플레이어끼리의 싸움에서 한쪽이 접속을 끊은 채 이 틱이 지나면 물러난 것으로 본다. 서버 틱으로 3분이다. */
    private static final long ABSENT = 3600;
    /** 다친 병사를 다시 부를 수 없는 날수. */
    private static final int WOUND_DAYS = 3;
    /** 적 병사는 전투가 끝날 때까지 물러나지 않는다. */
    private static final int STAY = Integer.MAX_VALUE / 2;
    private static final Random RANDOM = new Random();
    /** 플레이어마다의 싸움 막대. */
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();

    /** 한 걸음에 나가는 적과 나오는 우리 병사의 최대 수. 많은 인원이 한꺼번에 멈추지 않게 나눈다. */
    private static final int SENT = 20;
    /** 적 한 명에게 붙는 우리 병사의 수. 이보다 많으면 다른 적을 먼저 고른다. */
    private static final int PER_FOE = 3;
    /** 싸움마다 이번 걸음의 적 목록. 우리 병사가 가장 가까운 적을 고를 때 쓴다. 저장하지 않는다. */
    private static final Map<Battle, List<LivingEntity>> FOES = new HashMap<>();
    /** 이번 걸음에 적마다 붙은 우리 병사 수. 걸음이 바뀔 때 비운다. */
    private static final Map<LivingEntity, Integer> LOAD = new IdentityHashMap<>();

    /** 집에 돌아왔지만 몸이 아직 나타나지 않은 부상자. 나타나면 체력을 깎는다. */
    private static final List<Battle.Troop> HURTING = new ArrayList<>();

    private Battles() {
    }

    /** 세계를 비울 때 막대도 비운다. */
    public static void clear() {
        BARS.values().forEach(ServerBossEvent::removeAllPlayers);
        BARS.clear();
        HURTING.clear();
        FOES.clear();
        LOAD.clear();
    }

    /** 다친 시민의 체력을 넷에 하나로 줄인다. 몸이 아직 없으면 거짓. */
    private static boolean weaken(Battle.Troop troop) {
        IColony colony = Citizens.byKey(troop.colony);
        ICitizenData citizen = colony == null ? null : colony.getCitizenManager().getCivilian(troop.citizen);
        if (citizen == null) {
            return true;
        }
        citizen.getEntity().ifPresent(body -> body.setHealth(body.getMaxHealth() / 4));
        return citizen.getEntity().isPresent();
    }

    // ---- 시작 ----

    /** 이 싸움을 지금 열 수 있는지. 못 하면 이유를 돌려준다. */
    static Component why(ServerPlayer player, Land land, Battle.Kind kind) {
        Relation relation = land.relation(player.getUUID());
        if (relation.war == null || busy(WorldData.get(player.server), player.getUUID())) {
            return Act.why("battle_busy");
        }
        boolean here = player.level().dimension().location().toString().equals(land.dimension);
        double distance = land.distance(player.getX(), player.getZ());
        if (kind == Battle.Kind.FIELD) {
            boolean colony = Citizens.at(player.serverLevel(), player.blockPosition()) != null;
            return !here || distance < 200 || distance >= Wars.BORDER || colony ? Act.why("battle_site") : null;
        }
        return here && distance < Lands.RADIUS ? null : Act.why("battle_near", Lands.RADIUS);
    }

    /** 싸움을 연다. 우리 병사는 정착지의 어른 경비병 가운데 고른다. */
    public static Result begin(ServerPlayer player, Land land, Battle.Kind kind) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        War war = land.relation(player.getUUID()).war;
        if (war == null || war.fallen) {
            return Result.fail("not_now");
        }
        if (busy(data, player.getUUID())) {
            return Result.fail("battle_busy");
        }
        BlockPos center;
        String dimension;
        IColony garrison = null;
        if (kind == Battle.Kind.DEFEND) {
            IColony colony = home(player);
            if (colony == null) {
                return Result.fail("battle_site");
            }
            garrison = colony;
            center = colony.getCenter();
            dimension = colony.getDimension().location().toString();
        } else {
            Component why = why(player, land, kind);
            if (why != null) {
                return new Result(false, Component.empty().append(why).withStyle(ChatFormatting.RED));
            }
            center = kind == Battle.Kind.FIELD ? player.blockPosition() : new BlockPos(land.x, player.getBlockY(), land.z);
            dimension = kind == Battle.Kind.FIELD ? player.level().dimension().location().toString() : land.dimension;
        }
        Battle battle = new Battle(kind, dimension, center.getX(), center.getY(), center.getZ(), Battle.foes(kind, land.army, ModConfig.maxFoes()));
        battle.front = ModConfig.battleFront();
        battle.troops.addAll(recruit(server, player.getUUID(), data, garrison));
        // 마을에 남아 지키는 수. 치료사도 남지만 싸우지 않아 세지 않는다
        battle.garrison = garrison == null ? 0 : (int) candidates(server, player.getUUID(), data, garrison).stream().filter(troop -> troop.origin == Battle.Origin.GUARD && troop.role != Battle.Role.HEALER).count();
        pay(player, battle);
        // 이번에 데려간 구성을 "지난 구성"으로 남긴다
        data.lastBattle.put(player.getUUID(), battle.troops.stream().filter(troop -> troop.person != null).map(troop -> troop.person).toList());
        for (Battle.Troop troop : battle.troops) {
            IColony colony = Citizens.byKey(troop.colony);
            ICitizenData citizen = colony == null ? null : colony.getCitizenManager().getCivilian(troop.citizen);
            if (citizen != null) {
                away(colony, citizen);
            }
        }
        if (kind == Battle.Kind.DEFEND) {
            Sieges.foes(land, battle);
        }
        war.battle = battle;
        war.ticks = Life.DAY;
        data.setDirty();
        Wars.everyone(player, Component.translatable("message.colonydynasty.battle_muster", land.name, battle.troops.size() + battle.garrison).withStyle(ChatFormatting.GOLD));
        return Result.ok("battle_begun", land.name);
    }

    /** 모병제의 지원병에게 싸움을 열 때 돈을 준다. 넷마다 금 1이고 올림이다. 모자라면 있는 만큼 주고, 못 받은 지원병은 체력과 피해가 0.85배다. */
    private static void pay(ServerPlayer player, Battle battle) {
        int volunteers = (int) battle.troops.stream().filter(troop -> troop.origin == Battle.Origin.VOLUNTEER).count();
        int gold = Math.min(Service.levyGold(volunteers), CourtService.gold(player));
        if (gold > 0) {
            CourtService.pay(player, gold);
        }
        int paid = Service.paidVolunteers(gold, volunteers);
        int seen = 0;
        for (Battle.Troop troop : battle.troops) {
            if (troop.origin == Battle.Origin.VOLUNTEER) {
                troop.unpaid = seen++ >= paid;
            }
        }
        if (paid < volunteers) {
            player.sendSystemMessage(Component.translatable("message.colonydynasty.volunteer_unpaid", volunteers - paid).withStyle(ChatFormatting.RED));
        }
    }

    /** 이웃이 쳐들어올 곳. 플레이어가 지금 다스리는 정착지 안에 있을 때만 온다. */
    private static IColony home(ServerPlayer player) {
        IColony colony = Citizens.at(player.serverLevel(), player.blockPosition());
        return colony != null && Realm.isKing(player, colony) ? colony : null;
    }

    /** 이 플레이어가 치르고 있는 싸움이 있는지. 이웃과의 싸움이든 플레이어끼리의 싸움이든 한 번에 하나만 치른다. */
    static boolean busy(WorldData data, UUID player) {
        return data.lands.values().stream().map(land -> land.relations.get(player))
                .anyMatch(relation -> relation != null && relation.war != null && relation.war.battle != null)
                || data.rivalries.stream().anyMatch(rivalry -> rivalry.has(player) && rivalry.battleOf(player) != null);
    }

    /** 분대에 넣어 둘 수 있는 사람. 지금 제도로 부를 수 있는 어른이면 된다. 모병제는 날마다 나서는 사람이 달라 어른이면 모두 넣을 수 있다. */
    static boolean drillable(MinecraftServer server, UUID player, ICitizenData citizen, Person person) {
        if (citizen.isChild()) {
            return false;
        }
        return fighter(citizen) || switch (WorldData.get(server).policy(player).conscription()) {
            case LEVY -> !person.female;
            case UNIVERSAL, VOLUNTEER -> true;
            case GUARDS -> false;
        };
    }

    /** 제도로 싸움에 나갈 사람의 출처. 고르기 목록이 쓴다. 없으면 null. */
    static Battle.Origin enlisted(MinecraftServer server, UUID player, ICitizenData citizen, Person person) {
        return origin(WorldData.get(server).policy(player), citizen, person, Stories.day(server));
    }

    /** 전투원이 될 수 있는 사람인지: 경비병이나 치료사 직업이고, 어른이다. */
    static boolean fighter(ICitizenData citizen) {
        var job = citizen.getJob();
        return job != null && (job.isGuard() || job instanceof JobHealer);
    }

    /** 병종: 치료사는 HEALER, 궁수 직업이나 활과 쇠뇌를 든 사람은 ARCHER, 그 밖은 MELEE. */
    static Battle.Role role(ICitizenData citizen) {
        if (citizen.getJob() instanceof JobHealer) {
            return Battle.Role.HEALER;
        }
        if (citizen.getJob() instanceof JobRanger) {
            return Battle.Role.ARCHER;
        }
        var inventory = citizen.getInventory();
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem) {
                return Battle.Role.ARCHER;
            }
        }
        return Battle.Role.MELEE;
    }

    /** 이 사람이 제도로 싸움에 나가는 출처. 경비병과 치료사는 GUARD다. 제도가 부르면 징집은 LEVY, 지원은 VOLUNTEER다. 그 밖은 null이다. 아이는 어떤 길로도 나오지 않는다. */
    static Battle.Origin origin(Policy policy, ICitizenData citizen, Person person, long today) {
        if (citizen.isChild()) {
            return null;
        }
        if (fighter(citizen)) {
            return Battle.Origin.GUARD;
        }
        return switch (policy.conscription()) {
            case LEVY -> person.female ? null : Battle.Origin.LEVY;
            case UNIVERSAL -> Battle.Origin.LEVY;
            case VOLUNTEER -> Service.volunteers(person.id, today, happiness(citizen)) ? Battle.Origin.VOLUNTEER : null;
            case GUARDS -> null;
        };
    }

    /** 시민의 행복(0~10). 제도가 준 몫까지 더해진 값이다. */
    static double happiness(ICitizenData citizen) {
        return citizen.getCitizenHappinessHandler().getHappiness(citizen.getColony(), citizen);
    }

    /** 지금 이 플레이어가 싸움을 열면 모일 사람 수: 경비병, 징집, 지원, 의무병 순. 남김과 최대 인원을 따른다. */
    public static int[] muster(MinecraftServer server, UUID player) {
        int[] men = new int[4];
        for (Battle.Troop troop : recruit(server, player, WorldData.get(server), null)) {
            int at = switch (troop.origin) {
                case GUARD -> troop.role == Battle.Role.HEALER ? 3 : 0;
                case LEVY -> 1;
                case VOLUNTEER -> 2;
            };
            men[at]++;
        }
        return men;
    }

    /** 한 정착지에서 싸울 수 있는 사람 모두. 다친 사람과 여행 중인 사람은 뺀다. 남김으로 기억한 사람도 포함한다. 제도로 부르는 사람도 든다. */
    static List<Battle.Troop> candidates(MinecraftServer server, UUID player, WorldData data, IColony colony) {
        DynastyData dynasty = DynastyData.get(server);
        long today = Stories.day(server);
        Policy policy = data.policy(player);
        List<Battle.Troop> list = new ArrayList<>();
        for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
            if (!Trade.eligible(dynasty, colony, citizen)) {
                continue;
            }
            Person person = Citizens.person(dynasty, citizen);
            Battle.Origin origin = origin(policy, citizen, person, today);
            if (origin == null || data.wounded.getOrDefault(person.id, 0L) > today) {
                continue;
            }
            Battle.Troop troop = new Battle.Troop(Citizens.key(colony), citizen.getId(), person.id, citizen.getName(),
                    person.effective(Aptitude.MIGHT), person.effective(Aptitude.WIT));
            troop.origin = origin;
            troop.role = role(citizen);
            troop.squad = data.squadOf(player, person.id);
            list.add(troop);
        }
        return list;
    }

    /** 이웃 정착지들의 전투원을 모은다. garrison은 방어전에서 마을에 남아 싸우는 정착지라 뺀다. 남김으로 기억한 사람은 뺀다. 0명 이하면 모두, 아니면 maxTroops명까지 센 사람부터. */
    private static List<Battle.Troop> recruit(MinecraftServer server, UUID player, WorldData data, IColony garrison) {
        Set<UUID> stay = data.stays.getOrDefault(player, Set.of());
        List<Battle.Troop> all = new ArrayList<>();
        for (IColony colony : Nations.colonies(server, player)) {
            boolean home = garrison != null && colony.getID() == garrison.getID();
            for (Battle.Troop troop : candidates(server, player, data, colony)) {
                // 마을을 지키는 경비병과 치료사는 남고, 징집되거나 지원한 사람은 그 마을에서도 나온다
                if (home && troop.origin == Battle.Origin.GUARD || stay.contains(troop.person)) {
                    continue;
                }
                all.add(troop);
            }
        }
        all.sort(Comparator.comparingInt((Battle.Troop troop) -> troop.might).reversed());
        int limit = ModConfig.maxTroops();
        return limit > 0 && all.size() > limit ? new ArrayList<>(all.subList(0, limit)) : all;
    }

    /** 시민을 여행 보낸다. 싸움이 끝날 때 finishTravellingFor로 돌아온다. */
    private static void away(IColony colony, ICitizenData citizen) {
        colony.getTravellingManager().startTravellingTo(citizen, colony.getCenter(), 30 * (int) Life.DAY);
        citizen.getEntity().ifPresent(entity -> entity.remove(Entity.RemovalReason.DISCARDED));
    }

    /** 플레이어가 우리 병사에게 내리는 명령. 전체 명령이므로 분대와 병사의 명령을 지운다. */
    public static Result order(ServerPlayer player, Land land, Battle.Order order) {
        War war = land.relation(player.getUUID()).war;
        if (war == null || war.battle == null) {
            return Result.fail("not_now");
        }
        wholeOrder(war.battle, order);
        return Result.ok("order_" + order.key());
    }

    /** 전체 명령을 내린다. 분대와 병사의 따로 받은 명령을 모두 지운다. */
    private static void wholeOrder(Battle battle, Battle.Order order) {
        battle.order = order;
        battle.orders.clear();
        battle.troops.forEach(troop -> troop.order = null);
    }

    /** 분대에 명령을 내린다. 분대 명령은 전체 명령보다 먼저 듣는다. 분대 0은 나머지 사람이라 전체 명령을 따른다. 분대 사람들의 따로 받은 명령은 지운다. */
    public static Result orderSquad(ServerPlayer player, Land land, long squad, Battle.Order order) {
        War war = land.relation(player.getUUID()).war;
        if (war == null || war.battle == null) {
            return Result.fail("not_now");
        }
        if (squad == 0) {
            wholeOrder(war.battle, order);
        } else {
            war.battle.orders.put(squad, order);
            war.battle.troops.stream().filter(troop -> troop.squad == squad).forEach(troop -> troop.order = null);
        }
        return Result.ok("order_" + order.key());
    }

    /**
     * 지휘 화면의 명령. ids는 고른 병사의 엔티티 번호, squad가 0이 아니면 그 분대 전체, spot은 자리(없으면 null), foe는 찍은 적의 엔티티 번호(없으면 -1).
     * 고른 병사가 없고 분대도 없으면 전체 명령이다. 남의 병사나 이 싸움이 아닌 적, 자리가 없는 이동은 거절하고 거짓을 돌려준다.
     */
    public static boolean command(ServerPlayer player, Battle battle, Battle.Order order, int[] ids, long squad, int[] spot, int foe) {
        ServerLevel level = player.serverLevel();
        List<Trooper> bodies = new ArrayList<>();
        for (int id : ids) {
            Entity entity = level.getEntity(id);
            if (entity == null) {
                continue;
            }
            if (!(entity instanceof Trooper trooper) || trooper.battle != battle || !player.getUUID().equals(trooper.lord)) {
                return false;
            }
            if (trooper.isAlive() && trooper.troop != null) {
                bodies.add(trooper);
            }
        }
        LivingEntity target = null;
        if (foe >= 0) {
            Entity entity = level.getEntity(foe);
            if (entity instanceof LivingEntity living && (hostile(battle, player.getUUID(), living) || entity instanceof Soldier soldier && soldier.battle == battle && soldier.isAlive())) {
                target = living;
            } else if (entity != null) {
                return false;
            }
        }
        Map<Battle.Troop, Trooper> byTroop = new IdentityHashMap<>();
        level.getEntities(ModEntities.TROOPER.get(), trooper -> trooper.battle == battle && trooper.isAlive() && trooper.troop != null)
                .forEach(trooper -> byTroop.put(trooper.troop, trooper));
        List<Battle.Troop> chosen = new ArrayList<>();
        // 이동은 고른 병사와 자리가 있어야 한다
        if (order == Battle.Order.MOVE && (spot == null || squad <= 0 && ids.length == 0)) {
            return false;
        }
        if (squad <= 0 && ids.length == 0) {
            // 아무도 고르지 않았으면 전체 명령이다
            wholeOrder(battle, order);
            chosen.addAll(battle.troops);
        } else if (squad > 0) {
            battle.troops.stream().filter(troop -> troop.squad == squad).forEach(chosen::add);
            if (chosen.isEmpty()) {
                return false;
            }
            battle.orders.put(squad, order);
            chosen.forEach(troop -> {
                troop.order = null;
                if (byTroop.get(troop) != null) {
                    Sieges.excuse(byTroop.get(troop));
                }
            });
        } else {
            if (bodies.isEmpty()) {
                return false;
            }
            bodies.forEach(trooper -> {
                trooper.troop.order = order;
                Sieges.excuse(trooper);
                chosen.add(trooper.troop);
            });
        }
        if (order == Battle.Order.MOVE) {
            place(level, chosen, byTroop, spot);
        } else if (order == Battle.Order.DEFEND) {
            for (Battle.Troop troop : chosen) {
                Trooper body = byTroop.get(troop);
                if (spot != null) {
                    troop.spot = spot.clone();
                } else if (body != null) {
                    troop.spot = new int[]{body.blockPosition().getX(), body.blockPosition().getY(), body.blockPosition().getZ()};
                } else if (troop.spot == null) {
                    troop.spot = new int[]{battle.x, battle.y, battle.z};
                }
            }
        }
        // 찍은 적은 공격 명령을 받은 병사만 노린다. 다른 명령이면 지운다
        UUID focus = order == Battle.Order.ATTACK && target != null ? target.getUUID() : null;
        for (Battle.Troop troop : chosen) {
            Trooper body = byTroop.get(troop);
            if (body != null) {
                body.focus = focus;
            }
        }
        return true;
    }

    /** 여럿을 한 자리로 보낸다. 병종 순서대로 네모꼴에 세우고, 병사마다 설 자리를 적는다. 자리마다 설 수 있는 땅을 찾고, 없으면 자리의 높이를 쓴다. */
    private static void place(ServerLevel level, List<Battle.Troop> chosen, Map<Battle.Troop, Trooper> bodies, int[] spot) {
        List<Battle.Troop> line = new ArrayList<>(chosen);
        line.sort(Comparator.comparingInt(troop -> troop.role.ordinal()));
        // 앞은 병사들이 지금 있는 곳의 가운데에서 자리로 가는 방향이다
        List<Trooper> here = chosen.stream().map(bodies::get).filter(Objects::nonNull).toList();
        double fromX = here.stream().mapToDouble(Trooper::getX).average().orElse(spot[0] + 0.5);
        double fromZ = here.stream().mapToDouble(Trooper::getZ).average().orElse(spot[2] + 0.5);
        double[][] offsets = Formation.layout(line.size(), spot[0] + 0.5 - fromX, spot[2] + 0.5 - fromZ);
        for (int i = 0; i < line.size(); i++) {
            int x = (int) Math.floor(spot[0] + 0.5 + offsets[i][0]);
            int z = (int) Math.floor(spot[2] + 0.5 + offsets[i][1]);
            BlockPos ground = Villages.open(level, x, z);
            BlockPos at = ground != null ? ground : new BlockPos(x, spot[1], z);
            line.get(i).spot = new int[]{at.getX(), at.getY(), at.getZ()};
        }
    }

    /** 항복 권유가 통할 확률. */
    static double yielding(ServerPlayer player, Battle battle) {
        Person me = DynastyData.get(player.server).played(player.getUUID());
        return Battle.yield(battle.morale, (battle.reserve + battle.out) / (double) Math.max(1, battle.start), me == null ? 50 : me.effective(Aptitude.WIT));
    }

    /** 다시 권하기까지 남은 초. 지금 권할 수 있으면 0. */
    static long yieldWait(ServerPlayer player, Battle battle) {
        return Math.max(0, (battle.yieldAt - player.server.overworld().getGameTime() + 19) / 20);
    }

    /** 적에게 항복을 권한다. 통하면 남은 적이 무기를 버리고, 안 통하면 30초 뒤에 다시 권할 수 있다. */
    public static Result yield(ServerPlayer player, Land land) {
        War war = land.relation(player.getUUID()).war;
        if (war == null || war.battle == null || war.battle.phase != Battle.Phase.FIGHT || yieldWait(player, war.battle) > 0) {
            return Result.fail("not_now");
        }
        if (RANDOM.nextDouble() < yielding(player, war.battle)) {
            finish(player, land, war, war.battle, true);
            return Result.ok("yielded", land.name);
        }
        war.battle.yieldAt = player.server.overworld().getGameTime() + 600;
        return Result.fail("not_yielded", land.name);
    }

    // ---- 저장 ----

    /** 싸움을 저장한다. 병사의 몸은 저장하지 않는다. */
    public static CompoundTag write(Battle battle) {
        CompoundTag t = new CompoundTag();
        t.putString("kind", battle.kind.key());
        t.putString("dimension", battle.dimension);
        t.putInt("x", battle.x);
        t.putInt("y", battle.y);
        t.putInt("z", battle.z);
        t.putString("phase", battle.phase.name());
        t.putString("order", battle.order.key());
        t.putInt("ticks", battle.ticks);
        t.putInt("reserve", battle.reserve);
        t.putInt("out", battle.out);
        t.putInt("start", battle.start);
        t.putInt("morale", battle.morale);
        t.putBoolean("gone", battle.leader == Battle.Leader.GONE);
        t.putBoolean("heirUsed", battle.heirUsed);
        t.putBoolean("bossReady", battle.bossReady);
        t.putInt("garrison", battle.garrison);
        ListTag orders = new ListTag();
        battle.orders.forEach((squad, order) -> {
            CompoundTag o = new CompoundTag();
            o.putLong("squad", squad);
            o.putString("order", order.key());
            orders.add(o);
        });
        t.put("orders", orders);
        ListTag troops = new ListTag();
        for (Battle.Troop troop : battle.troops) {
            CompoundTag r = new CompoundTag();
            r.putString("colony", troop.colony);
            r.putInt("citizen", troop.citizen);
            if (troop.person != null) {
                r.putUUID("person", troop.person);
            }
            r.putString("name", troop.name);
            r.putInt("might", troop.might);
            r.putInt("wit", troop.wit);
            r.putString("state", troop.state.name());
            r.putString("origin", troop.origin.name());
            r.putString("role", troop.role.name());
            r.putBoolean("unpaid", troop.unpaid);
            r.putLong("squad", troop.squad);
            if (troop.order != null) {
                r.putString("order", troop.order.key());
            }
            if (troop.spot != null) {
                r.putIntArray("spot", troop.spot);
            }
            troops.add(r);
        }
        t.put("troops", troops);
        ListTag engines = new ListTag();
        for (Battle.Siege siege : battle.engines) {
            CompoundTag e = new CompoundTag();
            e.putInt("id", siege.id);
            e.putString("kind", siege.kind.key());
            e.putIntArray("spot", siege.spot);
            e.putInt("facing", siege.facing);
            e.putBoolean("foe", siege.foe);
            e.putString("state", siege.state.name());
            e.putInt("health", siege.health);
            if (siege.aim != null) {
                e.putIntArray("aim", siege.aim);
            }
            engines.add(e);
        }
        t.put("engines", engines);
        t.putInt("nextEngine", battle.nextEngine);
        t.putDouble("foeAngle", battle.foeAngle);
        return t;
    }

    public static Battle read(CompoundTag t) {
        Battle battle = new Battle(Battle.Kind.byKey(t.getString("kind")), t.getString("dimension"), t.getInt("x"), t.getInt("y"), t.getInt("z"), t.getInt("start"));
        battle.phase = Battle.Phase.valueOf(t.getString("phase"));
        battle.order = Battle.Order.byKey(t.getString("order"));
        battle.ticks = t.getInt("ticks");
        battle.reserve = t.getInt("reserve");
        battle.out = t.getInt("out");
        battle.morale = t.getInt("morale");
        battle.leader = t.getBoolean("gone") ? Battle.Leader.GONE : Battle.Leader.UP;
        battle.heirUsed = t.getBoolean("heirUsed");
        battle.bossReady = t.getBoolean("bossReady");
        battle.garrison = t.getInt("garrison");
        battle.front = ModConfig.battleFront();
        ListTag orders = t.getList("orders", Tag.TAG_COMPOUND);
        for (int i = 0; i < orders.size(); i++) {
            battle.orders.put(orders.getCompound(i).getLong("squad"), Battle.Order.byKey(orders.getCompound(i).getString("order")));
        }
        ListTag troops = t.getList("troops", Tag.TAG_COMPOUND);
        for (int i = 0; i < troops.size(); i++) {
            CompoundTag r = troops.getCompound(i);
            Battle.Troop troop = new Battle.Troop(r.getString("colony"), r.getInt("citizen"), r.hasUUID("person") ? r.getUUID("person") : null,
                    r.getString("name"), r.getInt("might"), r.getInt("wit"));
            troop.state = Battle.State.byKey(r.getString("state"));
            troop.origin = Battle.Origin.byKey(r.getString("origin"));
            troop.unpaid = r.getBoolean("unpaid");
            troop.role = Battle.Role.byKey(r.getString("role"));
            troop.squad = r.getLong("squad");
            if (r.contains("order")) {
                troop.order = Battle.Order.byKey(r.getString("order"));
            }
            if (r.contains("spot", Tag.TAG_INT_ARRAY) && r.getIntArray("spot").length == 3) {
                troop.spot = r.getIntArray("spot");
            }
            battle.troops.add(troop);
        }
        // 공성 무기는 몸이 없으니 값을 다시 검사한다. 잘못된 줄은 버린다
        ListTag engines = t.getList("engines", Tag.TAG_COMPOUND);
        for (int i = 0; i < engines.size(); i++) {
            CompoundTag e = engines.getCompound(i);
            Engine kind = Engine.byKey(e.getString("kind"));
            if (kind == null || !e.contains("spot", Tag.TAG_INT_ARRAY) || e.getIntArray("spot").length != 3) {
                continue;
            }
            int facing = e.getInt("facing");
            if (facing < 0 || facing > 7) {
                continue;
            }
            Battle.Siege siege = new Battle.Siege(e.getInt("id"), kind, e.getIntArray("spot"), facing, e.getBoolean("foe"));
            siege.state = Battle.Siege.State.byKey(e.getString("state"));
            siege.health = Math.max(0, Math.min(kind.durability, e.getInt("health")));
            if (e.contains("aim", Tag.TAG_INT_ARRAY) && e.getIntArray("aim").length == 3) {
                siege.aim = e.getIntArray("aim");
            }
            battle.engines.add(siege);
        }
        battle.nextEngine = Math.max(1, t.getInt("nextEngine"));
        battle.foeAngle = t.getDouble("foeAngle");
        // 몸은 저장하지 않으므로 나와 있던 병사와 적은 다시 나온다
        battle.resume();
        return battle;
    }

    // ---- 시간 ----

    /** 서버 틱마다 부른다. 싸움은 STEP틱마다 한 걸음 나아간다. */
    static void tick(MinecraftServer server) {
        WorldData data = WorldData.get(server);
        HURTING.removeIf(citizen -> weaken(citizen));
        for (Land land : List.copyOf(data.lands.values())) {
            for (Map.Entry<UUID, Relation> entry : List.copyOf(land.relations.entrySet())) {
                War war = entry.getValue().war;
                if (war == null || war.battle == null) {
                    continue;
                }
                Battle battle = war.battle;
                ServerPlayer player = Realm.online(server, entry.getKey());
                if (land.ruined || land.owner != null) {
                    clearField(server, battle);
                    release(server, battle);
                    Sieges.end(player, battle, player != null);
                    war.battle = null;
                    war.ticks = Life.DAY;
                    data.setDirty();
                    continue;
                }
                if (player == null) {
                    // 접속을 끊으면 싸움은 멈추고, 병사는 몸을 거두고 적은 다시 아직 나오지 않은 수가 된다
                    withdraw(server, battle);
                    ServerBossEvent bar = BARS.remove(entry.getKey());
                    if (bar != null) {
                        bar.removeAllPlayers();
                    }
                    continue;
                }
                step(player, land, war);
            }
        }
        fightRivals(server, data);
    }

    /** 싸움을 한 걸음 옮긴다. 시험도 이 함수를 부른다. */
    public static void step(ServerPlayer player, Land land, War war) {
        Battle battle = war.battle;
        if (advance(player, land, battle)) {
            finish(player, land, war, battle, false);
        } else if (battle.won()) {
            finish(player, land, war, battle, true);
        } else {
            bar(player, land.name, battle);
        }
    }

    /** 싸움을 한 걸음 옮긴다. land가 null이면 플레이어끼리의 싸움이라 이웃과 관련된 일(적 내보내기)은 하지 않는다. 옮긴 뒤 졌으면 true다. */
    private static boolean advance(ServerPlayer player, Land land, Battle battle) {
        MinecraftServer server = player.server;
        long now = server.getTickCount();
        boolean near = player.level().dimension().location().toString().equals(battle.dimension)
                && Math.hypot(player.getX() - battle.x, player.getZ() - battle.z) <= REACH;
        if (near) {
            battle.away = -1;
        } else if (battle.away < 0) {
            battle.away = now;
        } else if (now - battle.away >= AWAY) {
            battle.order = Battle.Order.RETREAT;
        }
        if (battle.phase == Battle.Phase.MUSTER) {
            battle.ticks -= STEP;
            if (battle.ticks <= 0) {
                battle.phase = Battle.Phase.FIGHT;
                battle.bossReady = battle.hasLeader();
            }
        }
        if (!near) {
            withdraw(server, battle);
        } else {
            count(player, land, battle);
            deploy(player, battle);
            Sieges.step(player, battle);
            if (battle.phase == Battle.Phase.FIGHT && land != null) {
                summon(player, land, battle);
            }
        }
        // 플레이어끼리의 싸움에서는 일으켜 줄 병사 없이 쓰러지면 바로 진다
        return battle.lost(player.isAlive() && (land != null || !Downing.out(player)));
    }

    /** 몸이 정말 있는지 센다. 청크가 사라져 없어진 병사와 적은 다시 나오게 하고, 적은 플레이어에게 다가가게 한다. */
    private static void count(ServerPlayer player, Land land, Battle battle) {
        ServerLevel level = player.serverLevel();
        Set<Battle.Troop> bodies = new HashSet<>();
        level.getEntities(ModEntities.TROOPER.get(), trooper -> trooper.battle == battle && trooper.isAlive()).forEach(trooper -> bodies.add(trooper.troop));
        for (Battle.Troop troop : battle.troops) {
            if (troop.state == Battle.State.OUT && !bodies.contains(troop)) {
                troop.state = Battle.State.READY;
            }
        }
        if (battle.kind == Battle.Kind.RIVAL) {
            // 플레이어끼리의 싸움의 적은 상대 병사와 상대 플레이어다. 적의 수는 걸음마다 상대에게서 옮긴다
            remember(battle, rivalFoes(level, player, battle));
            return;
        }
        List<? extends Soldier> foes = level.getEntities(ModEntities.SOLDIER.get(), soldier -> soldier.battle == battle && soldier.isAlive());
        // 포박된 적이 전장을 48칸 넘게 벗어나면 그 자리에서 포로가 된다
        for (Soldier foe : foes) {
            if (foe.bound && foe.distanceToSqr(battle.x + 0.5, battle.y, battle.z + 0.5) > 48 * 48) {
                Captives.seize(player.server, land, player.getUUID(), foe);
                foe.discard();
            }
        }
        int standing = (int) foes.stream().filter(foe -> !battle.isFallen(foe)).count();
        if (standing < battle.out) {
            battle.reserve += battle.out - standing;
            battle.out = standing;
        }
        if (battle.phase == Battle.Phase.FIGHT && battle.hasLeader() && battle.leader == Battle.Leader.UP && battle.reserve > 0 && foes.stream().noneMatch(foe -> foe.boss)) {
            battle.bossReady = true;
        }
        remember(battle, foes);
        boolean march = battle.kind == Battle.Kind.FIELD || battle.kind == Battle.Kind.DEFEND;
        for (Soldier foe : foes) {
            if (foe.down > 0 || foe.held > 0 || foe.bound || foe.helpTo != null || foe.pushing != null || foe.getTarget() != null || !foe.getNavigation().isDone()) {
                continue;
            }
            if (foe.guarding != null && foe.guarding.isAlive()) {
                if (foe.distanceToSqr(foe.guarding) > 36) {
                    foe.getNavigation().moveTo(foe.guarding, 1.0);
                }
            } else if (march) {
                foe.getNavigation().moveTo(player, 0.9);
            }
        }
    }

    /** 준비된 우리 병사를 플레이어 곁에 세운다. */
    private static void deploy(ServerPlayer player, Battle battle) {
        int sent = 0;
        for (Battle.Troop troop : battle.troops) {
            if (troop.state != Battle.State.READY) {
                continue;
            }
            if (sent >= SENT) {
                break;
            }
            IColony colony = Citizens.byKey(troop.colony);
            ICitizenData citizen = colony == null ? null : colony.getCitizenManager().getCivilian(troop.citizen);
            if (citizen == null) {
                troop.state = Battle.State.DEAD;
                continue;
            }
            // 사람이 많을수록 넓게 선다
            BlockPos pos = beside(player.serverLevel(), player.blockPosition(), 6 + (int) Math.sqrt(battle.troops.size()));
            if (pos != null && spawnTrooper(player, battle, troop, citizen, pos) != null) {
                troop.state = Battle.State.OUT;
                sent++;
            }
        }
    }

    private static Trooper spawnTrooper(ServerPlayer player, Battle battle, Battle.Troop troop, ICitizenData citizen, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        Trooper trooper = ModEntities.TROOPER.get().create(level);
        if (trooper == null) {
            return null;
        }
        trooper.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, RANDOM.nextFloat() * 360, 0);
        trooper.lord = player.getUUID();
        trooper.home = pos;
        trooper.battle = battle;
        trooper.troop = troop;
        trooper.guise = troop.person;
        trooper.prepare(troop.role);
        trooper.care = troop.role == Battle.Role.HEALER ? hospitalLevel(Citizens.byKey(troop.colony)) : 0;
        trooper.setCustomName(Component.literal(troop.name));
        // 징집병은 피해만 0.7배이고, 지원병은 행복에 따라 체력과 피해가 달라진다. 돈을 못 받은 지원병은 0.85배다
        double happy = happiness(citizen);
        double health = Service.healthScale(troop.origin, happy, !troop.unpaid);
        trooper.getAttribute(Attributes.MAX_HEALTH).setBaseValue((20 + troop.might / 5) * health);
        trooper.setHealth((float) ((20 + troop.might / 5) * health));
        trooper.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(48);
        trooper.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue((3 + troop.might / 25.0) * Service.damageScale(troop.origin, happy, !troop.unpaid));
        equip(trooper, citizen, troop.role, troop.origin);
        level.addFreshEntity(trooper);
        return trooper;
    }

    /** 시민의 무기와 갑옷을 복사해 든다. 없으면 병종에 맞는 무기다(궁수는 활, 근접은 돌 검, 치료사는 맨손). 징집병은 나무 도끼나 돌 괭이, 있는 갑옷만 입는다. 떨어뜨리지 않는다. */
    private static void equip(Trooper trooper, ICitizenData citizen, Battle.Role role, Battle.Origin origin) {
        var inventory = citizen.getInventory();
        ItemStack weapon = ItemStack.EMPTY;
        for (int i = 0; i < inventory.getSlots() && weapon.isEmpty(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            boolean fits = role == Battle.Role.ARCHER ? stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem
                    : stack.getItem() instanceof SwordItem || stack.getItem() instanceof AxeItem;
            if (role != Battle.Role.HEALER && fits) {
                weapon = stack.copy();
            }
        }
        ItemStack fallback = switch (role) {
            case ARCHER -> new ItemStack(Items.BOW);
            case HEALER -> ItemStack.EMPTY;
            case MELEE -> origin == Battle.Origin.LEVY ? new ItemStack(citizen.getId() % 2 == 0 ? Items.WOODEN_AXE : Items.STONE_HOE) : new ItemStack(Items.STONE_SWORD);
        };
        trooper.setItemSlot(EquipmentSlot.MAINHAND, weapon.isEmpty() ? fallback : weapon);
        trooper.setDropChance(EquipmentSlot.MAINHAND, 0);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        Item[] leather = {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS};
        for (int i = 0; i < slots.length; i++) {
            ItemStack armor = inventory.getArmorInSlot(slots[i]);
            if (armor.isEmpty() && origin == Battle.Origin.LEVY) {
                continue;
            }
            trooper.setItemSlot(slots[i], armor.isEmpty() ? new ItemStack(leather[i]) : armor.copy());
            trooper.setDropChance(slots[i], 0);
        }
    }

    /** 적을 내보낸다. 전장에 나와 있는 수가 front명까지(0이면 제한 없음), 한 걸음에 SENT명까지. 우두머리가 필요하면 먼저 세운다. 우두머리 곁에는 호위 둘이 선다. */
    private static void summon(ServerPlayer player, Land land, Battle battle) {
        ServerLevel level = player.serverLevel();
        BlockPos center = new BlockPos(battle.x, battle.y, battle.z);
        int sent = 0;
        while (sent < SENT && room(battle)) {
            BlockPos pos = foePos(level, land, battle);
            if (pos == null) {
                break;
            }
            boolean boss = battle.bossReady && battle.hasLeader();
            Soldier first = summonAt(player, land, battle, pos, center, 64, boss);
            if (first == null) {
                break;
            }
            sent++;
            if (boss) {
                battle.bossReady = false;
                for (int guard = 0; guard < 2 && room(battle); guard++) {
                    BlockPos near = around(level, pos, 4);
                    Soldier escort = near == null ? null : summonAt(player, land, battle, near, center, 64, false);
                    if (escort != null) {
                        escort.guarding = first;
                        sent++;
                    }
                }
            }
        }
    }

    /** 적을 더 내보낼 자리가 있는지. */
    private static boolean room(Battle battle) {
        return battle.reserve > 0 && (battle.front <= 0 || battle.out < battle.front);
    }

    /** 이번 걸음의 적 목록을 싸움마다 남긴다. 우리 병사는 이 목록에서 가장 가까운 적을 고른다. */
    private static void remember(Battle battle, List<? extends LivingEntity> foes) {
        FOES.put(battle, new ArrayList<>(foes));
        LOAD.clear();
    }

    /** 이 싸움에서 entity가 적인지. 이웃과의 싸움은 같은 싸움의 Soldier다. 플레이어끼리의 싸움은 상대 싸움의 Trooper와 상대 플레이어(크리에이티브, 관전, 쓰러짐이 아닌 사람)다. 쓰러지거나 포박된 병사는 아니다. */
    static boolean hostile(Battle battle, UUID lord, Entity entity) {
        if (battle == null || entity == null || !entity.isAlive()) {
            return false;
        }
        if (entity instanceof Townsman body && (body.down > 0 || body.bound)) {
            return false;
        }
        if (entity instanceof Soldier soldier) {
            return soldier.battle == battle;
        }
        if (battle.rival == null) {
            return false;
        }
        if (entity instanceof Trooper trooper) {
            return trooper.battle == battle.rival && (lord == null || !lord.equals(trooper.lord));
        }
        return entity instanceof ServerPlayer player && player.getUUID().equals(battle.lord) && !player.isCreative() && !player.isSpectator() && !Downing.out(player);
    }

    /** 쓰러졌거나 붙잡혀 칠 수 없는 적인지. */
    private static boolean downed(LivingEntity foe) {
        return foe instanceof Townsman body ? body.down > 0 || body.bound : Downing.out(foe);
    }

    /** 플레이어끼리의 싸움에서 우리 병사가 칠 수 있는 적: 상대 싸움의 병사와 상대 플레이어. */
    private static List<LivingEntity> rivalFoes(ServerLevel level, ServerPlayer player, Battle battle) {
        List<LivingEntity> foes = new ArrayList<>();
        level.getEntities(ModEntities.TROOPER.get(), trooper -> hostile(battle, player.getUUID(), trooper)).forEach(foes::add);
        ServerPlayer rival = battle.lord == null ? null : Realm.online(level.getServer(), battle.lord);
        if (rival != null && hostile(battle, player.getUUID(), rival)) {
            foes.add(rival);
        }
        return foes;
    }

    /** 우리 병사가 칠 가장 가까운 적. around 둘레 radius칸 안에서만 고른다. 한 적에게 PER_FOE명을 넘기지 않게 먼저 고르고, 다 찼으면 가장 가까운 적을 고른다. 없으면 null. */
    static LivingEntity nearestFoe(Battle battle, BlockPos around, double radius, Trooper self) {
        Vec3 center = Vec3.atCenterOf(around);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity foe : FOES.getOrDefault(battle, List.of())) {
            if (!foe.isAlive() || downed(foe) || foe.position().distanceTo(center) > radius) {
                continue;
            }
            // 이미 치고 있던 적은 자리가 찼어도 그대로 친다
            double score = (foe != self.getTarget() && LOAD.getOrDefault(foe, 0) >= PER_FOE ? 1e9 : 0) + foe.distanceToSqr(self);
            if (score < bestScore) {
                bestScore = score;
                best = foe;
            }
        }
        if (best != null) {
            LOAD.merge(best, 1, Integer::sum);
        }
        return best;
    }

    /** 전장에 남은 우리 의무병이 있는지. 쓰러진 병사가 끝내 못 일어나면 생존 확률이 오른다. */
    static boolean medicAlive(Battle battle, Level level) {
        return level instanceof ServerLevel server && !server.getEntities(ModEntities.TROOPER.get(), trooper -> trooper.battle == battle && trooper.isAlive() && trooper.down == 0 && trooper.role() == Battle.Role.HEALER).isEmpty();
    }

    private static Soldier summonAt(ServerPlayer player, Land land, Battle battle, BlockPos pos, BlockPos goal, int radius, boolean boss) {
        Soldier soldier = Wars.spawn(player, land, pos, goal, radius);
        if (soldier == null) {
            return null;
        }
        soldier.battle = battle;
        soldier.stay = STAY;
        soldier.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(40);
        battle.reserve--;
        battle.out++;
        if (boss) {
            // 후계자는 이름 없는 지휘관이다
            makeBoss(player.server, land, soldier, !battle.heirUsed);
        } else if (RANDOM.nextInt(4) == 0) {
            // 넷 가운데 하나는 궁수다
            soldier.takeBow();
        }
        return soldier;
    }

    /** 우두머리를 세운다. 통치자가 어른이면 그 이름과 왕관으로, 아니면 이름 없는 지휘관으로 세운다. */
    private static void makeBoss(MinecraftServer server, Land land, Soldier soldier, boolean royal) {
        soldier.boss = true;
        Person ruler = royal ? Lands.ruler(server, land) : null;
        if (ruler != null && ruler.adult) {
            soldier.ruler = ruler.id;
            soldier.setCustomName(Component.literal(ruler.name));
            soldier.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.CROWN.get()));
        } else {
            soldier.setCustomName(Component.translatable("battle.colonydynasty.commander"));
        }
        soldier.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
        soldier.setHealth(40);
        soldier.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(6);
        soldier.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        soldier.setDropChance(EquipmentSlot.MAINHAND, 0);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        Item[] iron = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == EquipmentSlot.HEAD && soldier.ruler != null) {
                soldier.setDropChance(EquipmentSlot.HEAD, 0);
                continue;
            }
            soldier.setItemSlot(slots[i], new ItemStack(iron[i]));
            soldier.setDropChance(slots[i], 0);
        }
    }

    /** 적이 나올 자리. 들판은 이웃 쪽 32~48칸, 공성과 약탈은 마을 안, 방어는 정착지 둘레 24~72칸이다. */
    private static BlockPos foePos(ServerLevel level, Land land, Battle battle) {
        for (int i = 0; i < 8; i++) {
            BlockPos pos = switch (battle.kind) {
                case FIELD -> {
                    double dx = land.x - battle.x;
                    double dz = land.z - battle.z;
                    double length = Math.max(1, Math.hypot(dx, dz));
                    double distance = 32 + RANDOM.nextInt(17);
                    yield ground(level, battle.x + dx / length * distance + RANDOM.nextInt(9) - 4, battle.z + dz / length * distance + RANDOM.nextInt(9) - 4);
                }
                case SIEGE, PLUNDER -> Villages.spot(level, land, 24, RANDOM);
                // 플레이어끼리의 싸움은 적을 이 함수로 내보내지 않는다
                case RIVAL -> null;
                case DEFEND -> {
                    double angle = Math.atan2(land.z - battle.z, land.x - battle.x);
                    double distance = 24 + RANDOM.nextInt(49);
                    yield ground(level, battle.x + Math.cos(angle) * distance, battle.z + Math.sin(angle) * distance);
                }
            };
            if (pos != null) {
                return pos;
            }
        }
        return null;
    }

    private static BlockPos ground(ServerLevel level, double x, double z) {
        return Villages.open(level, (int) Math.floor(x), (int) Math.floor(z));
    }

    /** 플레이어와 같은 층의 설 자리. 지붕 아래나 굴 속에서도 곁에 선다. 없으면 둘레의 열린 땅이다. */
    static BlockPos beside(ServerLevel level, BlockPos center, int radius) {
        for (int i = 0; i < 24; i++) {
            BlockPos at = center.offset(RANDOM.nextInt(2 * radius + 1) - radius, 0, RANDOM.nextInt(2 * radius + 1) - radius);
            for (int y : new int[]{0, 1, -1, 2, -2, 3, -3}) {
                BlockPos pos = at.above(y);
                if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) && level.getFluidState(pos).isEmpty()
                        && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
                    return pos;
                }
            }
        }
        return around(level, center, radius);
    }

    /** 둘레의 열린 땅. 찾지 못하면 null. */
    private static BlockPos around(ServerLevel level, BlockPos center, int radius) {
        for (int i = 0; i < 12; i++) {
            BlockPos pos = Villages.open(level, center.getX() + RANDOM.nextInt(2 * radius + 1) - radius, center.getZ() + RANDOM.nextInt(2 * radius + 1) - radius);
            if (pos != null) {
                return pos;
            }
        }
        return null;
    }

    // ---- 쓰러짐 ----

    /** 적 병사가 죽었다. 우두머리면 통치자가 죽고, 후계자가 있으면 남은 적 하나가 우두머리가 된다. */
    static void foeFell(MinecraftServer server, Land land, Soldier soldier) {
        Battle battle = soldier.battle;
        if (battle.phase != Battle.Phase.FIGHT && battle.phase != Battle.Phase.MUSTER) {
            return;
        }
        // 쓰러진 채 죽은 적은 이미 셈했으므로 우두머리 판정만 한다
        boolean heir = battle.isFallen(soldier) ? soldier.boss && battle.leaderFell(RANDOM) : battle.foeDown(soldier, soldier.boss, RANDOM);
        battle.forget(soldier);
        if (!soldier.boss) {
            return;
        }
        if (soldier.ruler != null) {
            Person ruler = DynastyData.get(server).state.person(soldier.ruler);
            Lands.vacate(server, land, 0, true);
            land.people = Math.max(1, land.people - 1);
            Stories.tell(server, "battle_leader", land.name, ruler == null ? "" : ruler.name);
        }
        if (heir) {
            Soldier next = findFoe(server, battle);
            if (next != null) {
                makeBoss(server, land, next, false);
                battle.bossReady = false;
            }
        }
        WorldData.get(server).setDirty();
    }

    private static Soldier findFoe(MinecraftServer server, Battle battle) {
        for (ServerLevel level : server.getAllLevels()) {
            for (Soldier foe : level.getEntities(ModEntities.SOLDIER.get(), s -> s.battle == battle && s.isAlive() && !s.boss)) {
                return foe;
            }
        }
        return null;
    }

    /** 우리 병사가 치명상을 입었다. 몸은 사라지고, 살아남으면 부상, 아니면 시민이 죽는다. */
    static void fall(Trooper trooper) {
        Battle.Troop troop = trooper.troop;
        trooper.discard();
        IColony colony = Citizens.byKey(troop.colony);
        ICitizenData citizen = colony == null ? null : colony.getCitizenManager().getCivilian(troop.citizen);
        boolean hospital = colony != null && hospital(colony);
        boolean medic = trooper.battle != null && medicAlive(trooper.battle, trooper.level());
        if (RANDOM.nextDouble() < Battle.survival(troop.might, troop.wit, hospital, medic)) {
            troop.state = Battle.State.HURT;
            return;
        }
        troop.state = Battle.State.DEAD;
        if (citizen != null) {
            // 시민 번호는 다시 쓰이므로 여행 기록부터 지운다
            colony.getTravellingManager().finishTravellingFor(citizen);
            // 여행 중에 죽은 시민과 같은 길을 간다
            DynastyService.onDeath(citizen);
            Citizens.remove(citizen, DynastyService.level(colony), colony.getCenter());
        }
    }

    /** 징집병은 싸움이 끝나고 사흘 동안 행복이 떨어진다. 총동원제면 그 정착지의 나머지 어른도 조금 떨어진다. 제도는 싸움 중에 바꿀 수 없어 지금 제도가 곧 싸움 때의 제도다. */
    private static void draft(MinecraftServer server, UUID player, Battle battle) {
        WorldData data = WorldData.get(server);
        long until = Stories.day(server) + Policy.WAIT;
        boolean whole = data.policy(player).conscription() == Conscription.UNIVERSAL;
        for (Battle.Troop troop : battle.troops) {
            if (troop.origin == Battle.Origin.LEVY && troop.person != null) {
                data.drafted.put(troop.person, new Policy.Draft(until, whole));
                if (whole) {
                    data.drafting.put(troop.colony, until);
                }
            }
        }
        data.setDirty();
    }

    /** 가장 높은 병원의 등급. 없으면 0이다. */
    private static int hospitalLevel(IColony colony) {
        return colony == null ? 0 : colony.getServerBuildingManager().getBuildings().values().stream()
                .filter(building -> building.getSchematicName().equals("hospital")).mapToInt(building -> building.getBuildingLevel()).max().orElse(0);
    }

    private static boolean hospital(IColony colony) {
        return colony.getServerBuildingManager().getBuildings().values().stream()
                .anyMatch(building -> building.getSchematicName().equals("hospital") && building.getBuildingLevel() > 0);
    }

    // ---- 끝 ----

    /** 싸움이 끝난다. 점수를 주고 병사를 집으로 돌린다. */
    private static void finish(ServerPlayer player, Land land, War war, Battle battle, boolean won) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        boolean retreat = battle.order == Battle.Order.RETREAT;
        battle.phase = won ? Battle.Phase.WON : Battle.Phase.LOST;
        // 이겼으면 포박된 적은 모두 포로가 된다.
        if (won) {
            for (Soldier foe : boundFoes(server, battle)) {
                Captives.seize(server, land, player.getUUID(), foe);
            }
        }
        int[] counts = settle(server, player, battle, won);
        draft(server, player.getUUID(), battle);
        int dead = counts[0];
        int hurt = counts[1];
        war.score = Math.max(-War.END, Math.min(War.END, war.score + Battle.score(battle.kind, won, retreat)));
        String name = PlayerService.nameOf(player);
        if (won && battle.kind == Battle.Kind.PLUNDER) {
            loot(player, land);
            Stories.tell(server, "battle_won_plunder", land.name, name);
        } else if (won && battle.kind == Battle.Kind.FIELD) {
            Stories.tell(server, "battle_won_field", land.name, name);
        } else if (won && battle.kind == Battle.Kind.DEFEND) {
            Stories.tell(server, "battle_won_defend", land.name, name);
        } else if (!won && battle.kind == Battle.Kind.FIELD) {
            Stories.tell(server, "battle_lost_field", land.name, name);
        }
        Wars.everyone(player, Component.translatable("message.colonydynasty.battle_report", dead, hurt, battle.start).withStyle(won ? ChatFormatting.GOLD : ChatFormatting.RED));
        war.battle = null;
        war.ticks = Life.DAY;
        ServerBossEvent bar = BARS.remove(player.getUUID());
        if (bar != null) {
            bar.removeAllPlayers();
        }
        data.setDirty();
        Wars.settle(player, land, war);
    }

    /** 싸움이 끝날 때 병사를 정산한다. 끝날 때 쓰러져 있던 병사는 이겼으면 부상으로 거두고, 졌으면 살아남는지 정한다. 전장을 치우고 시민을 집으로 돌려보낸다. 죽은 수와 다친 수를 돌려준다. 이웃과의 싸움과 플레이어끼리의 싸움이 함께 쓴다. */
    private static int[] settle(MinecraftServer server, ServerPlayer player, Battle battle, boolean won) {
        WorldData data = WorldData.get(server);
        for (ServerLevel level : server.getAllLevels()) {
            for (Trooper trooper : level.getEntities(ModEntities.TROOPER.get(), trooper -> trooper.battle == battle && trooper.down > 0)) {
                if (won) {
                    trooper.troop.state = Battle.State.HURT;
                } else {
                    fall(trooper);
                }
            }
        }
        clearField(server, battle);
        Sieges.end(player, battle, true);
        int dead = 0;
        data.wounded.values().removeIf(day -> day <= Stories.day(server));
        int hurt = 0;
        for (Battle.Troop troop : battle.troops) {
            if (troop.state == Battle.State.DEAD) {
                dead++;
            } else if (troop.state == Battle.State.HURT) {
                hurt++;
                HURTING.add(troop);
                data.wounded.put(troop.person, Stories.day(server) + WOUND_DAYS);
            }
        }
        release(server, battle);
        return new int[]{dead, hurt};
    }

    /** 이긴 싸움이 끝났음을 알린다. 지는 쪽의 끝도 여기로 온다. Downing이 플레이어가 붙잡힐 때 부른다. */
    static void defeat(ServerPlayer player, Land land, War war) {
        if (war.battle != null) {
            finish(player, land, war, war.battle, false);
        }
    }

    /** 포박된 적 병사들이 전장에 남아 있다. */
    private static List<Soldier> boundFoes(MinecraftServer server, Battle battle) {
        List<Soldier> bound = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            level.getEntities(ModEntities.SOLDIER.get(), soldier -> soldier.battle == battle && soldier.bound).forEach(bound::add);
        }
        return bound;
    }

    /** 플레이어가 전장을 떠나 있을 때: 병사는 몸을 거두고, 적은 아직 나오지 않은 수가 된다. */
    private static void withdraw(MinecraftServer server, Battle battle) {
        if (battle.out == 0 && battle.troops.stream().noneMatch(troop -> troop.state == Battle.State.OUT)) {
            return;
        }
        clearField(server, battle);
        battle.resume();
    }

    /** 전장의 병사와 적을 모두 없앤다. */
    private static void clearField(MinecraftServer server, Battle battle) {
        FOES.remove(battle);
        Sieges.discardAll(server, battle);
        for (ServerLevel level : server.getAllLevels()) {
            level.getEntities(ModEntities.TROOPER.get(), trooper -> trooper.battle == battle).forEach(Entity::discard);
            level.getEntities(ModEntities.SOLDIER.get(), soldier -> soldier.battle == battle).forEach(Entity::discard);
        }
    }

    /** 싸움이 끝나 집으로 돌아오는 병사를 풀어 준다. 죽은 병사는 이미 없다. */
    private static void release(MinecraftServer server, Battle battle) {
        for (Battle.Troop troop : battle.troops) {
            IColony colony = Citizens.byKey(troop.colony);
            ICitizenData citizen = colony == null || troop.state == Battle.State.DEAD ? null : colony.getCitizenManager().getCivilian(troop.citizen);
            if (citizen != null && colony.getTravellingManager().isTravelling(citizen.getId())) {
                colony.getTravellingManager().finishTravellingFor(citizen);
            }
        }
    }

    /** 약탈에 이기면 금과 그 마을의 특산품 한 묶음을 얻고, 마을의 돈은 줄어든다. */
    private static void loot(ServerPlayer player, Land land) {
        MinecraftServer server = player.server;
        Wars.gold(player, Math.min(48, 4 + (int) (land.wealth / 30)));
        List<Goods.Specialty> made = Goods.made(server, land);
        if (!made.isEmpty()) {
            Goods.Specialty good = made.get(RANDOM.nextInt(made.size()));
            ItemStack stack = good.worth(good.value() * 3);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
        }
        land.wealth *= 0.6;
    }

    private static void bar(ServerPlayer player, String name, Battle battle) {
        ServerBossEvent bar = BARS.computeIfAbsent(player.getUUID(), id -> new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS));
        int ours = (int) battle.troops.stream().filter(troop -> troop.state == Battle.State.READY || troop.state == Battle.State.OUT).count() + battle.garrison;
        int foes = battle.reserve + battle.out;
        bar.setName(Component.translatable("battle.colonydynasty.bar", name, ours, foes));
        bar.setProgress(battle.start == 0 ? 0 : Math.min(1, (float) foes / battle.start));
        bar.addPlayer(player);
    }

    // ---- 플레이어끼리의 싸움 ----

    /** 전장에 나와 있는 병사 수. READY나 OUT인 병사를 센다. */
    private static int countState(Battle battle, Battle.State state) {
        return (int) battle.troops.stream().filter(troop -> troop.state == state).count();
    }

    /** 플레이어끼리의 싸움을 연다. 두 쪽의 병사를 모아 서로 짝 짓는다. 자리는 부른 사람이 선 곳이다. 응한 사람이 64칸보다 멀거나 다른 차원이면 있던 곳을 적고 옮긴다. */
    public static void beginRival(MinecraftServer server, Rivalry rivalry, ServerPlayer acceptor) {
        Rivalry.Call call = rivalry.call;
        rivalry.call = null;
        WorldData data = WorldData.get(server);
        List<Battle.Troop> attackerTroops = recruit(server, rivalry.attacker, data, null);
        List<Battle.Troop> defenderTroops = recruit(server, rivalry.defender, data, null);
        Battle attacker = new Battle(Battle.Kind.RIVAL, call.dimension(), call.x(), call.y(), call.z(), defenderTroops.size());
        Battle defender = new Battle(Battle.Kind.RIVAL, call.dimension(), call.x(), call.y(), call.z(), attackerTroops.size());
        attacker.troops.addAll(attackerTroops);
        defender.troops.addAll(defenderTroops);
        attacker.front = ModConfig.battleFront();
        defender.front = ModConfig.battleFront();
        attacker.rival = defender;
        defender.rival = attacker;
        attacker.lord = rivalry.defender;
        defender.lord = rivalry.attacker;
        defender.asked = true;
        rivalry.attackerBattle = attacker;
        rivalry.defenderBattle = defender;
        for (Battle battle : List.of(attacker, defender)) {
            for (Battle.Troop troop : battle.troops) {
                IColony colony = Citizens.byKey(troop.colony);
                ICitizenData citizen = colony == null ? null : colony.getCitizenManager().getCivilian(troop.citizen);
                if (citizen != null) {
                    away(colony, citizen);
                }
            }
        }
        for (UUID side : List.of(rivalry.attacker, rivalry.defender)) {
            ServerPlayer player = side.equals(acceptor.getUUID()) ? acceptor : Realm.online(server, side);
            if (player != null) {
                pay(player, rivalry.battleOf(side));
            }
        }
        data.lastBattle.put(rivalry.attacker, attackerTroops.stream().filter(troop -> troop.person != null).map(troop -> troop.person).toList());
        data.lastBattle.put(rivalry.defender, defenderTroops.stream().filter(troop -> troop.person != null).map(troop -> troop.person).toList());
        rivalry.home = null;
        String here = acceptor.level().dimension().location().toString();
        if (!here.equals(call.dimension()) || Math.hypot(acceptor.getX() - call.x(), acceptor.getZ() - call.z()) > 64) {
            Rivalry.Home home = new Rivalry.Home(acceptor.getUUID(), here, acceptor.getBlockX(), acceptor.getBlockY(), acceptor.getBlockZ());
            if (stepAside(server, acceptor, call)) {
                rivalry.home = home;
            }
        }
        data.setDirty();
        Stories.tell(server, "rival_fight", Realm.nameOfPlayer(server, rivalry.attacker), Realm.nameOfPlayer(server, rivalry.defender));
        for (UUID side : List.of(rivalry.attacker, rivalry.defender)) {
            ServerPlayer player = Realm.online(server, side);
            if (player != null) {
                player.sendSystemMessage(Component.translatable("message.colonydynasty.rival_fight", Realm.nameOfPlayer(server, rivalry.other(side))).withStyle(ChatFormatting.GOLD));
            }
        }
    }

    /** 응한 사람을 싸움터에서 40칸 떨어진 열린 땅으로 옮긴다. 자기 정착지 쪽을 향한다. 옮겼으면 참이다. */
    private static boolean stepAside(MinecraftServer server, ServerPlayer player, Rivalry.Call call) {
        ServerLevel level = Downing.level(server, call.dimension());
        if (level == null) {
            return false;
        }
        IColony colony = Nations.colonies(server, player.getUUID()).stream().findFirst().orElse(null);
        double dx = colony == null ? player.getX() - call.x() : colony.getCenter().getX() - call.x();
        double dz = colony == null ? player.getZ() - call.z() : colony.getCenter().getZ() - call.z();
        double angle = dx == 0 && dz == 0 ? 0 : Math.atan2(dz, dx);
        for (int turn = 0; turn < 12; turn++) {
            double at = angle + (turn % 2 == 0 ? 1 : -1) * (turn / 2) * 0.26;
            BlockPos ground = ground(level, call.x() + 0.5 + Math.cos(at) * 40, call.z() + 0.5 + Math.sin(at) * 40);
            if (ground != null) {
                player.teleportTo(level, ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, player.getYRot(), player.getXRot());
                return true;
            }
        }
        return false;
    }

    /** 플레이어끼리의 싸움을 그냥 치운다. 화평이나 항복으로 전쟁이 끝나거나 싸움의 짝이 없을 때 부른다. 병사는 집으로 돌아간다. */
    static void dropRival(MinecraftServer server, Rivalry rivalry) {
        for (Battle battle : new Battle[]{rivalry.attackerBattle, rivalry.defenderBattle}) {
            if (battle != null) {
                clearField(server, battle);
                release(server, battle);
            }
        }
        for (UUID side : List.of(rivalry.attacker, rivalry.defender)) {
            ServerBossEvent bar = BARS.remove(side);
            if (bar != null) {
                bar.removeAllPlayers();
            }
        }
        rivalry.attackerBattle = null;
        rivalry.defenderBattle = null;
        rivalry.absentAt = Rivalry.PRESENT;
        WorldData.get(server).setDirty();
    }

    /** 한쪽의 병사를 정산하고 보고를 보낸다. 싸움이 없으면 아무것도 하지 않는다. */
    private static void settleSide(MinecraftServer server, Rivalry rivalry, Battle battle, UUID owner, UUID winner) {
        if (battle == null) {
            return;
        }
        ServerPlayer player = Realm.online(server, owner);
        boolean won = winner != null && winner.equals(owner);
        battle.phase = won ? Battle.Phase.WON : Battle.Phase.LOST;
        int[] counts = settle(server, player, battle, won);
        draft(server, owner, battle);
        if (player != null) {
            player.sendSystemMessage(Component.translatable("message.colonydynasty.battle_report", counts[0], counts[1], battle.start)
                    .withStyle(won ? ChatFormatting.GOLD : ChatFormatting.RED));
        }
    }

    /** 플레이어끼리의 싸움이 끝난다. winner가 null이면 비긴 것이다. 두 쪽 병사를 이웃 싸움과 같게 정산하고, 이긴 쪽에 점수를 준다. 후퇴나 접속을 끊은 것이면 17, 졌으면 35다. */
    private static void endRival(MinecraftServer server, Rivalry rivalry, UUID winner, boolean retreat) {
        WorldData data = WorldData.get(server);
        Battle attacker = rivalry.attackerBattle;
        Battle defender = rivalry.defenderBattle;
        rivalry.attackerBattle = null;
        rivalry.defenderBattle = null;
        rivalry.absentAt = Rivalry.PRESENT;
        settleSide(server, rivalry, attacker, rivalry.attacker, winner);
        settleSide(server, rivalry, defender, rivalry.defender, winner);
        for (UUID side : List.of(rivalry.attacker, rivalry.defender)) {
            ServerBossEvent bar = BARS.remove(side);
            if (bar != null) {
                bar.removeAllPlayers();
            }
        }
        if (winner != null) {
            rivalry.tilt(winner, retreat ? 17 : 35);
            rivalry.war.battles++;
            rivalry.war.ticks = Life.DAY;
            Stories.tell(server, "rival_fight_won", Realm.nameOfPlayer(server, winner), Realm.nameOfPlayer(server, rivalry.other(winner)));
        } else {
            Stories.tell(server, "rival_fight_draw", Realm.nameOfPlayer(server, rivalry.attacker), Realm.nameOfPlayer(server, rivalry.defender));
        }
        Rivals.homeLink(server, rivalry);
        data.setDirty();
        if (winner != null) {
            Rivals.settle(server, rivalry);
        }
    }

    /** 플레이어끼리의 싸움을 접속한 사람들에 맞춰 한 걸음 옮긴다. */
    private static void fightRivals(MinecraftServer server, WorldData data) {
        for (Rivalry rivalry : List.copyOf(data.rivalries)) {
            if (rivalry.attackerBattle != null || rivalry.defenderBattle != null) {
                fightRival(server, rivalry, Realm.online(server, rivalry.attacker), Realm.online(server, rivalry.defender));
            }
        }
    }

    /**
     * 플레이어끼리의 싸움을 한 걸음 옮긴다. a와 d는 공격한 쪽과 방어한 쪽의 접속해 있는 플레이어이고, 없으면 null이다.
     * 둘 다 있어야 싸우고, 한쪽이 없으면 두 쪽 몸을 거둬 멈춘다. 끊긴 쪽이 3600틱 넘게 오지 않으면 물러난 것이다. 둘 다 없으면 세지 않는다. 시험도 이 함수를 부른다.
     */
    public static void fightRival(MinecraftServer server, Rivalry rivalry, ServerPlayer a, ServerPlayer d) {
        Battle attacker = rivalry.attackerBattle;
        Battle defender = rivalry.defenderBattle;
        if (attacker == null && defender == null) {
            return;
        }
        if (attacker == null || defender == null || rivalry.state != Rivalry.State.WAR) {
            // 짝이 없는 싸움은 버리고 병사를 돌려보낸다
            dropRival(server, rivalry);
            Rivals.homeLink(server, rivalry);
            return;
        }
        if (a == null && d == null) {
            withdraw(server, attacker);
            withdraw(server, defender);
            rivalry.absentAt = Rivalry.PRESENT;
            return;
        }
        if (a == null || d == null) {
            withdraw(server, attacker);
            withdraw(server, defender);
            long now = server.getTickCount();
            if (rivalry.absentAt == Rivalry.PRESENT) {
                rivalry.absentAt = now;
            }
            if (now - rivalry.absentAt >= ABSENT) {
                endRival(server, rivalry, a != null ? rivalry.attacker : rivalry.defender, true);
            }
            return;
        }
        rivalry.absentAt = Rivalry.PRESENT;
        boolean lostA = advance(a, null, attacker);
        boolean lostD = advance(d, null, defender);
        // 적의 수는 상대 쪽의 병사로 맞춘다
        attacker.reserve = countState(defender, Battle.State.READY);
        attacker.out = countState(defender, Battle.State.OUT);
        defender.reserve = countState(attacker, Battle.State.READY);
        defender.out = countState(attacker, Battle.State.OUT);
        boolean drawn = attacker.standing() == 0 && defender.standing() == 0 && !server.isPvpAllowed();
        WorldData.get(server).setDirty();
        // 물러난 쪽은 진 것이므로 무승부보다 먼저 본다
        if (lostA && lostD) {
            endRival(server, rivalry, null, false);
        } else if (lostA) {
            endRival(server, rivalry, rivalry.defender, attacker.order == Battle.Order.RETREAT);
        } else if (lostD) {
            endRival(server, rivalry, rivalry.attacker, defender.order == Battle.Order.RETREAT);
        } else if (drawn) {
            endRival(server, rivalry, null, false);
        } else {
            bar(a, Realm.nameOfPlayer(server, rivalry.defender), attacker);
            bar(d, Realm.nameOfPlayer(server, rivalry.attacker), defender);
        }
    }

    /** 플레이어끼리의 싸움에서 한쪽이 붙잡혔거나 쓰러져 일어나지 못했다. 그 쪽이 진다. Downing이 부른다. */
    static void defeatRival(MinecraftServer server, Rivalry rivalry, UUID loser) {
        if (rivalry.battleOf(loser) != null) {
            endRival(server, rivalry, rivalry.other(loser), false);
        }
    }

    // ---- 진행자 명령 ----

    /** 진행자 명령: start는 가장 가까운 전쟁 중인 이웃과 싸움을 연다. win과 lose는 싸움을 끝내고, skip은 준비 시간을 건너뛴다. */
    public static Component debug(ServerPlayer player, String verb, Battle.Kind kind) {
        WorldData data = WorldData.get(player.server);
        Land near = null;
        if (verb.equals("start")) {
            for (Land land : data.lands.values()) {
                Relation relation = land.relations.get(player.getUUID());
                if (relation != null && relation.war != null && !relation.war.fallen && relation.war.battle == null
                        && (near == null || land.distance(player.getX(), player.getZ()) < near.distance(player.getX(), player.getZ()))) {
                    near = land;
                }
            }
            if (near == null) {
                return Component.literal("war not found");
            }
            return begin(player, near, kind).message();
        }
        War war = null;
        for (Land land : data.lands.values()) {
            Relation relation = land.relations.get(player.getUUID());
            if (relation != null && relation.war != null && relation.war.battle != null) {
                war = relation.war;
            }
        }
        if (war == null) {
            return Component.literal("battle not found");
        }
        Battle battle = war.battle;
        switch (verb) {
            case "win" -> {
                battle.reserve = 0;
                battle.out = 0;
                clearField(player.server, battle);
                return Component.literal("win");
            }
            case "lose" -> {
                battle.order = Battle.Order.RETREAT;
                return Component.literal("lose");
            }
            case "skip" -> {
                battle.ticks = 0;
                return Component.literal("skip");
            }
            case "down", "capture" -> {
                Soldier foe = null;
                for (Soldier candidate : player.serverLevel().getEntities(ModEntities.SOLDIER.get(), s -> s.battle == battle && s.isAlive() && !s.bound)) {
                    if (foe == null || candidate.distanceToSqr(player) < foe.distanceToSqr(player)) {
                        foe = candidate;
                    }
                }
                if (foe == null) {
                    return Component.literal("foe not found");
                }
                if (verb.equals("down")) {
                    foe.fall();
                    return Component.literal("down");
                }
                if (foe.down == 0 && foe.held == 0) {
                    foe.fall();
                }
                foe.bind(player.getUUID());
                return Component.literal("capture");
            }
            default -> {
                return Component.literal("unknown " + verb);
            }
        }
    }
}
