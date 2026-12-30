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
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.UUID;

/** 우리 편 병사. 우리 정착지의 시민이 몸을 내어 싸운다. 적의 병사만 치고, 같은 편에게는 다치지 않는다. */
public class Trooper extends Townsman {
    /** 명령을 내리는 플레이어. */
    UUID lord;
    /** 모이는 자리. 준비 시간에는 플레이어 곁에 선다. */
    BlockPos home;
    /** 치르는 싸움과 이 병사의 칸. 저장하지 않는다. */
    Battle battle;
    Battle.Troop troop;

    public Trooper(EntityType<? extends Trooper> type, Level level) {
        super(type, level);
        job = Folk.GUARD;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    /** 우클릭으로 열리는 대화는 없다. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    /** 같은 편과 시민에게는 다치지 않는다. 치명상이면 몸은 사라지고 Battles가 부상이나 죽음을 정한다. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof ServerPlayer player && player.getUUID().equals(lord)
                || source.getEntity() instanceof Trooper other && lord != null && lord.equals(other.lord)
                || source.getEntity() instanceof AbstractEntityCitizen) {
            return false;
        }
        return super.hurt(source, amount);
    }

    /** 쓰러지면 주검을 남기지 않고 Battles가 부상이나 죽음을 정한다. */
    @Override
    public void die(DamageSource source) {
        if (battle != null && troop != null && !level().isClientSide) {
            Battles.fall(this);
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
        if (battle.phase != Battle.Phase.FIGHT && battle.phase != Battle.Phase.MUSTER) {
            return;
        }
        if (battle.phase == Battle.Phase.MUSTER) {
            aim(null);
            follow(player, 6);
            return;
        }
        switch (battle.order) {
            case ATTACK -> {
                Soldier foe = foe(blockPosition(), 48);
                aim(foe);
                if (foe == null) {
                    follow(player, 6);
                }
            }
            case DEFEND -> {
                Soldier foe = foe(player == null ? home : player.blockPosition(), 16);
                aim(foe);
                if (foe == null) {
                    follow(player, 12);
                }
            }
            case RETREAT -> {
                aim(null);
                follow(player, 3);
            }
        }
    }

    /** 둘레의 가장 가까운 적. 범위 안에 적이 없으면 null. */
    private Soldier foe(BlockPos around, double radius) {
        Vec3 center = Vec3.atCenterOf(around);
        return level().getEntitiesOfClass(Soldier.class, new AABB(around).inflate(radius),
                        soldier -> soldier.battle == battle && soldier.isAlive() && soldier.position().distanceTo(center) <= radius)
                .stream().min(Comparator.comparingDouble(soldier -> soldier.distanceToSqr(this))).orElse(null);
    }

    private void aim(Soldier foe) {
        if (getTarget() != foe) {
            setTarget(foe);
        }
    }

    private void follow(ServerPlayer player, double radius) {
        if (player != null && distanceToSqr(player) > radius * radius) {
            getNavigation().moveTo(player, 1.0);
        }
    }
}
