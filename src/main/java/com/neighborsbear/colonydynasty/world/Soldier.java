package com.neighborsbear.colonydynasty.world;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.monster.RangedAttackMob;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.neighborsbear.colonydynasty.core.Battle;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** 전쟁 중인 이웃의 병사. MineColonies 경비병이 괴물로 알아보고 싸운다. */
public class Soldier extends Townsman implements Enemy, RangedAttackMob {
    /** 싸우는 상대 플레이어. */
    public UUID enemy;
    /** 이 틱이 지나면 물러난다. */
    int stay = 6000;
    /** 치르고 있는 싸움. 없으면 일반 습격이다. */
    public Battle battle;
    /** 싸움의 우두머리이면 참. */
    public boolean boss;
    /** 곁을 지키는 우두머리. 호위가 아니면 null. */
    Soldier guarding;
    /** 우두머리가 이웃의 통치자라면 그 사람 id. */
    public UUID ruler;

    public Soldier(EntityType<? extends Soldier> type, Level level) {
        super(type, level);
        job = Folk.SOLDIER;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 0.95, true));
        goalSelector.addGoal(3, new OpenDoorGoal(this, false));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.9));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // 전쟁과 상관없는 플레이어는 먼저 건드리지 않는다
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, player -> player.getUUID().equals(enemy) && !Downing.out(player)));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractEntityCitizen.class, 20, true, false, citizen -> !((AbstractEntityCitizen) citizen).isBaby()));
        // 싸움 중에는 우리 편의 병사도 노린다
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Trooper.class, 20, true, false, entity -> entity instanceof Trooper trooper && enemy != null && enemy.equals(trooper.lord)));
    }

    /** 활을 들고 멀리서 쏘는 궁수가 된다. */
    void takeBow() {
        goalSelector.removeAllGoals(goal -> goal instanceof MeleeAttackGoal);
        goalSelector.addGoal(1, new RangedAttackGoal(this, 0.95, 30, 16.0F));
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        TrooperArrow arrow = new TrooperArrow(level(), this);
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        double dy = target.getY(0.3) - arrow.getY();
        arrow.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.2, dz, 1.6F, 6.0F);
        level().addFreshEntity(arrow);
    }

    /** 빈손이나 막대기로 체력 25% 밑이면 세 번, 그물에 묶였으면 두 번 맞아야 쓰러진다. 빈손과 막대기는 체력을 1 밑으로 내리지 못한다. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) {
            return super.hurt(source, amount);
        }
        // 쓰러지거나 묶인 적은 우리 병사와 경비병이 더 때리지 않는다
        if ((down > 0 || bound) && (source.getEntity() instanceof Trooper || source.getEntity() instanceof AbstractEntityCitizen)) {
            return false;
        }
        boolean fist = source.getEntity() instanceof ServerPlayer player && player.getUUID().equals(enemy) && Downed.bare(player);
        if (held > 0) {
            struck(Downed.HITS_NET);
        } else if (fist && getHealth() < getMaxHealth() / 4) {
            struck(Downed.HITS_FIST);
        }
        if (fist) {
            amount = Math.min(amount, getHealth() - 1);
            if (amount <= 0) {
                return false;
            }
        }
        return super.hurt(source, amount);
    }

    /** 맞았다. 필요한 수만큼 맞으면 쓰러진다. */
    private void struck(int need) {
        if (down == 0 && ++hits >= need) {
            fall();
        }
    }

    /** 쓰러뜨린다. 전장의 병사면 Battle이 사기와 수를 맞추고, 아니면 시간만 준다. */
    public void fall() {
        if (down > 0) {
            return;
        }
        if (battle != null) {
            battle.foeDown(this, false, ThreadLocalRandom.current());
        }
        dose = 0;
        Downed.knock(this, Downed.FALL);
    }

    /** 그물에 걸린다. 이미 묶였으면 맞은 것으로 센다. */
    public void netted() {
        if (down > 0) {
            return;
        }
        if (held > 0) {
            struck(Downed.HITS_NET);
            return;
        }
        held = boss ? Downed.BOSS_NET : Downed.NET;
        hits = 0;
        sync();
    }

    /** 약 기운이 쌓인다. 병사는 3, 우두머리는 6이면 쓰러진다. */
    public void drugged(int amount) {
        if (down > 0) {
            return;
        }
        dose += amount;
        if (dose >= (boss ? 6 : 3)) {
            fall();
        }
    }

    /** 덫에 걸린다. 8초 묶인다. */
    public void snared() {
        if (down == 0) {
            held = Downed.SNARE;
            hits = 0;
            sync();
        }
    }

    /** 쓰러졌거나 묶인 적을 포박한다. 우두머리를 포박하면 지도자가 간다. */
    public void bind(UUID who) {
        if (battle != null) {
            // 서 있는 채 묶였으면 여기서 전장의 수에서 빠진다
            battle.foeDown(this, false, ThreadLocalRandom.current());
        }
        bound = true;
        captor = who;
        down = 0;
        held = 0;
        if (boss && battle != null && battle.leader == Battle.Leader.UP) {
            battle.leaderGone();
        }
        sync();
    }

    /** 쓰러지거나 붙잡힌 플레이어는 노리지 않는다. */
    @Override
    public void setTarget(LivingEntity target) {
        super.setTarget(target != null && Downing.out(target) ? null : target);
    }

    @Override
    void onFallEnd() {
        // 60초가 지나면 죽지 않고 전장을 떠난다. 우두머리면 지도자가 간다
        if (battle != null) {
            if (boss && battle.leader == Battle.Leader.UP) {
                battle.leaderGone();
            }
            battle.forget(this);
        }
        discard();
    }

    @Override
    void onRise() {
        if (battle != null) {
            battle.foeRise(this);
        }
    }

    @Override
    boolean sameSide(Townsman other) {
        return battle != null && other instanceof Soldier soldier && soldier.battle == battle;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (battle != null && !Sieges.climb(this) && tickCount % 10 == 0) {
            Sieges.wantClimb(this, battle, getTarget());
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && getTarget() != null && Downing.out(getTarget())) {
            setTarget(null);
        }
        boolean over = battle != null && (battle.phase == Battle.Phase.WON || battle.phase == Battle.Phase.LOST);
        if (!level().isClientSide && (--stay < 0 || land == null || over)) {
            discard();
        }
    }

    /** 지휘 화면에서는 높은 곳에서 본다. 멀어도 그린다. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160 * 160;
    }
}
