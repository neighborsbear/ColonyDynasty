package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Battle;
import com.neighborsbear.colonydynasty.core.Engine;
import com.neighborsbear.colonydynasty.platform.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.damagesource.DamageSource;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** 공성 무기. 종류(Engine)마다 엔티티 타입이 하나씩 있다. 스스로 가지 않고 미는 병사가 있어야 움직인다. 저장하지 않는다. */
public class SiegeEngine extends Entity {
    /** 상태 값: 움직이는 중, 자리에 섬, 부서짐. */
    public static final int MOVING = 0;
    public static final int READY = 1;
    public static final int BROKEN = 2;

    /** 동기화 자료: 내구도 비율, 상태, 움직임 동작을 시작한 틱, 편(적의 것인지). */
    private static final EntityDataAccessor<Integer> PERCENT = SynchedEntityData.defineId(SiegeEngine.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(SiegeEngine.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(SiegeEngine.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FOE = SynchedEntityData.defineId(SiegeEngine.class, EntityDataSerializers.BOOLEAN);
    /** 붉은 깃발로 그릴지. 이웃의 무기이거나 전쟁을 신청받은 쪽의 무기다. FOE와 따로 두어 플레이어끼리의 싸움에서도 정한다. */
    private static final EntityDataAccessor<Boolean> RED = SynchedEntityData.defineId(SiegeEngine.class, EntityDataSerializers.BOOLEAN);

    /** 싸움과 예약 칸, 명령을 내린 플레이어. 저장하지 않는다. */
    public Battle battle;
    public Battle.Siege siege;
    /** 이 싸움의 플레이어. 적의 무기면 노리는 상대다. */
    public UUID lord;
    /** 지금 가고 있는 자리(x, z)와 높이. 막히면 그 자리를 새 자리로 삼는다. */
    public double goalX;
    public double goalZ;
    /** 가는 방향 8방(0~7). 닿으면 이 방향으로 선다. */
    public int facing;
    /** 미는 병사와 적 병사. 매달린 병사만 든다. */
    public final Set<Townsman> crew = new HashSet<>();
    /** 막혀 나아가지 못한 틱 수. */
    public int stuck;
    /** 다음에 할 동작의 틱. */
    public long nextAct;
    /** 파성추가 치는 블록의 위치와 맞은 횟수. */
    public int hitCount;
    public long hitPos = -1;
    /** 바퀴가 구른 거리(칸). 그리는 쪽에서만 쓴다. */
    public float rolled;
    public float rolledOld;
    /** 파성추가 앞으로 나아간 칸 수. 8칸까지. */
    public int advanced;

    public SiegeEngine(EntityType<? extends SiegeEngine> type, Level level) {
        super(type, level);
        this.noPhysics = false;
    }

    /** 종류. 엔티티 타입으로 정한다. */
    public Engine kind() {
        if (getType() == ModEntities.SIEGE_RAM.get()) {
            return Engine.RAM;
        }
        if (getType() == ModEntities.SIEGE_CATAPULT.get()) {
            return Engine.CATAPULT;
        }
        if (getType() == ModEntities.SIEGE_TOWER.get()) {
            return Engine.TOWER;
        }
        return Engine.LADDER;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(PERCENT, 100);
        this.entityData.define(STATE, MOVING);
        this.entityData.define(ACT, -1000);
        this.entityData.define(FOE, false);
        this.entityData.define(RED, false);
    }

    public int percent() {
        return entityData.get(PERCENT);
    }

    public int state() {
        return entityData.get(STATE);
    }

    public void setState(int state) {
        entityData.set(STATE, state);
    }

    public void setPercent(int percent) {
        entityData.set(PERCENT, percent);
    }

    /** 마지막으로 친 틱이나 던진 틱. */
    public int act() {
        return entityData.get(ACT);
    }

    public void markAct(int tick) {
        entityData.set(ACT, tick);
    }

    public boolean isFoe() {
        return entityData.get(FOE);
    }

    /** 붉은 깃발로 그린다. */
    public boolean isRed() {
        return entityData.get(RED);
    }

    public void setRed(boolean red) {
        entityData.set(RED, red);
    }

    public void setFoe(boolean foe) {
        entityData.set(FOE, foe);
    }

    /** 지금 보고 있는 방향의 수평 단위 벡터 {x, z}. 0도는 +Z다. 클라이언트도 같은 값을 안다. */
    public double[] forward() {
        double yaw = Math.toRadians(getYRot());
        return new double[]{-Math.sin(yaw), Math.cos(yaw)};
    }

    /** 몸이 닿아 밀 수 있는지. 사다리는 단단하지 않다. */
    @Override
    public boolean canBeCollidedWith() {
        return kind() != Engine.LADDER;
    }

    /** 칼과 화살이 닿는다. */
    @Override
    public boolean isPickable() {
        return isAlive();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160 * 160;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            rolledOld = rolled;
            rolled += (float) Math.hypot(getX() - xOld, getZ() - zOld);
            // 지금 조종하는 플레이어만 기어오르는 것을 자기 쪽에서 맞춘다
            for (Player player : level().players()) {
                if (player.isLocalPlayer()) {
                    climbFor(player, this, false);
                }
            }
            return;
        }
        Sieges.tickEngine(this);
    }

    /** 부딪힌 것을 받는다. 같은 편은 다치지 않는다. 불과 폭발은 누구나 준다. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !isAlive() || !Sieges.live(this)) {
            return false;
        }
        Sieges.Blow blow = Sieges.blow(this, source);
        if (blow == Sieges.Blow.NONE) {
            return false;
        }
        Sieges.damage(this, blow.apply(amount), blow == Sieges.Blow.FIRE);
        return true;
    }

    /**
     * 기어오르기 한 틱. 탑은 뒷면에서, 사다리는 어느 쪽에서든 무기 쪽으로 가려고 하면 위로 0.2씩 오른다.
     * forced는 병사다. 병사와 사다리는 위 끝에서 정면으로 두 칸 나아가고, 탑을 오른 플레이어는 탑 위에 선다.
     * 다 올랐으면 참을 돌려준다.
     */
    public static boolean climbFor(LivingEntity rider, SiegeEngine engine, boolean forced) {
        if (!engine.isAlive() || !engine.canClimbNow(rider)) {
            return false;
        }
        double[] f = engine.forward();
        double dx = engine.getX() - rider.getX();
        double dz = engine.getZ() - rider.getZ();
        boolean ladder = engine.kind() == Engine.LADDER;
        if (!forced) {
            // 벽에 붙으면 속도가 0이 되므로 속도 대신 가려는 방향을 본다
            double yaw = Math.toRadians(rider.getYRot());
            double wantX = -Math.sin(yaw) * rider.zza + Math.cos(yaw) * rider.xxa;
            double wantZ = Math.cos(yaw) * rider.zza + Math.sin(yaw) * rider.xxa;
            boolean toward = ladder ? wantX * dx + wantZ * dz > 0 : wantX * f[0] + wantZ * f[1] > 0 && dx * f[0] + dz * f[1] > engine.getBbWidth() / 2;
            if (!toward) {
                return false;
            }
        }
        double top = engine.getY() + engine.getBbHeight();
        Vec3 v = rider.getDeltaMovement();
        rider.fallDistance = 0;
        if (rider.getY() < top - 0.2) {
            rider.setDeltaMovement(forced ? dx * 0.1 : v.x, 0.2, forced ? dz * 0.1 : v.z);
            return false;
        }
        Vec3 to = forced || ladder ? new Vec3(engine.getX() + f[0] * 2, top + 0.05, engine.getZ() + f[1] * 2)
                : new Vec3(rider.getX() + f[0] * 0.6, top + 0.05, rider.getZ() + f[1] * 0.6);
        if (!rider.level().noCollision(rider, rider.getBoundingBox().move(to.subtract(rider.position())))) {
            // 벽이 더 높아 나아갈 데가 없다. 매달려 있는다
            rider.setDeltaMovement(v.x, 0, v.z);
            return forced;
        }
        rider.setPos(to);
        rider.setDeltaMovement(v.x, 0, v.z);
        return true;
    }

    /** 몸이 상자를 0.3 넓힌 안에 있고, 위에 닿지 않았는지. */
    private boolean canClimbNow(Entity rider) {
        return getBoundingBox().inflate(0.3).intersects(rider.getBoundingBox()) && rider.getY() < getY() + getBbHeight();
    }

}
