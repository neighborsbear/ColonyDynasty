package com.neighborsbear.colonydynasty.world;

import net.minecraft.world.entity.Mob;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.ChatFormatting;
import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Battle;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.Rivalry;
import com.neighborsbear.colonydynasty.core.War;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModEntities;
import com.neighborsbear.colonydynasty.platform.ModItems;
import net.minecraft.world.entity.LivingEntity;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** 전투에서 플레이어가 쓰러지고 붙잡히는 일과, 풀려나는 길. 기록은 WorldData.jailed에 남는다. */
public final class Downing {
    /** 쓰러져 있는 동안 병사가 붙거나, 적이 붙어 있어야 하는 틱. 5초다. */
    private static final int HOLD = 100;
    /** 붙어 있는 거리(칸). */
    private static final double NEAR = 2;
    /** 붙잡힌 뒤 가둔 자리에서 이 칸을 벗어나면 되돌아온다. */
    private static final double LEASH = 24;
    /** 붙잡힌 뒤 접속해 있으면 사흘째에 이웃이 풀어 준다. */
    private static final long SERVED = 3 * Life.DAY;
    /** 전장의 가장자리. 플레이어가 이 칸 안에 있어야 쓰러진다. */
    private static final double REACH = 160;
    /** 우클릭을 이어 누른 시간을 재는 막대. 사이가 6틱보다 길면 끊긴다. */
    private static final Map<UUID, Hold> HOLDS = new HashMap<>();
    /** 마비 화살의 표시. 화살 개체의 태그로 단다. */
    public static final String NUMBING = "colonydynasty.numbing";
    private static final Random RANDOM = new Random();

    private Downing() {
    }

    /** 누른 시간을 잰다. 처음 누른 순간이면 0이다. */
    private static final class Hold {
        final UUID target;
        final long start;
        long last;

        Hold(UUID target, long start) {
            this.target = target;
            this.start = start;
            this.last = start;
        }
    }

    /** 세계를 비울 때 누른 시간도 비운다. */
    public static void clear() {
        HOLDS.clear();
    }

    /** 저장해도 이어지는 시계. 서버를 다시 켜도 되돌아가지 않는다. */
    private static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    /** 이 플레이어의 기록. 없으면 null. */
    static Jail jail(ServerPlayer player) {
        return WorldData.get(player.server).jailed.get(player.getUUID());
    }

    /** 쓰러졌거나 붙잡혀 있어 아무것도 하지 못하는 플레이어인지. 적은 이런 플레이어를 고르지 않는다. */
    public static boolean out(Entity entity) {
        return entity instanceof ServerPlayer player && jail(player) != null;
    }

    /** 쓰러져 있고 아직 붙잡히지 않았는지. 병사들이 일으키러 간다. */
    static boolean downed(Entity entity) {
        return entity instanceof ServerPlayer player && jail(player) != null && !jail(player).captured;
    }

