package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Battle;
import com.neighborsbear.colonydynasty.core.Engine;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Lob;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.core.Site;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

/**
 * 공성 무기의 예약, 값 내기와 돌려주기, 엔티티 처리. 싸움 쪽 Battles는 이 클래스만 부른다.
 * 값은 예약이 받아들여진 뒤에만 빼고, 돌려줄 때는 예약 목록에서 빼면서 한 번만 준다.
 */
public final class Sieges {
    /** 한 걸음에 진영에서 나오는 무기의 수. */
    static final int OUT_PER_STEP = 4;
    /** 파성추가 부수는 칸의 거리 한계(싸움 중심에서). */
    static final double KEEP = 96;
    /** 투석기의 사정거리(칸). */
    static final double MIN_RANGE = 24;
    static final double MAX_RANGE = 64;
    /** 던지는 힘의 중력. 돌 엔티티의 중력과 같다. */
    static final double GRAVITY = 0.03;
    /** 움직이는 속도(칸/틱). 병사가 다 붙었을 때다. */
    static final double SPEED = 0.12;
    /** 막혀 이 틱 동안 나아가지 못하면 그 자리를 자리로 삼는다. */
    static final int STUCK = 40;
    static final int RAM_SWING = 40;
    static final int CATAPULT_RELOAD = 80;
    static final int RAM_HIT_FOE = 6;
    static final int STONE_HIT = 8;
    static final int STONE_BLOCKS = 6;
    private static final Random RANDOM = new Random();

    private Sieges() {
    }

    /** 맞은 힘. 근접은 그대로, 도끼는 두 배, 화살은 1, 불은 두 배에 불이 붙는다. */
    public enum Blow {
        NONE, HIT, AXE, ARROW, FIRE, BURN;

        public int apply(float amount) {
            return switch (this) {
                case NONE -> 0;
                case HIT -> Math.max(1, Math.round(amount));
                case AXE, FIRE, BURN -> Math.max(2, Math.round(amount) * 2);
                case ARROW -> 1;
            };
        }
    }

    // ---- 맞기와 부서지기 ----

    /** 이 무기가 이 공격을 받는지 정한다. 같은 편은 다치지 않는다. 불과 폭발은 누구나 준다. */
    public static Blow blow(SiegeEngine engine, DamageSource source) {
        if (source.is(net.minecraft.world.damagesource.DamageTypes.ON_FIRE)) {
            // 이미 타고 있다. 여기서 다시 불을 붙이면 꺼지지 않는다
            return Blow.BURN;
        }
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {
            return Blow.FIRE;
        }
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {
            return Blow.HIT;
        }
        Entity by = source.getEntity();
        if (by == null) {
            return Blow.NONE;
        }
        // 우리 무기는 우리 병사와 우리 플레이어를 맞히지 않는다. 플레이어끼리의 싸움에서는 상대 병사가 우리 무기를 맞힐 수 있다
        if (engine.isFoe() ? by instanceof Soldier : by instanceof Trooper trooper && (engine.lord == null || engine.lord.equals(trooper.lord)) || by instanceof ServerPlayer player && player.getUUID().equals(engine.lord)) {
            return Blow.NONE;
        }
        if (source.getDirectEntity() instanceof AbstractArrow) {
            return Blow.ARROW;
        }
        if (by instanceof LivingEntity living && living.getMainHandItem().getItem() instanceof AxeItem) {
            return Blow.AXE;
        }
        return Blow.HIT;
    }

    /** 살아 있고 싸움에 나와 있는 무기인지. */
    public static boolean live(SiegeEngine engine) {
        return engine.siege != null && engine.siege.state == Battle.Siege.State.OUT && engine.isAlive();
    }

    /** 내구도를 깎는다. 0이 되면 부서진다. 불이면 5초 동안 탄다. */
    public static void damage(SiegeEngine engine, int amount, boolean flame) {
        if (flame) {
            engine.setSecondsOnFire(5);
        }
        Battle.Siege siege = engine.siege;
        siege.health = Math.max(0, siege.health - amount);
        engine.setPercent(Engine.percent(siege.health, siege.kind.durability));
        engine.playSound(net.minecraft.sounds.SoundEvents.WOOD_HIT, 1, 0.8F);
        if (siege.health <= 0) {
            broken(engine);
        }
    }

