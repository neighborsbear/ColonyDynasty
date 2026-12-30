package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Battle;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Relation;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** 전쟁의 싸움을 전장에서 치른다. 우리 병사는 플레이어 곁에 모이고, 적은 이웃 쪽에서 몰려온다. */
public final class Battles {
    /** 이만큼의 틱마다 싸움이 한 걸음 나아간다. */
    static final int STEP = 10;
    /** 플레이어가 전장 이 칸 안에 있어야 싸운다. */
    private static final double REACH = 160;
    /** 전장을 떠난 채 이 틱이 지나면 후퇴로 본다. 60초다. */
    private static final long AWAY = 1200;
    /** 다친 병사를 다시 부를 수 없는 날수. */
    private static final int WOUND_DAYS = 3;
    /** 적 병사는 전투가 끝날 때까지 물러나지 않는다. */
    private static final int STAY = Integer.MAX_VALUE / 2;
    private static final Random RANDOM = new Random();
    /** 플레이어마다의 싸움 막대. */
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();

    /** 집에 돌아왔지만 몸이 아직 나타나지 않은 부상자. 나타나면 체력을 깎는다. */
    private static final List<Battle.Troop> HURTING = new ArrayList<>();

    private Battles() {
    }

    /** 세계를 비울 때 막대도 비운다. */
    public static void clear() {
        BARS.values().forEach(ServerBossEvent::removeAllPlayers);
        BARS.clear();
        HURTING.clear();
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
        if (kind == Battle.Kind.DEFEND) {
            IColony colony = home(player);
            if (colony == null) {
                return Result.fail("battle_site");
            }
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
        Battle battle = new Battle(kind, dimension, center.getX(), center.getY(), center.getZ(), Battle.foes(kind, land.army));
        battle.troops.addAll(recruit(server, player.getUUID(), data));
        for (Battle.Troop troop : battle.troops) {
            IColony colony = Citizens.byKey(troop.colony);
            ICitizenData citizen = colony == null ? null : colony.getCitizenManager().getCivilian(troop.citizen);
            if (citizen != null) {
                away(colony, citizen);
            }
        }
        war.battle = battle;
        war.ticks = Life.DAY;
        data.setDirty();
        Wars.everyone(player, Component.translatable("message.colonydynasty.battle_muster", land.name, battle.troops.size()).withStyle(ChatFormatting.GOLD));
        return Result.ok("battle_begun", land.name);
    }

    /** 이웃이 쳐들어올 곳. 플레이어가 지금 다스리는 정착지 안에 있을 때만 온다. */
    private static IColony home(ServerPlayer player) {
        IColony colony = Citizens.at(player.serverLevel(), player.blockPosition());
        return colony != null && Realm.isKing(player, colony) ? colony : null;
    }

    /** 이 플레이어가 치르고 있는 싸움이 있는지. 한 번에 하나만 치른다. */
    private static boolean busy(WorldData data, UUID player) {
        return data.lands.values().stream().map(land -> land.relations.get(player))
                .anyMatch(relation -> relation != null && relation.war != null && relation.war.battle != null);
    }

    /** 정착지마다 경비병의 절반까지(올림), 모두 합쳐 maxTroops명까지. 센 사람부터. 다친 사람과 여행 중인 사람은 빠진다. */
    private static List<Battle.Troop> recruit(MinecraftServer server, UUID player, WorldData data) {
        DynastyData dynasty = DynastyData.get(server);
        long today = Stories.day(server);
        List<Battle.Troop> all = new ArrayList<>();
        for (IColony colony : Nations.colonies(server, player)) {
            List<Battle.Troop> guards = new ArrayList<>();
            for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
                if (citizen.getJob() == null || !citizen.getJob().isGuard() || !Trade.eligible(dynasty, colony, citizen)) {
                    continue;
                }
                Person person = Citizens.person(dynasty, citizen);
                if (data.wounded.getOrDefault(person.id, 0L) > today) {
                    continue;
                }
                guards.add(new Battle.Troop(Citizens.key(colony), citizen.getId(), person.id, citizen.getName(),
                        person.effective(Aptitude.MIGHT), person.effective(Aptitude.WIT)));
            }
            guards.sort(Comparator.comparingInt((Battle.Troop troop) -> troop.might).reversed());
            all.addAll(guards.subList(0, (guards.size() + 1) / 2));
        }
        all.sort(Comparator.comparingInt((Battle.Troop troop) -> troop.might).reversed());
        return new ArrayList<>(all.subList(0, Math.min(all.size(), ModConfig.maxTroops())));
    }

    /** 시민을 여행 보낸다. 싸움이 끝날 때 finishTravellingFor로 돌아온다. */
    private static void away(IColony colony, ICitizenData citizen) {
        colony.getTravellingManager().startTravellingTo(citizen, colony.getCenter(), 30 * (int) Life.DAY);
        citizen.getEntity().ifPresent(entity -> entity.remove(Entity.RemovalReason.DISCARDED));
    }

    /** 플레이어가 우리 병사에게 내리는 명령. */
    public static Result order(ServerPlayer player, Land land, Battle.Order order) {
        War war = land.relation(player.getUUID()).war;
        if (war == null || war.battle == null) {
            return Result.fail("not_now");
        }
        war.battle.order = order;
        return Result.ok("order_" + order.key());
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
    static CompoundTag write(Battle battle) {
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
            troops.add(r);
        }
        t.put("troops", troops);
        return t;
    }

