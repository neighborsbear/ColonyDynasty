package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.neighborsbear.colonydynasty.core.Battle;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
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
    Battle.Troop troop;
    /** 쓰러진 플레이어를 일으키러 가는 플레이어. 없으면 null. 저장하지 않는다. */
    ServerPlayer aidFor;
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
        if (battle == null || troop == null || server == null || tickCount % 10 != 0) {
            return;
        }
        ServerPlayer player = Realm.online(server, lord);
        if (down > 0 || battle.phase != Battle.Phase.FIGHT && battle.phase != Battle.Phase.MUSTER) {
            return;
        }
        if (battle.phase == Battle.Phase.MUSTER) {
            aim(null);
            follow(player, 6);
            return;
        }
        if (role() == Battle.Role.HEALER) {
            heal(player);
            return;
        }
        // 분대 명령이 있으면 그것을 먼저 따른다
        switch (battle.orderOf(troop.squad)) {
            case ATTACK -> {
                Soldier foe = foe(blockPosition(), 48);
                aim(foe);
                if (foe == null) {
                    rescue(player, 6);
                } else if (role() == Battle.Role.ARCHER && distanceToSqr(foe) < 16) {
                    backOff(foe);
                }
            }
            case DEFEND -> {
                Soldier foe = foe(player == null ? home : player.blockPosition(), 16);
                aim(foe);
                if (foe == null) {
                    rescue(player, 12);
                }
            }
            case RETREAT -> {
                aim(null);
                follow(player, 3);
            }
            case MOVE -> {
                aim(null);
                int[] spot = battle.spots.get(troop.squad);
                if (spot != null) {
                    getNavigation().moveTo(spot[0] + 0.5, spot[1], spot[2] + 0.5, 1.0);
                }
            }
        }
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
}