    /** 부서졌다. 우리 것은 값을 돌려주지 않고, 적의 것은 막대기와 통나무를 조금 떨군다. */
    static void broken(SiegeEngine engine) {
        Battle.Siege siege = engine.siege;
        siege.state = Battle.Siege.State.LOST;
        siege.health = 0;
        engine.setState(SiegeEngine.BROKEN);
        release(engine);
        if (engine.level() instanceof ServerLevel level) {
            engine.playSound(net.minecraft.sounds.SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1, 0.7F);
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState()),
                    engine.getX(), engine.getY(0.5), engine.getZ(), 60, siege.kind.width / 3, siege.kind.height / 4, siege.kind.width / 3, 0.1);
            if (siege.foe) {
                drop(level, engine, new ItemStack(Items.STICK, 1 + RANDOM.nextInt(2)));
                drop(level, engine, new ItemStack(Items.OAK_LOG, 1 + RANDOM.nextInt(3)));
            }
        }
        engine.discard();
    }

    private static void drop(ServerLevel level, SiegeEngine engine, ItemStack stack) {
        level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, engine.getX(), engine.getY() + 0.5, engine.getZ(), stack));
    }

    // ---- 미는 병사 ----

    /** 병사가 무기를 민다고 적는다. 무기 쪽 목록에도 넣는다. */
    static void push(Townsman body, SiegeEngine engine) {
        body.pushing = engine;
        engine.crew.add(body);
    }

    /** 병사가 밀던 무기를 놓는다. 둘 다에서 뺀다. 밀고 있지 않으면 아무것도 하지 않는다. */
    public static void unpush(Townsman body) {
        if (body.pushing != null) {
            body.pushing.crew.remove(body);
            body.pushing = null;
        }
    }

    /** 플레이어가 이 병사에게 따로 명령을 내렸다. 무기를 놓고, 30초 동안은 다시 밀러 가지 않는다. */
    static void excuse(Townsman body) {
        unpush(body);
        body.climbing = null;
        body.excused = body.tickCount + 600;
    }



    static void release(SiegeEngine engine) {
        new ArrayList<>(engine.crew).forEach(Sieges::unpush);
        engine.crew.clear();
    }

    /** 무기 뒤에 붙어 있는 미는 사람의 수. */
    public static int pushers(SiegeEngine engine) {
        double[] r = rear(engine, 0.8);
        return (int) engine.crew.stream().filter(body -> Math.hypot(body.getX() - r[0], body.getZ() - r[2]) <= 2.5 && Math.abs(body.getY() - r[1]) <= 2.5).count();
    }

    /** 무기 뒤쪽의 자리. 병사가 민다면 여기 선다. 기어오르는 자리는 상자 가까이다. */
    static double[] rear(SiegeEngine engine, double gap) {
        double[] f = engine.forward();
        double back = engine.kind().width / 2 + gap;
        return new double[]{engine.getX() - f[0] * back, engine.getY(), engine.getZ() - f[1] * back};
    }

    /** 미는 병사를 뒤쪽 자리로 보낸다. */
    static void keepBeside(Townsman body, SiegeEngine engine) {
        double[] r = rear(engine, 0.8);
        if (body.distanceToSqr(r[0], r[1], r[2]) > 2.25) {
            body.getNavigation().moveTo(r[0], r[1], r[2], 1.1);
        }
    }

    /** 적이 다섯 칸 이상 높은데 걸어갈 길이 없으면 32칸 안의 탑이나 사다리로 오르러 간다. */
    static void wantClimb(Townsman body, Battle battle, LivingEntity foe) {
        if (foe == null || body.climbing != null || body.pushing != null || body.down > 0 || foe.getY() - body.getY() < 5 || !(body.level() instanceof ServerLevel level)) {
            return;
        }
        SiegeEngine engine = climbable(level, battle, body, 32);
        if (engine != null) {
            var path = body.getNavigation().createPath(foe, 1);
            if (path == null || !path.canReach()) {
                body.climbing = engine;
            }
        }
    }

    /** 오르고 있는 병사의 한 틱. 뒤로 가서 붙고 기어오른다. 오르는 중이면 참이다. */
    static boolean climb(Townsman body) {
        SiegeEngine engine = body.climbing;
        if (engine == null) {
            return false;
        }
        if (!engine.isAlive() || engine.state() != SiegeEngine.READY || body.down > 0 || body.bound) {
            body.climbing = null;
            return false;
        }
        double[] r = rear(engine, 0.4);
        // 높이는 오르면서 바뀌므로 옆으로만 잰다
        if (body.getY() < engine.getY() + 0.5 && Math.hypot(body.getX() - r[0], body.getZ() - r[2]) > 0.7) {
            body.getNavigation().moveTo(r[0], r[1], r[2], 1.0);
            return true;
        }
        body.getNavigation().stop();
        if (SiegeEngine.climbFor(body, engine, true)) {
            body.climbing = null;
        }
        return true;
    }

    /** 병사가 오를 수 있는 같은 편의 준비된 탑이나 사다리. 둘레 radius칸 안의 가장 가까운 것. 없으면 null. */
    static SiegeEngine climbable(ServerLevel level, Battle battle, Entity near, double radius) {
        SiegeEngine best = null;
        double bestDist = radius * radius;
        for (SiegeEngine engine : engines(level, battle)) {
            if (engine.isFoe() != near instanceof Soldier || engine.state() != SiegeEngine.READY || engine.kind() == Engine.RAM || engine.kind() == Engine.CATAPULT) {
                continue;
            }
            double d = engine.distanceToSqr(near);
            if (d < bestDist) {
                bestDist = d;
                best = engine;
            }
        }
        return best;
    }

    // ---- 움직임과 행동 ----

    /** 서버 틱마다 부른다. 움직이고, 자리에 있으면 행동한다. */
    static void tickEngine(SiegeEngine engine) {
        if (engine.battle == null || engine.siege == null || !(engine.level() instanceof ServerLevel level)) {
            engine.discard();
            return;
        }
        engine.crew.removeIf(body -> !body.isAlive() || body.down > 0 || body.bound || body.pushing != engine);
        if (engine.state() == SiegeEngine.BROKEN || !live(engine)) {
            return;
        }
        if (engine.state() == SiegeEngine.MOVING) {
            move(engine, level);
        } else if (engine.battle.phase == Battle.Phase.FIGHT) {
            act(engine, level);
        }
        if (engine.battle.phase == Battle.Phase.FIGHT && engine.tickCount % 20 == 0) {
            attacked(engine, level);
        }
    }

    /** 노릴 적이 없는 상대편 병사는 가까운 무기를 부순다. */
    private static void attacked(SiegeEngine engine, ServerLevel level) {
        for (Townsman body : level.getEntitiesOfClass(Townsman.class, engine.getBoundingBox().inflate(12), each -> each.isAlive() && each.down == 0 && each.held == 0 && !each.bound
                && each.getTarget() == null && each.pushing == null && each.climbing == null
                && (engine.isFoe() ? each instanceof Trooper trooper && trooper.battle == engine.battle && trooper.attacking() : Battles.hostile(engine.battle, engine.lord, each) && !(each instanceof Soldier soldier && soldier.guarding != null)))) {
            if (body.getBoundingBox().inflate(1.5).intersects(engine.getBoundingBox())) {
                body.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                damage(engine, body.getMainHandItem().getItem() instanceof AxeItem ? 6 : 3, false);
                if (!engine.isAlive()) {
                    return;
                }
            } else {
                body.getNavigation().moveTo(engine.getX(), engine.getY(), engine.getZ(), 1.0);
            }
        }
    }

    private static void move(SiegeEngine engine, ServerLevel level) {
        int pushers = pushers(engine);
        // 아무도 밀지 않으면 멈춘다
        if (pushers == 0) {
            return;
        }
        double ratio = Math.min(1.0, pushers / (double) engine.kind().pushers);
        double dx = engine.goalX - engine.getX();
        double dz = engine.goalZ - engine.getZ();
        double dist = Math.hypot(dx, dz);
        if (dist < 0.05) {
            arrive(engine);
            return;
        }
        turn(engine, dx, dz);
        double step = Math.min(dist, SPEED * ratio);
        double nx = engine.getX() + dx / dist * step;
        double nz = engine.getZ() + dz / dist * step;
        double ny = ground(level, nx, engine.getY(), nz);
        // 디딜 바닥이 없거나, 몸이 벽에 닿으면 막힌 것이다. 벌써 끼어 있으면 빠져나오게 둔다
        if (Double.isNaN(ny) || !fits(level, engine, nx, ny, nz) && fits(level, engine, engine.getX(), engine.getY(), engine.getZ())) {
            if (++engine.stuck >= STUCK) {
                engine.stuck = 0;
                engine.goalX = engine.getX();
                engine.goalZ = engine.getZ();
                arrive(engine);
            }
            return;
        }
        engine.stuck = 0;
        engine.setPos(nx, ny, nz);
    }

    /** 그 자리에 무기의 몸이 들어가는지. 한 칸 높이까지는 타고 넘고, 나뭇잎은 밀고 지나간다. */
    private static boolean fits(ServerLevel level, SiegeEngine engine, double x, double y, double z) {
        return fits(level, engine.kind(), x, y, z);
    }

    private static boolean fits(ServerLevel level, Engine kind, double x, double y, double z) {
        double half = Math.max(0.3, kind.width / 2 - 0.3);
        AABB box = new AABB(x - half, y + 1.05, z - half, x + half, y + Math.max(1.9, kind.height - 0.1), z + half);
        return BlockPos.betweenClosedStream(box).allMatch(pos -> {
            BlockState state = level.getBlockState(pos);
            return state.is(BlockTags.LEAVES) || state.getCollisionShape(level, pos).isEmpty();
        });
    }

    /** 가는 방향으로 천천히 몸을 돌린다. 한 틱에 6도까지다. */
    private static void turn(SiegeEngine engine, double dx, double dz) {
        if (Math.hypot(dx, dz) < 1e-6) {
            return;
        }
        float current = engine.getYRot();
        float want = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float diff = Mth.wrapDegrees(want - current);
        engine.setYRot(current + Mth.clamp(diff, -6F, 6F));
    }

    /** 자리에 닿았다. 탑과 사다리는 병사를 놓고, 파성추와 투석기는 계속 붙어 다룬다. */
    private static void arrive(SiegeEngine engine) {
        engine.setState(SiegeEngine.READY);
        engine.setYRot(engine.facing * 45.0F);
        engine.siege.spot[0] = (int) Math.floor(engine.goalX);
        engine.siege.spot[1] = (int) engine.getY();
        engine.siege.spot[2] = (int) Math.floor(engine.goalZ);
        engine.siege.facing = engine.facing;
        if (engine.kind() == Engine.TOWER || engine.kind() == Engine.LADDER) {
            release(engine);
        }
    }

    /** 몸이 설 바닥의 높이. 한 칸 위에서 세 칸 아래까지 찾는다. 찾지 못하면 NaN이다. */
    static double ground(ServerLevel level, double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int by = (int) Math.floor(y + 0.01);
        for (int dy = 1; dy >= -3; dy--) {
            BlockPos top = new BlockPos(bx, by + dy, bz);
            BlockPos below = top.below();
            if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) && level.getBlockState(top).getCollisionShape(level, top).isEmpty()) {
                return top.getY();
            }
        }
        return Double.NaN;
    }

    private static void act(SiegeEngine engine, ServerLevel level) {
        long now = level.getGameTime();
        // 파성추와 투석기는 다룰 사람이 곁에 있어야 한다
        if (now < engine.nextAct || pushers(engine) == 0) {
            return;
        }
        switch (engine.kind()) {
            case RAM -> ram(engine, level, now);
            case CATAPULT -> throwStone(engine, level, now);
            default -> {
            }
        }
    }

    /** 파성추: 앞 세 칸의 문이나 벽을 40틱마다 친다. 앞에 적이 있으면 6의 피해. 앞이 뚫리면 한 칸씩 나아간다. */
    private static void ram(SiegeEngine engine, ServerLevel level, long now) {
        double[] f = engine.forward();
        AABB front = engine.getBoundingBox().inflate(0.5, 0.5, 0.5).move(f[0] * 1.5, 0, f[1] * 1.5);
        List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, front, living -> enemyOf(engine.isFoe(), engine.battle, engine.lord, living));
        if (!victims.isEmpty()) {
            for (LivingEntity victim : victims) {
                victim.hurt(level.damageSources().generic(), RAM_HIT_FOE);
            }
            engine.markAct((int) now);
            engine.nextAct = now + RAM_SWING;
            return;
        }
        List<BlockPos> wall = frontBlocks(level, engine, f);
        BlockPos hit = wall.stream().filter(pos -> breakable(level, pos, engine.battle)).findFirst().orElse(null);
        if (hit == null && !wall.isEmpty()) {
            engine.nextAct = now + RAM_SWING;
            return;
        }
        if (hit != null) {
            float hardness = level.getBlockState(hit).getDestroySpeed(level, hit);
            int hits = Math.min(8, Math.max(1, 1 + Math.round(hardness)));
            if (engine.hitPos != hit.asLong()) {
                engine.hitPos = hit.asLong();
                engine.hitCount = 0;
            }
            engine.hitCount++;
            engine.markAct((int) now);
            engine.playSound(net.minecraft.sounds.SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 1, 0.7F);
            engine.nextAct = now + RAM_SWING;
            if (engine.hitCount >= hits) {
                level.destroyBlockProgress(engine.getId(), hit, -1);
                level.destroyBlock(hit, false);
                engine.hitCount = 0;
                engine.hitPos = -1;
            } else {
                level.destroyBlockProgress(engine.getId(), hit, Math.min(9, engine.hitCount * 9 / hits));
            }
            return;
        }
        // 앞이 뚫렸다. 미는 사람이 한 칸씩 밀고, 배치한 자리에서 8칸까지 나아간다
        if (engine.advanced < 8) {
            engine.advanced++;
            engine.goalX += f[0];
            engine.goalZ += f[1];
            engine.setState(SiegeEngine.MOVING);
            engine.stuck = 0;
            engine.nextAct = now + RAM_SWING;
        }
    }

    /** 앞 세 칸, 몸 너비 안에서 길을 막는 블록들. 가까운 것부터다. */
    private static List<BlockPos> frontBlocks(ServerLevel level, SiegeEngine engine, double[] f) {
        List<BlockPos> found = new ArrayList<>();
        int y = (int) Math.floor(engine.getY() + 0.01);
        for (int k = 0; k < 3; k++) {
            double ahead = engine.kind().width / 2 + 0.5 + k;
            for (int side : new int[]{0, -1, 1}) {
                for (int dy = 0; dy <= 1; dy++) {
                    BlockPos pos = new BlockPos((int) Math.floor(engine.getX() + f[0] * ahead - f[1] * side), y + dy, (int) Math.floor(engine.getZ() + f[1] * ahead + f[0] * side));
                    BlockState state = level.getBlockState(pos);
                    if (!found.contains(pos) && (state.is(BlockTags.DOORS) || state.is(BlockTags.FENCE_GATES) || !state.getCollisionShape(level, pos).isEmpty())) {
                        found.add(pos);
                    }
                }
            }
        }
        return found;
    }

    /** 투석기: 24~64칸 안의 목표에 80틱마다 돌을 던진다. 목표가 없으면 가장 가까운 적이다. */
    private static void throwStone(SiegeEngine engine, ServerLevel level, long now) {
        Vec3 target = target(engine, level);
        if (target == null) {
            engine.nextAct = now + 20;
            return;
        }
        double dx = target.x - engine.getX();
        double dz = target.z - engine.getZ();
        double d = Math.hypot(dx, dz);
        double h = target.y - (engine.getY() + 2);
        double speed = Lob.speed(d, h, 45, GRAVITY);
        if (Double.isNaN(speed)) {
            engine.nextAct = now + 20;
            return;
        }
        SiegeStone stone = ModEntities.SIEGE_STONE.get().create(level);
        if (stone == null) {
            return;
        }
        double sx = dx / d;
        double sz = dz / d;
        stone.setPos(engine.getX() + sx, engine.getY() + 2, engine.getZ() + sz);
        double horizontal = speed * Math.cos(Math.toRadians(45));
        stone.setDeltaMovement(sx * horizontal, speed * Math.sin(Math.toRadians(45)), sz * horizontal);
        stone.battle = engine.battle;
        stone.lord = engine.lord;
        stone.foe = engine.isFoe();
        level.addFreshEntity(stone);
        engine.nextAct = now + CATAPULT_RELOAD;
        engine.markAct((int) now);
    }

    /** 투석기의 목표: 찍은 적이나 정한 땅이 사정거리 안이면 그곳, 아니면 사정거리 안의 가장 가까운 적. */
    private static Vec3 target(SiegeEngine engine, ServerLevel level) {
        if (engine.siege.mark != null) {
            // 찍은 적이 쓰러지거나 사라지면 잊는다
            if (level.getEntity(engine.siege.mark) instanceof LivingEntity marked && enemyOf(engine.isFoe(), engine.battle, engine.lord, marked)) {
                double d = Math.hypot(marked.getX() - engine.getX(), marked.getZ() - engine.getZ());
                if (d >= MIN_RANGE && d <= MAX_RANGE) {
                    return marked.position();
                }
            } else {
                engine.siege.mark = null;
            }
        }
        if (engine.siege.aim != null) {
            Vec3 at = new Vec3(engine.siege.aim[0] + 0.5, engine.siege.aim[1], engine.siege.aim[2] + 0.5);
            double d = Math.hypot(at.x - engine.getX(), at.z - engine.getZ());
            if (d >= MIN_RANGE && d <= MAX_RANGE) {
                return at;
            }
        }
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, engine.getBoundingBox().inflate(MAX_RANGE), l -> enemyOf(engine.isFoe(), engine.battle, engine.lord, l))) {
            double d = Math.hypot(living.getX() - engine.getX(), living.getZ() - engine.getZ());
            if (d >= MIN_RANGE && d <= MAX_RANGE && d < bestDist) {
                bestDist = d;
                best = living;
            }
        }
        return best == null ? null : best.position();
    }

    /** 무기가 노리는 상대인지. 우리 무기는 서 있는 적의 병사를, 적의 무기는 우리 병사와 그 플레이어를 노린다. */
    static boolean enemyOf(boolean foe, Battle battle, java.util.UUID lord, Entity living) {
        if (battle == null || !living.isAlive() || living instanceof Townsman body && (body.down > 0 || body.bound)) {
            return false;
        }
        if (foe && living instanceof ServerPlayer player) {
            return player.getUUID().equals(lord) && !player.isCreative() && !player.isSpectator() && !Downing.out(player);
        }
        return foe ? living instanceof Trooper trooper && trooper.battle == battle : Battles.hostile(battle, lord, living);
    }

    /** 파성추와 적의 무기가 칠 수 있는 블록인지: 규칙을 켠 상태이고, 왕국 보호 밖이고, 블록 엔티티가 없고, 싸움 중심 96칸 안이고, 경도가 0 이상 50 미만. */
    public static boolean breakable(ServerLevel level, BlockPos pos, Battle battle) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        if (ModConfig.startProtection() && Kingdom.holds(level, pos)) {
            return false;
        }
        if (level.getBlockEntity(pos) != null) {
            return false;
        }
        if (battle == null || Math.hypot(pos.getX() + 0.5 - battle.x, pos.getZ() + 0.5 - battle.z) > KEEP) {
            return false;
        }
        float hardness = level.getBlockState(pos).getDestroySpeed(level, pos);
        return hardness >= 0 && hardness < 50;
    }

    /** 돌이 떨어졌다. 적을 8칸 피해를 주고(2.5칸 안), 경도 5 이하 블록을 최대 6개 부순다. */
    static void impact(SiegeStone stone, ServerLevel level, Vec3 at) {
        AABB box = new AABB(at.x - 2.5, at.y - 2.5, at.z - 2.5, at.x + 2.5, at.y + 2.5, at.z + 2.5);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, box, l -> enemyOf(stone.foe, stone.battle, stone.lord, l) && l.position().distanceTo(at) <= 2.5)) {
            living.hurt(level.damageSources().generic(), STONE_HIT);
        }
        BlockPos center = BlockPos.containing(at);
        List<BlockPos> cells = new ArrayList<>();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    if (p.getCenter().distanceTo(at) <= 2.5 && breakable(level, p, stone.battle) && level.getBlockState(p).getDestroySpeed(level, p) <= 5) {
                        cells.add(p);
                    }
                }
            }
        }
        cells.sort(Comparator.comparingDouble(p -> p.getCenter().distanceTo(at)));
        for (BlockPos p : cells.subList(0, Math.min(STONE_BLOCKS, cells.size()))) {
            level.destroyBlock(p, false);
        }
    }

    // ---- 예약, 값 ----

    /** 이 무기를 살 수 있는지와 값. 크리에이티브는 내지 않는다. */
    static boolean payable(ServerPlayer player, Engine kind) {
        if (player.isCreative()) {
            return true;
        }
        int[] have = stock(player);
        return have[0] >= kind.logs && have[1] >= kind.string && have[2] >= kind.iron;
    }

    /** 가방의 통나무, 끈, 철괴 수. */
    public static int[] stock(ServerPlayer player) {
        Inventory inv = player.getInventory();
        int logs = 0;
        int string = 0;
        int iron = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.is(ItemTags.LOGS)) {
                logs += stack.getCount();
            } else if (stack.is(Items.STRING)) {
                string += stack.getCount();
            } else if (stack.is(Items.IRON_INGOT)) {
                iron += stack.getCount();
            }
        }
        return new int[]{logs, string, iron};
    }

    /** 값을 가방에서 뺀다. 먼저 payable로 확인한 뒤에만 부른다. */
    static void take(ServerPlayer player, Engine kind) {
        if (player.isCreative()) {
            return;
        }
        take(player, stack -> stack.is(ItemTags.LOGS), kind.logs);
        take(player, stack -> stack.is(Items.STRING), kind.string);
        take(player, stack -> stack.is(Items.IRON_INGOT), kind.iron);
    }

    private static void take(ServerPlayer player, Predicate<ItemStack> match, int count) {
        Inventory inv = player.getInventory();
        int left = count;
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack stack = inv.getItem(i);
            if (match.test(stack)) {
                int used = Math.min(left, stack.getCount());
                stack.shrink(used);
                left -= used;
            }
        }
    }

    /** 값을 돌려준다. 크리에이티브는 받은 것이 없으니 돌려주지 않는다. */
    static void refund(ServerPlayer player, Engine kind, boolean half) {
        if (player.isCreative()) {
            return;
        }
        // 통나무는 아무 통나무나 된다. 돌려줄 때는 참나무 통나무로 준다
        give(player, Items.OAK_LOG, kind.logs, half);
        give(player, Items.STRING, kind.string, half);
        give(player, Items.IRON_INGOT, kind.iron, half);
    }

    private static void give(ServerPlayer player, net.minecraft.world.item.Item item, int count, boolean half) {
        int amount = half ? count / 2 : count;
        while (amount > 0) {
            int chunk = Math.min(amount, 64);
            ItemStack stack = new ItemStack(item, chunk);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
            amount -= chunk;
        }
    }

    /** 이 싸움에서 우리 무기를 한 번에 치운다. 대기 중인 것은 값을 다 돌려주고, 나와 있던 것은 절반을 돌려준다. 이미 부서졌거나 끝난 것은 아무것도 주지 않는다. */
    public static void end(ServerPlayer player, Battle battle, boolean refund) {
        for (Battle.Siege siege : battle.engines) {
            if (refund && player != null && !siege.foe) {
                if (siege.state == Battle.Siege.State.WAITING) {
                    refund(player, siege.kind, false);
                } else if (siege.state == Battle.Siege.State.OUT) {
                    refund(player, siege.kind, true);
                }
            }
            siege.state = Battle.Siege.State.DONE;
        }
        battle.engines.clear();
    }

    /** 싸움의 무기 엔티티를 모두 없앤다. 미는 병사도 놓는다. */
    public static void discardAll(MinecraftServer server, Battle battle) {
        for (var level : server.getAllLevels()) {
            level.getEntities(EntityTypeTest.forClass(SiegeEngine.class), engine -> engine.battle == battle).forEach(engine -> {
                release(engine);
                engine.discard();
            });
            level.getEntities(EntityTypeTest.forClass(SiegeStone.class), stone -> stone.battle == battle).forEach(stone -> stone.discard());
        }
    }

    static List<SiegeEngine> engines(ServerLevel level, Battle battle) {
        return new ArrayList<>(level.getEntities(EntityTypeTest.forClass(SiegeEngine.class), engine -> engine.battle == battle && engine.isAlive()));
    }

    /** 무기가 그 자리에 설 수 있는지. 화면과 서버가 같이 쓴다. */
    public static Site.Reason check(Level level, int battleX, int battleZ, Engine kind, int x, int y, int z) {
        double distance = Math.hypot(x + 0.5 - battleX, z + 0.5 - battleZ);
        // 멀면 땅을 들여다보지 않는다. 불러오지 않은 땅을 불러오게 된다
        if (distance > Battles.REACH || !level.hasChunk(x >> 4, z >> 4)) {
            return Site.Reason.FAR;
        }
        double w = kind.width / 2;
        int[] heights = new int[9];
        boolean blocked = false;
        int i = 0;
        for (double dx : new double[]{-w, 0, w}) {
            for (double dz : new double[]{-w, 0, w}) {
                int px = (int) Math.floor(x + 0.5 + dx);
                int pz = (int) Math.floor(z + 0.5 + dz);
                int h = y - 4;
                for (int dy = 1; dy >= -3; dy--) {
                    BlockPos below = new BlockPos(px, y + dy - 1, pz);
                    if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) && level.getBlockState(below.above()).getCollisionShape(level, below.above()).isEmpty()) {
                        h = y + dy;
                        break;
                    }
                }
                heights[i++] = h;
                for (int py = h; py < y + Math.ceil(kind.height); py++) {
                    BlockPos p = new BlockPos(px, py, pz);
                    if (!level.getBlockState(p).is(BlockTags.LEAVES) && !level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                        blocked = true;
                    }
                }
            }
        }
        return Site.check(heights, blocked, distance, Battles.REACH);
    }

    /** 세울 수 없는 까닭의 글. */
    public static Component why(Site.Reason reason) {
        return Component.translatable("message.colonydynasty.engine_" + reason.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.RED);
    }

    /** 예약하기. 자리가 설 수 있고 값을 가지면 값을 빼고 목록에 넣는다. */
    public static boolean place(ServerPlayer player, Battle battle, Engine kind, int[] spot, int facing) {
        if (kind == null || spot == null || spot.length != 3 || facing < 0 || facing > 7 || battle.phase == Battle.Phase.WON || battle.phase == Battle.Phase.LOST
                || !player.level().dimension().location().toString().equals(battle.dimension)) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        Site.Reason reason = check(level, battle.x, battle.z, kind, spot[0], spot[1], spot[2]);
        if (reason != Site.Reason.OK) {
            player.sendSystemMessage(why(reason));
            return false;
        }
        if (!payable(player, kind)) {
            player.sendSystemMessage(Component.translatable("message.colonydynasty.engine_cost").withStyle(ChatFormatting.RED));
            return false;
        }
        take(player, kind);
        battle.engines.add(new Battle.Siege(battle.nextEngine++, kind, spot, facing, false));
        return true;
    }

    /** 예약을 거둔다. 대기 중이면 값을 다 돌려주고, 나와 있으면 절반을 돌려준다. 부서졌으면 아무것도 주지 않는다. */
    public static boolean cancel(ServerPlayer player, Battle battle, int id) {
        Battle.Siege siege = find(battle, id);
        if (siege == null) {
            return false;
        }
        if (siege.state == Battle.Siege.State.WAITING) {
            refund(player, siege.kind, false);
        } else if (siege.state == Battle.Siege.State.OUT) {
            refund(player, siege.kind, true);
        }
        for (SiegeEngine engine : engines(player.serverLevel(), battle)) {
            if (engine.siege == siege) {
                release(engine);
                engine.discard();
            }
        }
        siege.state = Battle.Siege.State.DONE;
        battle.engines.remove(siege);
        return true;
    }

    /** 투석기의 목표를 정한다. 적이면 그 자리, 땅이면 그 자리. */
    static boolean aim(ServerPlayer player, Battle battle, int id, int[] spot, int foe) {
        Battle.Siege siege = find(battle, id);
        if (siege == null || siege.kind != Engine.CATAPULT || siege.state != Battle.Siege.State.OUT && siege.state != Battle.Siege.State.WAITING) {
            return false;
        }
        if (foe >= 0) {
            var entity = player.serverLevel().getEntity(foe);
            boolean ours = entity instanceof Soldier soldier && soldier.battle == battle && soldier.isAlive();
            if (entity == null || !ours && !Battles.hostile(battle, player.getUUID(), entity)) {
                return false;
            }
            siege.mark = entity.getUUID();
            siege.aim = null;
            return true;
        }
        if (spot == null || spot.length != 3) {
            return false;
        }
        siege.aim = spot.clone();
        siege.mark = null;
        return true;
    }

    /** 자리나 방향을 옮긴다. 나와 있으면 가던 자리를 바꾼다. */
    static boolean move(ServerPlayer player, Battle battle, int id, int[] spot, int facing) {
        Battle.Siege siege = find(battle, id);
        if (siege == null || spot == null || spot.length != 3 || facing < 0 || facing > 7) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        Site.Reason reason = check(level, battle.x, battle.z, siege.kind, spot[0], spot[1], spot[2]);
        if (reason != Site.Reason.OK) {
            player.sendSystemMessage(why(reason));
            return false;
        }
        siege.spot[0] = spot[0];
        siege.spot[1] = spot[1];
        siege.spot[2] = spot[2];
        siege.facing = facing;
        for (SiegeEngine engine : engines(level, battle)) {
            if (engine.siege == siege) {
                engine.goalX = spot[0] + 0.5;
                engine.goalZ = spot[2] + 0.5;
                engine.facing = facing;
                engine.stuck = 0;
                engine.advanced = 0;
                engine.setState(SiegeEngine.MOVING);
            }
        }
        return true;
    }

    private static Battle.Siege find(Battle battle, int id) {
        for (Battle.Siege siege : battle.engines) {
            if (siege.id == id && !siege.foe) {
                return siege;
            }
        }
        return null;
    }

    /** 지휘 화면의 예약 명령을 받는다. 서버가 모든 값을 다시 확인한다. */
    public static void handle(ServerPlayer player, Battle battle, CompoundTag tag) {
        boolean ok = switch (tag.getString("type")) {
            case "engine_place" -> place(player, battle, Engine.byKey(tag.getString("kind")), tag.getIntArray("spot"), tag.getInt("facing"));
            case "engine_cancel" -> cancel(player, battle, tag.getInt("id"));
            case "engine_aim" -> aim(player, battle, tag.getInt("id"), tag.contains("spot") ? tag.getIntArray("spot") : null, tag.contains("foe") ? tag.getInt("foe") : -1);
            case "engine_move" -> move(player, battle, tag.getInt("id"), tag.getIntArray("spot"), tag.getInt("facing"));
            default -> false;
        };
        if (!ok) {
            player.sendSystemMessage(Component.translatable("message.colonydynasty.engine_refused").withStyle(ChatFormatting.RED));
        }
    }

    // ---- 싸움의 흐름 ----

    /** 싸움이 나와 있는 동안 한 걸음마다 부른다. 진영에서 무기를 내보내고, 미는 병사를 붙인다. */
    public static void step(ServerPlayer player, Battle battle) {
        ServerLevel level = player.serverLevel();
        // 몸이 청크와 함께 사라졌으면(저장하지 않는 몸) 기다림으로 되돌린다. 값은 다시 내지 않는다
        List<SiegeEngine> bodies = engines(level, battle);
        for (Battle.Siege siege : battle.engines) {
            if (siege.state == Battle.Siege.State.OUT && bodies.stream().noneMatch(engine -> engine.siege == siege)) {
                siege.state = Battle.Siege.State.WAITING;
            }
        }
        battle.engines.removeIf(siege -> siege.state == Battle.Siege.State.LOST);
        int out = 0;
        for (Battle.Siege siege : battle.engines) {
            if (siege.state != Battle.Siege.State.WAITING || out >= OUT_PER_STEP || siege.foe && battle.phase != Battle.Phase.FIGHT) {
                continue;
            }
            Vec3 at = siege.foe ? outside(level, battle, siege.kind, player) : camp(level, siege.kind, player);
            if (at == null) {
                continue;
            }
            if (siege.foe) {
                siege.facing = facing(battle.x - at.x, battle.z - at.z);
            }
            double goalX = (siege.foe ? battle.x : siege.spot[0]) + 0.5;
            double goalZ = (siege.foe ? battle.z : siege.spot[2]) + 0.5;
            if (spawn(level, battle, siege, goalX, goalZ, player.getUUID(), at) != null) {
                out++;
            }
        }
        for (SiegeEngine engine : engines(level, battle)) {
            crew(level, battle, engine);
        }
    }

    /** 진영의 자리: 플레이어 둘레 6~10칸에서 무기가 설 수 있는 빈 땅. */
    private static Vec3 camp(ServerLevel level, Engine kind, ServerPlayer player) {
        return open(level, kind, player.getX(), player.getZ(), 0, Math.PI * 2, 6, 10);
    }

    /** 적의 무기가 나올 자리: 적의 땅이 있는 쪽으로 40~56칸. */
    private static Vec3 outside(ServerLevel level, Battle battle, Engine kind, ServerPlayer player) {
        Vec3 at = open(level, kind, battle.x, battle.z, battle.foeAngle - 0.6, 1.2, 40, 56);
        return at != null ? at : open(level, kind, battle.x, battle.z, 0, Math.PI * 2, 32, 56);
    }

    private static Vec3 open(ServerLevel level, Engine kind, double x, double z, double from, double spread, double near, double far) {
        for (int i = 0; i < 32; i++) {
            double angle = from + RANDOM.nextDouble() * spread;
            double distance = near + RANDOM.nextDouble() * (far - near);
            BlockPos at = Villages.open(level, (int) Math.floor(x + Math.cos(angle) * distance), (int) Math.floor(z + Math.sin(angle) * distance));
            if (at != null && fits(level, kind, at.getX() + 0.5, at.getY(), at.getZ() + 0.5)) {
                return Vec3.atBottomCenterOf(at);
            }
        }
        return null;
    }

    /** 무기를 세운다. 몸을 만들고, 목표 자리를 정하고, 나와 있는 상태로 바꾼다. */
    public static SiegeEngine spawn(ServerLevel level, Battle battle, Battle.Siege siege, double goalX, double goalZ, java.util.UUID lord, Vec3 at) {
        var type = switch (siege.kind) {
            case RAM -> ModEntities.SIEGE_RAM.get();
            case CATAPULT -> ModEntities.SIEGE_CATAPULT.get();
            case TOWER -> ModEntities.SIEGE_TOWER.get();
            case LADDER -> ModEntities.SIEGE_LADDER.get();
        };
        SiegeEngine engine = type.create(level);
        if (engine == null) {
            return null;
        }
        engine.moveTo(at.x, at.y, at.z, siege.facing * 45.0F, 0);
        engine.battle = battle;
        engine.siege = siege;
        engine.lord = lord;
        engine.goalX = goalX;
        engine.goalZ = goalZ;
        engine.facing = siege.facing;
        engine.setFoe(siege.foe);
        engine.setRed(siege.foe || battle.asked);
        engine.setPercent(Engine.percent(siege.health, siege.kind.durability));
        engine.setState(SiegeEngine.MOVING);
        level.addFreshEntity(engine);
        siege.state = Battle.Siege.State.OUT;
        return engine;
    }

    /** 밀 병사를 붙인다. 움직이는 동안은 필요한 수만큼, 자리에 선 파성추와 투석기는 한 명을 계속 붙인다. */
    private static void crew(ServerLevel level, Battle battle, SiegeEngine engine) {
        int target = engine.state() == SiegeEngine.MOVING ? engine.kind().pushers : engine.kind() == Engine.RAM || engine.kind() == Engine.CATAPULT ? 1 : 0;
        // 적이 코앞이면 무기를 놓고 싸운다
        for (Townsman body : new ArrayList<>(engine.crew)) {
            if (body instanceof Soldier && body.getTarget() != null) {
                if (body.distanceToSqr(body.getTarget()) < 36) {
                    unpush(body);
                } else {
                    body.setTarget(null);
                }
            }
        }
        if (engine.crew.size() < target) {
            List<Townsman> candidates = new ArrayList<>(level.getEntities(EntityTypeTest.forClass(Townsman.class), body -> body.isAlive() && body.down == 0 && body.held == 0 && !body.bound
                    && body.pushing == null && body.climbing == null && (engine.isFoe()
                    ? body instanceof Soldier soldier && soldier.battle == battle && !soldier.boss && soldier.guarding == null && soldier.distanceTo(engine) <= 48
                            && (soldier.getTarget() == null || soldier.distanceToSqr(soldier.getTarget()) >= 36)
                    : body instanceof Trooper trooper && trooper.battle == battle && trooper.troop != null && trooper.role() != Battle.Role.HEALER && trooper.tickCount >= trooper.excused)));
            // 활은 모자랄 때만, 따로 명령을 받은 병사는 그다음으로 부른다
            candidates.sort(Comparator.comparingInt((Townsman body) -> body instanceof Trooper trooper ? (trooper.role() == Battle.Role.ARCHER ? 2 : 0) + (trooper.troop.order != null ? 1 : 0) : 0)
                    .thenComparingDouble(body -> body.distanceToSqr(engine)));
            candidates.stream().limit(target - engine.crew.size()).forEach(body -> push(body, engine));
        }
        // 우리 병사는 자기 걸음에서 스스로 붙는다
        engine.crew.stream().filter(body -> body instanceof Soldier).forEach(body -> keepBeside(body, engine));
    }

    /** 방어전에서 적이 끌고 오는 무기를 규모에 따라 적어 둔다. 싸움이 시작되면 나온다. */
    static void foes(Land land, Battle battle) {
        List<Engine> kinds = switch (land.scale) {
            case HAMLET -> List.of();
            case TOWN -> List.of(Engine.LADDER);
            case CITY -> List.of(Engine.RAM, Engine.LADDER);
            default -> List.of(Engine.RAM, Engine.CATAPULT, Engine.LADDER);
        };
        battle.foeAngle = Math.atan2(land.z - battle.z, land.x - battle.x);
        for (Engine kind : kinds) {
            battle.engines.add(new Battle.Siege(battle.nextEngine++, kind, new int[]{battle.x, battle.y, battle.z}, 0, true));
        }
    }

    /** 방향 8방(0~7)을 정한다. 0은 +Z다. */
    static int facing(double dx, double dz) {
        int f = (int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45.0);
        return Math.floorMod(f, 8);
    }

    /** 지휘 화면에 보낼 무기 목록. 엔티티 번호, 상태, 내구도 비율, 자리, 방향, 미는 수. */
    public static void writeEngines(ServerPlayer player, Battle battle, net.minecraft.nbt.ListTag out) {
        ServerLevel level = player.serverLevel();
        writeRows(level, battle, false, out);
        // 플레이어끼리의 싸움에서는 상대의 무기도 적으로 보인다
        if (battle.rival != null) {
            writeRows(level, battle.rival, true, out);
        }
    }

    private static void writeRows(ServerLevel level, Battle battle, boolean theirs, net.minecraft.nbt.ListTag out) {
        for (Battle.Siege siege : battle.engines) {
            CompoundTag row = new CompoundTag();
            row.putInt("id", siege.id);
            row.putString("kind", siege.kind.key());
            row.putString("state", siege.state.name());
            row.putInt("percent", Engine.percent(siege.health, siege.kind.durability));
            row.putIntArray("spot", siege.spot);
            row.putInt("facing", siege.facing);
            row.putBoolean("foe", siege.foe || theirs);
            row.putInt("entity", -1);
            row.putInt("pushers", 0);
            for (SiegeEngine engine : engines(level, battle)) {
                if (engine.siege == siege) {
                    row.putInt("entity", engine.getId());
                    row.putInt("pushers", engine.crew.size());
                }
            }
            out.add(row);
        }
    }
}
