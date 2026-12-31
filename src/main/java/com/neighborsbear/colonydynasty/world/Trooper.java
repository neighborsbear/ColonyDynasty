package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.neighborsbear.colonydynasty.core.Battle;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.UUID;

/** 우리 편 병사. 우리 정착지의 시민이 몸을 내어 싸운다. 적의 병사만 치고, 같은 편에게는 다치지 않는다. 병종에 따라 근접, 활, 의무병으로 움직인다. */
public class Trooper extends Townsman implements RangedAttackMob {
    /** 명령을 내리는 플레이어. */
    UUID lord;
    /** 모이는 자리. 준비 시간에는 플레이어 곁에 선다. */
    BlockPos home;
    /** 치르는 싸움과 이 병사의 칸. 저장하지 않는다. */
    Battle battle;
    public Battle.Troop troop;
    /** 쓰러진 플레이어를 일으키러 가는 플레이어. 없으면 null. 저장하지 않는다. */
    ServerPlayer aidFor;
    /** 지휘 화면에서 찍은 적의 id. 공격 명령을 받았을 때만 노린다. 저장하지 않는다. */
    public UUID focus;
    /** 지금 가고 있는 자리와, 거기 닿았는지, 멈춰 선 걸음 수. 저장하지 않는다. */
    private int[] going;
    private boolean reached;
    private int stuck;
    /** 의무병이 일하던 병원의 등급. 높을수록 자주 고친다. */
    int care;
    /** 다음에 고칠 틱. */
    private int nextCare;