    static Battle read(CompoundTag t) {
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
        ListTag troops = t.getList("troops", Tag.TAG_COMPOUND);
        for (int i = 0; i < troops.size(); i++) {
            CompoundTag r = troops.getCompound(i);
            Battle.Troop troop = new Battle.Troop(r.getString("colony"), r.getInt("citizen"), r.hasUUID("person") ? r.getUUID("person") : null,
                    r.getString("name"), r.getInt("might"), r.getInt("wit"));
            troop.state = Battle.State.byKey(r.getString("state"));
            battle.troops.add(troop);
        }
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
    }

    /** 싸움을 한 걸음 옮긴다. 시험도 이 함수를 부른다. */
    public static void step(ServerPlayer player, Land land, War war) {
        Battle battle = war.battle;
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
            if (battle.phase == Battle.Phase.FIGHT) {
                summon(player, land, battle);
            }
        }
        if (battle.lost(player.isAlive())) {
            finish(player, land, war, battle, false);
        } else if (battle.won()) {
            finish(player, land, war, battle, true);
        } else {
            bar(player, land, battle);
        }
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
        boolean march = battle.kind == Battle.Kind.FIELD || battle.kind == Battle.Kind.DEFEND;
        for (Soldier foe : foes) {
            if (foe.down > 0 || foe.held > 0 || foe.bound || foe.helpTo != null || foe.getTarget() != null || !foe.getNavigation().isDone()) {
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
        for (Battle.Troop troop : battle.troops) {
            if (troop.state != Battle.State.READY) {
                continue;
            }
            IColony colony = Citizens.byKey(troop.colony);
            ICitizenData citizen = colony == null ? null : colony.getCitizenManager().getCivilian(troop.citizen);
            if (citizen == null) {
                troop.state = Battle.State.DEAD;
                continue;
            }
            BlockPos pos = beside(player.serverLevel(), player.blockPosition(), 6);
            if (pos != null && spawnTrooper(player, battle, troop, citizen, pos) != null) {
                troop.state = Battle.State.OUT;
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
        trooper.setCustomName(Component.literal(troop.name));
        trooper.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20 + troop.might / 5);
        trooper.setHealth(20 + troop.might / 5);
        trooper.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(48);
        trooper.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(3 + troop.might / 25.0);
        equip(trooper, citizen);
        level.addFreshEntity(trooper);
        return trooper;
    }

    /** 시민의 무기와 갑옷을 복사해 든다. 없으면 돌 검과 가죽 갑옷이다. 떨어뜨리지 않는다. */
    private static void equip(Trooper trooper, ICitizenData citizen) {
        var inventory = citizen.getInventory();
        ItemStack weapon = ItemStack.EMPTY;
        for (int i = 0; i < inventory.getSlots() && weapon.isEmpty(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (stack.getItem() instanceof SwordItem || stack.getItem() instanceof AxeItem) {
                weapon = stack.copy();
            }
        }
        trooper.setItemSlot(EquipmentSlot.MAINHAND, weapon.isEmpty() ? new ItemStack(Items.STONE_SWORD) : weapon);
        trooper.setDropChance(EquipmentSlot.MAINHAND, 0);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        Item[] leather = {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS};
        for (int i = 0; i < slots.length; i++) {
            ItemStack armor = inventory.getArmorInSlot(slots[i]);
            trooper.setItemSlot(slots[i], armor.isEmpty() ? new ItemStack(leather[i]) : armor.copy());
            trooper.setDropChance(slots[i], 0);
        }
    }

    /** 적을 내보낸다. 한 번에 FRONT명까지 나와 있고, 우두머리가 필요하면 먼저 세운다. 우두머리 곁에는 호위 둘이 선다. */
    private static void summon(ServerPlayer player, Land land, Battle battle) {
        ServerLevel level = player.serverLevel();
        BlockPos center = new BlockPos(battle.x, battle.y, battle.z);
        for (int tries = 0; tries < 3 && battle.out < Battle.FRONT && battle.reserve > 0; tries++) {
            BlockPos pos = foePos(level, land, battle);
            if (pos == null) {
                break;
            }
            boolean boss = battle.bossReady && battle.hasLeader();
            Soldier first = summonAt(player, land, battle, pos, center, 64, boss);
            if (first == null) {
                break;
            }
            if (boss) {
                battle.bossReady = false;
                for (int guard = 0; guard < 2 && battle.out < Battle.FRONT && battle.reserve > 0; guard++) {
                    BlockPos near = around(level, pos, 4);
                    Soldier escort = near == null ? null : summonAt(player, land, battle, near, center, 64, false);
                    if (escort != null) {
                        escort.guarding = first;
                    }
                }
            }
        }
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
        if (RANDOM.nextDouble() < Battle.survival(troop.might, troop.wit, hospital)) {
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
        // 끝날 때 쓰러져 있던 우리 병사: 이겼으면 부상으로 거두고, 졌으면 살아남는지 정한다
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

    private static void bar(ServerPlayer player, Land land, Battle battle) {
        ServerBossEvent bar = BARS.computeIfAbsent(player.getUUID(), id -> new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS));
        int ours = (int) battle.troops.stream().filter(troop -> troop.state == Battle.State.READY || troop.state == Battle.State.OUT).count();
        int foes = battle.reserve + battle.out;
        bar.setName(Component.translatable("battle.colonydynasty.bar", land.name, ours, foes));
        bar.setProgress(battle.start == 0 ? 0 : Math.min(1, (float) foes / battle.start));
        bar.addPlayer(player);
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