    /** 전투 중의 플레이어가 죽을 상처를 입었다면 죽지 않고 쓰러진다. 처리했으면 true. */
    public static boolean onDeath(ServerPlayer player, DamageSource source) {
        WorldData data = WorldData.get(player.server);
        // 이미 쓰러지거나 붙잡힌 채 죽었다면 기록을 지우고 평범하게 죽는다
        if (data.jailed.remove(player.getUUID()) != null) {
            stand(player);
            data.setDirty();
            return false;
        }
        if (!ModConfig.playerDown() || source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
            return false;
        }
        for (Land land : data.lands.values()) {
            Relation relation = land.relations.get(player.getUUID());
            War war = relation == null ? null : relation.war;
            if (war == null || war.battle == null || war.battle.phase != Battle.Phase.FIGHT) {
                continue;
            }
            Battle battle = war.battle;
            boolean near = player.level().dimension().location().toString().equals(battle.dimension)
                    && Math.hypot(player.getX() - battle.x, player.getZ() - battle.z) <= REACH;
            if (near) {
                data.jailed.put(player.getUUID(), new Jail(land.id, now(player.server)));
                data.setDirty();
                player.setHealth(1);
                player.invulnerableTime = 40;
                // 둘레의 적은 쓰러진 사람을 더 때리지 않는다
                player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32), mob -> mob.getTarget() == player).forEach(mob -> mob.setTarget(null));
                return true;
            }
        }
        // 플레이어끼리의 싸움에서 쓰러지는 것도 같다. 기록에 rival을 두고 이웃의 땅은 쓰지 않는다
        Battle fight = Rivals.fightOf(data, player.getUUID());
        if (fight != null && fight.phase == Battle.Phase.FIGHT && player.level().dimension().location().toString().equals(fight.dimension)
                && Math.hypot(player.getX() - fight.x, player.getZ() - fight.z) <= REACH) {
            Jail jail = new Jail(null, now(player.server));
            jail.rival = true;
            data.jailed.put(player.getUUID(), jail);
            data.setDirty();
            player.setHealth(1);
            player.invulnerableTime = 40;
            player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32), mob -> mob.getTarget() == player).forEach(mob -> mob.setTarget(null));
            return true;
        }
        return false;
    }

    /** 접속하면 쓰러진 채 나간 플레이어는 붙잡힌 것으로 한다. 붙잡힌 플레이어는 가둔 자리로 보낸다. */
    public static void login(ServerPlayer player) {
        Jail jail = jail(player);
        if (jail == null) {
            return;
        }
        WorldData data = WorldData.get(player.server);
        if (!jail.captured) {
            capture(player.server, data, player, jail, now(player.server));
        } else {
            jailSpot(player.server, data, player, jail);
            ways(player, jail);
        }
    }

    /** 10틱마다 부른다. 쓰러진 사람은 일으켜지거나 붙잡히고, 붙잡힌 사람은 사흘이나 구출을 기다린다. */
    public static void tick(MinecraftServer server) {
        WorldData data = WorldData.get(server);
        for (Map.Entry<UUID, Jail> entry : List.copyOf(data.jailed.entrySet())) {
            ServerPlayer player = Realm.online(server, entry.getKey());
            if (player != null) {
                step(player, entry.getValue());
            }
        }
    }

    /** 한 사람의 한 걸음. 시험도 이 함수를 부른다. */
    public static void step(ServerPlayer player, Jail jail) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        if (jail.captured) {
            captured(server, data, player, jail, now(server));
        } else {
            downed(server, data, player, jail, now(server));
        }
    }

    private static void downed(MinecraftServer server, WorldData data, ServerPlayer player, Jail jail, long now) {
        // 플레이어끼리의 싸움이 없으면 기록만 남은 것이니 그냥 일으킨다
        Battle fight = jail.rival ? Rivals.fightOf(data, player.getUUID()) : null;
        if (jail.rival && fight == null) {
            getUp(player, data);
            return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 5, false, false));
        player.setForcedPose(Pose.SWIMMING);
        if (now - jail.since >= Downed.FALL) {
            capture(server, data, player, jail, now);
            return;
        }
        // 가장 가까운 서 있는 병사가 일으키러 간다. 둘레에 적이 있고 서 있는 병사가 없으면 붙잡힌다
        List<Trooper> troops = List.copyOf(player.serverLevel().getEntities(ModEntities.TROOPER.get(),
                troop -> player.getUUID().equals(troop.lord) && troop.isAlive() && troop.down == 0 && troop.battle != null));
        Trooper nearest = troops.stream().min(Comparator.comparing((Trooper troop) -> !troop.medic()).thenComparingDouble(troop -> troop.distanceToSqr(player))).orElse(null);
        for (Trooper troop : troops) {
            troop.aidFor = troop == nearest ? player : null;
        }
        jail.aid = nearest != null && nearest.distanceTo(player) <= NEAR ? jail.aid + 10 : 0;
        Battle enemy = fight == null ? null : fight.rival;
        boolean foe = jail.rival ? enemy != null && !player.serverLevel().getEntities(ModEntities.TROOPER.get(),
                troop -> troop.battle == enemy && troop.isAlive() && troop.distanceTo(player) <= NEAR).isEmpty()
                : !player.serverLevel().getEntities(ModEntities.SOLDIER.get(),
                soldier -> soldier.isAlive() && player.getUUID().equals(soldier.enemy) && soldier.distanceTo(player) <= NEAR).isEmpty();
        jail.threat = nearest == null && foe ? jail.threat + 10 : 0;
        data.setDirty();
        if (jail.aid >= (nearest != null && nearest.medic() ? Downed.MEDIC_HELP : HOLD)) {
            data.jailed.remove(player.getUUID());
            player.setHealth(6);
            stand(player);
            player.displayClientMessage(Component.translatable("status.colonydynasty.rescued"), true);
            return;
        }
        if (jail.threat >= HOLD) {
            capture(server, data, player, jail, now);
            return;
        }
        int left = (int) Math.ceil((Downed.FALL - (now - jail.since)) / 20.0);
        player.displayClientMessage(Component.translatable("status.colonydynasty.downed", Math.max(0, left)), true);
    }

    /** 붙잡혔다. 전투는 진 것이고, 가둔 자리로 옮긴다. 붙잡힌 날과 몸값을 기록한다. */
    private static void capture(MinecraftServer server, WorldData data, ServerPlayer player, Jail jail, long now) {
        if (jail.rival) {
            // 플레이어끼리의 싸움에서는 가두지 않는다. 기록을 지우고 일으킨 뒤 그 싸움을 진다
            Rivalry rivalry = Rivals.fighting(data, player.getUUID());
            data.jailed.remove(player.getUUID());
            getUp(player, data);
            if (rivalry != null) {
                Battles.defeatRival(server, rivalry, player.getUUID());
            }
            return;
        }
        Land land = data.lands.get(jail.land);
        War war = land == null ? null : land.relation(player.getUUID()).war;
        jail.guards = player.serverLevel().getEntities(ModEntities.TROOPER.get(),
                troop -> player.getUUID().equals(troop.lord) && troop.isAlive() && troop.down == 0).size();
        jail.captured = true;
        stand(player);
        player.setHealth(Math.max(player.getHealth(), 6));
        jail.since = now;
        jail.aid = 0;
        jail.threat = 0;
        jail.served = 0;
        jail.ransom = war == null ? Captives.SOLDIER : Wars.ransom(war);
        if (land != null && war != null) {
            Battles.defeat(player, land, war);
        }
        data.setDirty();
        jailSpot(server, data, player, jail);
        ways(player, jail);
        Stories.tell(server, "player_captured", land == null ? "" : land.name, PlayerService.nameOf(player));
    }

    /** 기록을 지우고 체력 6으로 일으킨다. */
    private static void getUp(ServerPlayer player, WorldData data) {
        data.jailed.remove(player.getUUID());
        player.setHealth(6);
        stand(player);
        player.displayClientMessage(Component.translatable("status.colonydynasty.rescued"), true);
        data.setDirty();
    }

    /** 풀려나는 길을 누를 수 있는 글자로 알린다. */
    private static void ways(ServerPlayer player, Jail jail) {
        player.sendSystemMessage(Component.translatable("message.colonydynasty.jail_ways").withStyle(ChatFormatting.GOLD)
                .append(" ").append(way("ransom", jail.ransom)).append(" ").append(way("escape")));
    }

    private static Component way(String key, Object... args) {
        return Component.translatable("message.colonydynasty.jail_way_" + key, args)
                .withStyle(style -> style.withColor(ChatFormatting.AQUA).withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/dynasty captive " + key)));
    }

    /** 이웃 마을 가운데의 열린 땅으로 옮긴다. 찾지 못하면 그 자리에 있다. */
    private static void jailSpot(MinecraftServer server, WorldData data, ServerPlayer player, Jail jail) {
        Land land = data.lands.get(jail.land);
        ServerLevel level = land == null ? null : level(server, land.dimension);
        if (level != null) {
            level.getChunk(land.x >> 4, land.z >> 4);
        }
        BlockPos spot = level == null ? null : Villages.open(level, land.x, land.z);
        if (spot != null) {
            place(player, level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        }
        jail.x = player.getBlockX();
        jail.y = player.getBlockY();
        jail.z = player.getBlockZ();
        if (spot != null) {
            jail.x = spot.getX();
            jail.y = spot.getY();
            jail.z = spot.getZ();
        }
    }

    /** 붙잡힌 플레이어는 가둔 자리에서 24칸을 벗어나면 되돌아온다. 사흘이나 구출로 풀려난다. */
    private static void captured(MinecraftServer server, WorldData data, ServerPlayer player, Jail jail, long now) {
        jail.served += 10;
        Land land = data.lands.get(jail.land);
        if (land != null && player.serverLevel().dimension().location().toString().equals(land.dimension)
                && Math.hypot(player.getX() - jail.x, player.getZ() - jail.z) > LEASH) {
            place(player, player.serverLevel(), jail.x + 0.5, jail.y, jail.z + 0.5);
        }
        War war = land == null ? null : land.relation(player.getUUID()).war;
        // 땅이 사라졌거나 전쟁이 끝났으면 가둘 까닭이 없다. 잡힌 지 1분은 지나야 한다
        if (jail.served >= Downed.FALL && (land == null || land.ruined || war == null || war.fallen)) {
            release(server, data, player, jail, 0);
            return;
        }
        if (jail.served >= SERVED) {
            release(server, data, player, jail, -10);
            return;
        }
        long day = Stories.day(server);
        if (now - jail.since >= Downed.FALL && day > jail.lastRescue) {
            jail.lastRescue = day;
            Person me = DynastyData.get(server).played(player.getUUID());
            double chance = Battle.rescue(jail.guards, me == null ? 0 : me.effective(Aptitude.MIGHT), me == null ? 0 : me.effective(Aptitude.WIT));
            if (RANDOM.nextDouble() < chance) {
                release(server, data, player, jail, 0);
                return;
            }
        }
        data.setDirty();
    }

    /** 풀려난다. 자기 정착지 가운데나 침대, 월드 시작점으로 돌아온다. */
    private static void release(MinecraftServer server, WorldData data, ServerPlayer player, Jail jail, int mood) {
        data.jailed.remove(player.getUUID());
        Land land = data.lands.get(jail.land);
        if (land != null && mood != 0) {
            land.relation(player.getUUID()).change(mood);
        }
        stand(player);
        home(server, player);
        Stories.tell(server, "player_freed", land == null ? "" : land.name, PlayerService.nameOf(player));
        data.setDirty();
    }

    /** 쓰러진 자세와 느려짐을 푼다. */
    private static void stand(ServerPlayer player) {
        player.setForcedPose(null);
        player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }

    private static void home(MinecraftServer server, ServerPlayer player) {
        IColony colony = Residents.colony(player);
        if (colony != null) {
            ServerLevel level = server.getLevel(colony.getDimension());
            if (level != null) {
                BlockPos center = colony.getCenter();
                set(player, level, center);
                return;
            }
        }
        BlockPos bed = player.getRespawnPosition();
        ServerLevel level = server.getLevel(player.getRespawnDimension());
        if (bed != null && level != null) {
            set(player, level, bed);
            return;
        }
        ServerLevel overworld = server.overworld();
        BlockPos spawn = overworld.getSharedSpawnPos();
        set(player, overworld, spawn);
    }

    /** 이 자리 곁의 설 수 있는 곳에 세운다. */
    private static void set(ServerPlayer player, ServerLevel level, BlockPos at) {
        level.getChunk(at);
        BlockPos spot = Battles.beside(level, at, 4);
        BlockPos to = spot == null ? at.above() : spot;
        place(player, level, to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
    }

    private static void place(ServerPlayer player, ServerLevel level, double x, double y, double z) {
        player.teleportTo(level, x, y, z, player.getYRot(), player.getXRot());
    }

    static ServerLevel level(MinecraftServer server, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    /** 몸값을 내고 풀려난다. 금이 모자라면 실패한다. */
    public static Result ransom(ServerPlayer player) {
        Jail jail = jail(player);
        if (jail == null || !jail.captured) {
            return Result.fail("not_now");
        }
        if (CourtService.gold(player) < jail.ransom) {
            return Result.fail("jail_gold", jail.ransom);
        }
        CourtService.pay(player, jail.ransom);
        release(player.server, WorldData.get(player.server), player, jail, 0);
        return Result.ok("jail_ransomed");
    }

    /** 하루 한 번, 잡힌 뒤 60초부터 탈출을 한다. 실패하면 체력이 절반이 되고 다음 날까지 기다린다. */
    public static Result escape(ServerPlayer player) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        Jail jail = jail(player);
        long day = Stories.day(server);
        if (jail == null || !jail.captured || now(server) - jail.since < Downed.FALL || day <= jail.lastTry) {
            return Result.fail("jail_wait");
        }
        jail.lastTry = day;
        Person me = DynastyData.get(server).played(player.getUUID());
        int might = me == null ? 0 : me.effective(Aptitude.MIGHT);
        int wit = me == null ? 0 : me.effective(Aptitude.WIT);
        int finesse = me == null ? 0 : me.effective(Aptitude.FINESSE);
        if (RANDOM.nextDouble() < Battle.escape(might, wit, finesse)) {
            release(server, data, player, jail, 0);
            return Result.ok("jail_escaped");
        }
        data.setDirty();
        // 재능이 아주 낮으면 실패할 때 죽을 수도 있다
        if (might + wit + finesse < 60 && RANDOM.nextDouble() < 0.1) {
            data.jailed.remove(player.getUUID());
            player.kill();
            return Result.fail("jail_died");
        }
        player.setHealth(player.getHealth() / 2);
        return Result.fail("jail_failed");
    }

    /** 진행자 명령: 붙잡힌 것을 돈 없이 푼다. */
    public static Result free(ServerPlayer player) {
        Jail jail = jail(player);
        if (jail == null) {
            return Result.fail("not_now");
        }
        release(player.server, WorldData.get(player.server), player, jail, 0);
        return Result.ok("jail_freed");
    }

    /** 우클릭 처리. 포박된 적을 따라오게 하거나 그만두게 하고, 쓰러진 적을 끈으로 묶고, 쓰러진 사람을 쪼그려 일으킨다. 처리했으면 true. */
    public static boolean interact(ServerPlayer player, Entity target) {
        if (out(player)) {
            return true;
        }
        long now = now(player.server);
        if (player.hurtTime > 0) {
            HOLDS.remove(player.getUUID()); // 맞으면 묶던 손이 끊긴다
        }
        if (target instanceof Soldier foe && foe.bound) {
            // 처음 누른 순간에만 따라오기를 바꾼다
            if (hold(player, foe.getUUID(), now) == 0) {
                foe.captor = foe.captor == null ? player.getUUID() : null;
            }
            return true;
        }
        if (target instanceof Soldier foe && (foe.down > 0 || foe.held > 0)) {
            long held = hold(player, foe.getUUID(), now);
            ItemStack hand = player.getMainHandItem();
            if (held >= Downed.HELD_BIND && (hand.is(ModItems.rope()) || hand.is(Items.LEAD))) {
                hand.shrink(1);
                foe.bind(player.getUUID());
            }
            return true;
        }
        if (target instanceof ServerPlayer fallen && player.isShiftKeyDown() && downed(fallen)) {
            if (hold(player, fallen.getUUID(), now) >= HOLD) {
                WorldData data = WorldData.get(player.server);
                data.jailed.remove(fallen.getUUID());
                data.setDirty();
                fallen.setHealth(6);
                stand(fallen);
                fallen.displayClientMessage(Component.translatable("status.colonydynasty.rescued"), true);
            }
            return true;
        }
        return false;
    }

    /** 마비 화살이 맞았다. 병사는 약 기운을 하나 얻고, 다른 생물은 5초 느려진다. */
    public static void arrowHit(Entity arrow, Entity target) {
        if (!arrow.getTags().contains(NUMBING)) {
            return;
        }
        if (target instanceof Soldier soldier) {
            soldier.drugged(1);
        } else if (target instanceof LivingEntity living && !(living instanceof Townsman) && !(living instanceof net.minecraft.world.entity.player.Player)) {
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 3));
        }
    }

    /** 우클릭을 이어 누른 시간(틱). 처음이면 0. */
    private static long hold(ServerPlayer player, UUID target, long now) {
        Hold hold = HOLDS.get(player.getUUID());
        if (hold == null || !hold.target.equals(target) || now - hold.last > 6) {
            hold = new Hold(target, now);
            HOLDS.put(player.getUUID(), hold);
        }
        hold.last = now;
        return now - hold.start;
    }
}