    public Trooper(EntityType<? extends Trooper> type, Level level) {
        super(type, level);
        job = Folk.GUARD;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    /** 병종에 맞는 공격 방식을 붙인다. 몸을 세우기 전에 부른다. 의무병은 싸우지 않는다. */
    public void prepare(Battle.Role role) {
        if (role == Battle.Role.ARCHER) {
            goalSelector.addGoal(1, new RangedAttackGoal(this, 1.0, 20, 16.0F));
        } else if (role == Battle.Role.MELEE) {
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        }
    }

    /** 병종. 칸이 없으면 근접이다. */
    public Battle.Role role() {
        return troop == null ? Battle.Role.MELEE : troop.role;
    }

    @Override
    public boolean medic() {
        return role() == Battle.Role.HEALER;
    }

    /** 우클릭으로 열리는 대화는 없다. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    /** 싸움에 내보낸다. 명령을 내린 플레이어와 싸움, 병사의 칸을 준다. */
    public void enlist(UUID lordId, Battle fight, Battle.Troop slot) {
        lord = lordId;
        battle = fight;
        troop = slot;
    }

    /** 같은 편과 시민에게는 다치지 않는다. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof ServerPlayer player && player.getUUID().equals(lord)
                || source.getEntity() instanceof Trooper other && lord != null && lord.equals(other.lord)
                || source.getEntity() instanceof AbstractEntityCitizen) {
            return false;
        }
        return super.hurt(source, amount);
    }

    /** 60초가 지났다. 지금의 판정(부상 또는 죽음)을 받는다. */
    @Override
    void onFallEnd() {
        if (battle != null && troop != null) {
            Battles.fall(this);
        }
    }

    @Override
    boolean sameSide(Townsman other) {
        return other instanceof Trooper trooper && battle != null && trooper.battle == battle && lord != null && lord.equals(trooper.lord);
    }

    /** 죽을 상처면 먼저 쓰러져 체력 10으로 버틴다. 다시 맞아 다하면 주검을 남기지 않고 Battles가 부상이나 죽음을 정한다. */
    @Override
    public void die(DamageSource source) {
        if (battle != null && troop != null && !level().isClientSide) {
            if (down == 0) {
                setHealth(10);
                Downed.knock(this, Downed.FALL);
            } else {
                Battles.fall(this);
            }
        } else {
            super.die(source);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        MinecraftServer server = level().getServer();
        if (battle == null || troop == null || server == null || Sieges.climb(this)) {
            return;
        }
        if (tickCount % 10 != 0) {
            return;
        }
        ServerPlayer player = Realm.online(server, lord);
        // 밀던 무기는 쓰러지거나 부서지면 놓는다. 따로 명령을 받으면 Battles가 놓게 한다
        if (pushing != null && (down > 0 || !pushing.isAlive())) {
            Sieges.unpush(this);
        }
        if (pushing != null) {
            aim(null);
            Sieges.keepBeside(this, pushing);
            return;
        }
        if (down > 0 || battle.phase != Battle.Phase.FIGHT && battle.phase != Battle.Phase.MUSTER) {
            return;
        }
        // 병사에게 따로 내린 명령이 분대 명령과 전체 명령보다 먼저다
        Battle.Order order = troop.order != null ? troop.order : battle.orderOf(troop.squad);
        // 준비 시간에도 이동은 한다(미리 자리 잡기). 그 밖의 명령은 준비가 끝날 때까지 몸 곁에 선다
        if (battle.phase == Battle.Phase.MUSTER && order != Battle.Order.MOVE) {
            aim(null);
            follow(player, 6);
            return;
        }
        // 의무병은 이동과 호위, 후퇴만 따르고, 그 밖에는 늘 하던 대로 고친다
        if (role() == Battle.Role.HEALER && order != Battle.Order.MOVE && order != Battle.Order.ESCORT && order != Battle.Order.RETREAT) {
            heal(player);
            return;
        }
        switch (order) {
            case ATTACK -> {
                Soldier foe = focused();
                if (foe == null) {
                    foe = foe(blockPosition(), 48);
                }
                aim(foe);
                Sieges.wantClimb(this, battle, foe);
                if (foe == null) {
                    rescue(player, 6);
                } else if (role() == Battle.Role.ARCHER && distanceToSqr(foe) < 16) {
                    backOff(foe);
                }
            }
            case DEFEND -> {
                // 받은 자리가 없으면 플레이어 곁을, 플레이어도 없으면 모인 자리나 서 있는 자리를 지킨다
                BlockPos center = troop.spot != null ? new BlockPos(troop.spot[0], troop.spot[1], troop.spot[2])
                        : player != null ? player.blockPosition() : home != null ? home : blockPosition();
                Soldier foe = foe(center, 16);
                aim(foe);
                if (foe == null) {
                    if (Downing.downed(aidFor)) {
                        getNavigation().moveTo(aidFor, 1.0);
                    } else if (center != null && distanceToSqr(center.getX() + 0.5, center.getY(), center.getZ() + 0.5) > 9) {
                        getNavigation().moveTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 1.0);
                    }
                }
            }
            case RETREAT -> {
                aim(null);
                follow(player, 3);
            }
            case ESCORT -> {
                // 플레이어 곁 열두 칸 안의 적을 치고, 없으면 여섯 칸 안에서 따라다닌다
                if (role() == Battle.Role.HEALER) {
                    heal(player);
                    return;
                }
                Soldier foe = player == null ? null : foe(player.blockPosition(), 12);
                aim(foe);
                if (foe == null) {
                    follow(player, 6);
                }
            }
            case MOVE -> {
                aim(null);
                if (troop.spot != null) {
                    double sx = troop.spot[0] + 0.5;
                    double sy = troop.spot[1];
                    double sz = troop.spot[2] + 0.5;
                    if (going != troop.spot) {
                        going = troop.spot;
                        stuck = 0;
                        reached = false;
                    }
                    // 길이 막혀 더 갈 수 없으면 선 곳을 자리로 본다
                    stuck = getNavigation().isDone() ? stuck + 1 : 0;
                    double far = distanceToSqr(sx, sy, sz);
                    reached |= far <= 4 || stuck > 4;
                    if (!reached) {
                        // 가는 동안은 싸우지 않는다
                        getNavigation().moveTo(sx, sy, sz, 1.0);
                    } else if (role() == Battle.Role.HEALER) {
                        heal(null);
                    } else {
                        // 자리에 닿았으면 둘레 열 칸 안의 적과 싸우며 지키고, 없으면 자리로 돌아간다
                        Soldier foe = foe(new BlockPos(troop.spot[0], troop.spot[1], troop.spot[2]), 10);
                        aim(foe);
                        if (foe == null && far > 4) {
                            getNavigation().moveTo(sx, sy, sz, 1.0);
                        }
                    }
                }
            }
        }
    }

    /** 지휘 화면에서 찍은 적. 쓰러졌거나 이 싸움에 없으면 잊고 null이다. */
    private Soldier focused() {
        if (focus == null || !(level() instanceof ServerLevel server)) {
            return null;
        }
        Entity entity = server.getEntity(focus);
        if (entity instanceof Soldier soldier && soldier.battle == battle && soldier.isAlive() && soldier.down == 0 && !soldier.bound) {
            return soldier;
        }
        focus = null;
        return null;
    }

    /** 의무병: 싸우지 않는다. 가까이 적이 오면 뒤로 물러나고, 3초마다(병원 등급이 높으면 더 자주) 둘레의 다친 같은 편(체력이 반보다 적은 병사)을 4씩 고친다. */
    private void heal(ServerPlayer player) {
        aim(null);
        // 쓰러진 플레이어를 일으키는 일이 먼저다
        if (Downing.downed(aidFor)) {
            getNavigation().moveTo(aidFor, 1.0);
            return;
        }
        if (tickCount >= nextCare) {
            nextCare = tickCount + 60 - Math.min(5, care) * 6;
            level().getEntitiesOfClass(Trooper.class, getBoundingBox().inflate(6),
                    other -> other != this && other.battle == battle && other.isAlive() && other.down == 0 && other.getHealth() < other.getMaxHealth() / 2 && sameSide(other))
                    .forEach(other -> other.heal(4));
        }
        Soldier near = level().getEntitiesOfClass(Soldier.class, getBoundingBox().inflate(8),
                        soldier -> soldier.battle == battle && soldier.isAlive() && soldier.down == 0).stream()
                .min(Comparator.comparingDouble(soldier -> soldier.distanceToSqr(this))).orElse(null);
        if (near != null) {
            backOff(near);
        } else if (helpTo == null) {
            follow(player, 6);
        }
    }

    /** 둘레의 가장 가까운 적을 Battles가 고른다. 한 적에게 몰리지 않게 나눈다. */
    private Soldier foe(BlockPos around, double radius) {
        return Battles.nearestFoe(battle, around, radius, this);
    }

    private void aim(Soldier foe) {
        if (getTarget() != foe) {
            setTarget(foe);
        }
    }

    /** 적에게서 여섯 칸 뒤로 물러난다. */
    private void backOff(LivingEntity foe) {
        Vec3 away = position().subtract(foe.position());
        if (away.lengthSqr() < 1e-6) {
            return;
        }
        Vec3 spot = position().add(away.normalize().scale(6));
        getNavigation().moveTo(spot.x, spot.y, spot.z, 1.0);
    }

    /** 활을 쏜다. 화살은 적 병사만 맞힌다. */
    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        TrooperArrow arrow = new TrooperArrow(level(), this);
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        double dy = target.getY(0.3) - arrow.getY();
        arrow.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.2, dz, 1.6F, 2.0F);
        arrow.setBaseDamage(2 + (troop == null ? 0 : troop.might) / 40.0);
        level().addFreshEntity(arrow);
    }

    /** 쓰러진 플레이어가 있으면 일으키러 간다. 없으면 명령을 내린 플레이어 곁에 선다. */
    private void rescue(ServerPlayer player, double radius) {
        if (Downing.downed(aidFor)) {
            getNavigation().moveTo(aidFor, 1.0);
        } else if (helpTo == null) {
            follow(player, radius);
        }
    }

    private void follow(ServerPlayer player, double radius) {
        if (player != null && distanceToSqr(player) > radius * radius) {
            getNavigation().moveTo(player, 1.0);
        }
    }

    /** 지금 공격 명령을 따르고 있는지. */
    boolean attacking() {
        return troop != null && role() != Battle.Role.HEALER && (troop.order != null ? troop.order : battle.orderOf(troop.squad)) == Battle.Order.ATTACK;
    }

    /** 지휘 화면에서는 높은 곳에서 본다. 멀어도 그린다. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160 * 160;
    }
}
